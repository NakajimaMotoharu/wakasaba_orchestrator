# wakasaba_orchestrator 基本設計書：BashExec

## 基本情報

| 項目             | 内容                                                                                                                                                          |
|------------------|---------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.util.BashExec`                                                                                                                                       |
| ファイル名       | `BashExec.java`                                                                                                                                               |
| 種別             | class（public）                                                                                                                                               |
| 責務             | Java の `ProcessBuilder` を使用してローカルサーバ（自サーバ）上で Bash コマンドを実行する。標準出力・標準エラーを行単位で記録し、更新時は終了コードを確認する |
| 主な依存クラス   | `AplLog`、`ErrLog`、`WksConstants`                                                                                                                            |

---

## フィールド一覧

なし。ログはAplLogを通して追加する。

---

## ログ出力制御

| 呼び出し元              | outLogFlag | checkExitCode | localhostに登録するログ                                  |
|-------------------------|------------|---------------|----------------------------------------------------------|
| update / upgrade        | true       | true          | 起動前にCMDを1回、実行中に標準出力はOUT、標準エラーはERR |
| waitOneMin / getNowTime | false      | false         | 標準エラーのみERR。標準出力は戻り値として利用            |
| shutdown                | 対象外     | 対象外        | 別経路。バックグラウンド起動後にCMDのみ                  |

---

## メソッド一覧

| メソッド名   | 戻り値型   | 修飾子           | 説明                                                    |
|--------------|------------|------------------|---------------------------------------------------------|
| `update`     | `void`     | `public static`  | `sudo apt update` をローカルで実行する                  |
| `upgrade`    | `void`     | `public static`  | `sudo apt upgrade -y` をローカルで実行する              |
| `shutdown`   | `void`     | `public static`  | 60 秒後に再起動するコマンドをバックグラウンドで起動する |
| `waitOneMin` | `void`     | `public static`  | 管理端末でsleep 60の完了を待つ                          |
| `getNowTime` | `long`     | `public static`  | dateの先頭行をUNIX秒として返す                          |
| `runCommand` | `String[]` | `private static` | コマンド実行・出力読み取り・ログ記録の共通処理          |

---

## 処理フロー

### `update` / `upgrade`

`runCommand(CMD_UPDATE, true, true)` / `runCommand(CMD_UPGRADE, true, true)` を呼び出す単純なラッパー。

---

### `shutdown()`

60 秒待機後に再起動するコマンドをバックグラウンドで起動する。プロセスの終了を待機しない。

```
1. shutdownCmd = CMD_SLEEP_SHUTDOWN（"(sleep 60 && sudo shutdown -r now) &"）
2. cmd = {"sh", "-c", shutdownCmd}
3. new ProcessBuilder(cmd)
4. processBuilder.start()  ← waitFor() を呼ばない（バックグラウンド実行）
5. AplLog.outCommandLog(localhost, shutdownCmd)でCMDを追加
```

---

### `waitOneMin()`

`public static void waitOneMin() throws IOException, InterruptedException`。
`runCommand(CMD_WAIT_ONE_MIN, false, false)` を呼び、管理端末の `sleep 60` を同期待機する。
両サービス停止後に1回、全台への再起動指示後に1回利用する。接続先でのsleepは行わない。

### `getNowTime()`

`public static long getNowTime() throws IOException, InterruptedException`。
`runCommand(CMD_GET_TIME, false, false)` の先頭行を `Long.parseLong` で変換して返す。
コマンドは `date '+%s'` で、単位は秒。復帰待ちの開始時刻と現在時刻に使用する。
先頭行の存在と整数形式を前提とし、不正値なら非検査例外がMainへ伝播する。

---

### `runCommand(String cmd, boolean outLogFlag, boolean checkExitCode)` ※private

```
1. AplLogを取得し、outLogFlagがtrueならlocalhostのCMDを1回登録する
2. ProcessBuilder("sh", "-c", cmd).start()でプロセスを起動する
3. UTF-8で標準出力を開き、ErrLog(localhost, process.getErrorStream())を起動する
4. 標準出力をreadLine()でEOFまで読む。各行を返却用リストに保持し、outLogFlagがtrueならOUTにも登録する
5. process.waitFor()で終了コードを取得し、動作中のErrLogをjoinする
6. checkExitCodeがtrueかつ終了コードが0以外なら、localhost・終了コード・コマンド付き例外
7. finallyで標準出力のリーダーを閉じる
8. 正常経路ではErrLog.exceptionDetection()後、標準出力だけをString[]で返す
```

---

## リモートと管理端末の電源操作

| 呼び出し                  | モード・対象    | コマンド                               | 待機・確認                        |
|---------------------------|-----------------|----------------------------------------|-----------------------------------|
| `SshCommand.reboot(ci)`   | daily・リモート | `sudo shutdown -r now`                 | SSHで指示し、復帰は別工程で確認   |
| `SshCommand.shutdown(ci)` | stop・リモート  | `sudo shutdown -h now`                 | SSHで指示。電源断完了は確認しない |
| `BashExec.shutdown()`     | daily・管理端末 | `(sleep 60 && sudo shutdown -r now) &` | ローカルで起動し、終了を待たない  |

---

## 例外

| メソッド名           | 例外クラス             | 発生条件                                                       |
|----------------------|------------------------|----------------------------------------------------------------|
| `update`             | `IOException`          | プロセス起動・標準出力／標準エラーの読み取り・ログ初期化の失敗 |
| `update`             | `InterruptedException` | プロセスまたはErrLogの終了待ち中の割り込み                     |
| `upgrade`            | `IOException`          | プロセス起動・標準出力／標準エラーの読み取り・ログ初期化の失敗 |
| `upgrade`            | `InterruptedException` | プロセスまたはErrLogの終了待ち中の割り込み                     |
| `update` / `upgrade` | `RuntimeException`     | 更新の終了コードが0以外、またはErrLog内のその他例外            |
| `shutdown`           | `IOException`          | プロセス起動失敗                                               |

---

## 設計上の注意点

- ログはAplLog.getInstance()へ渡す。日時・サーバIP・ログレベルは受付時に付与され、専用スレッドが随時ファイルへ出力する。
- サーバごとの複数行を一括排他しないため、並列更新中は行が混在する。


- 並列更新中はSSH実行前の時刻取得 `getNowTime()` も各更新スレッドから呼ばれる。各呼び出しのプロセス・出力収集リストはローカルであり、ログのみを共有する。自端末のOS更新は最後に直列実行する。


- 更新中の読み取り失敗時は後続工程を中止するが、開始したプロセスに対して強制終了は指示しない。標準出力の読取異常時は、終了コードを取得できないことがある。
- `SshExec` と異なり実行済みフラグを持たないため、同じコマンドを複数回呼ぶことが可能。
- `shutdown()` は `InterruptedException` を宣言しないが、`update()` / `upgrade()` は宣言している点に注意。

- `runCommand` の戻り値は標準出力の行配列（空出力は長さ0）。outLogFlagがtrueの場合のみコマンドと各行をAplLogへ渡す。
- `waitOneMin`・`getNowTime` のプロセス起動・読み取り失敗は `IOException`、完了待ち割り込みは `InterruptedException`
  として上位へ伝播する。
