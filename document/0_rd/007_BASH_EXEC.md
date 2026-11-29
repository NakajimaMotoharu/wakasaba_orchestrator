# wakasaba_orchestrator 要件定義書：BashExec

## 基本情報

| 項目             | 内容                                                                                                                                                        |
|------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.util.BashExec`                                                                                                                                     |
| ファイル名       | `BashExec.java`                                                                                                                                             |
| 種別             | class（public）                                                                                                                                             |
| 責務             | Java の `ProcessBuilder` を使用してローカルサーバ（自サーバ）上でBashコマンドを実行する。標準出力・標準エラーを行単位で記録し、更新時は終了コードを確認する |
| 主な依存クラス   | `AplLog`、`ErrLog`、`WksConstants`                                                                                                                          |

---

## 要求機能

### BE-01：ローカルOSパッケージ更新コマンドの実行

- `sudo apt update` をローカルサーバ上で実行できること。
- コマンド実行は `ProcessBuilder` を用いて `sh -c <コマンド>` 形式で行うこと。
- コマンド起動前にCMDを1回、実行中に標準出力をOUT、標準エラーをERRとして行単位で登録すること。
- 出力を読みながら更新を進め、プロセスの終了コードが0の場合のみ次工程に進むこと。

### BE-02：ローカルOSパッケージアップグレードコマンドの実行

- `sudo apt upgrade -y` をローカルサーバ上で実行できること。
- `BE-01` と同様の実行・待機・ログ記録を行うこと。

### BE-03：ローカルサーバの遅延再起動

- `(sleep 60 && sudo shutdown -r now) &` をローカルサーバ上でバックグラウンド実行できること。
- プロセスの終了を待機しないこと（`waitFor()` を呼ばない）。これにより、バッチ処理が終了した60秒後にサーバが再起動する。
- `waitFor()` を呼ばないため `InterruptedException` は発生しない（`update()` / `upgrade()` とは異なる）。
- 実行コマンドをAplLogへ渡して記録すること（標準出力の取得は不要）。

### BE-04：ローカルBashコマンドの共通実行

- `ProcessBuilder` を用いて `sh -c <コマンド>` 形式でローカルBashコマンドを実行する共通処理を持つこと。
- outLogFlagがtrueの場合はコマンドをAplLogのCMDへ渡し、localhostで記録すること。
- プロセスの標準出力を全行読み取り、String[]で返すこと。outLogFlagがtrueの場合のみAplLogへ各行を渡すこと。
- 標準エラーはoutLogFlagにかかわらずErrLogで並行して読み取ること。

### BE-05：管理端末での固定待機

`public static void waitOneMin() throws IOException, InterruptedException`。
`runCommand(CMD_WAIT_ONE_MIN, false, false)` を呼び、管理端末の `sleep 60` を同期待機する。
両サービス停止後に1回、全台への再起動指示後に1回利用する。接続先でのsleepは行わない。

### BE-06：UNIX時刻取得

`public static long getNowTime() throws IOException, InterruptedException`。
`runCommand(CMD_GET_TIME, false, false)` の先頭行を `Long.parseLong` で変換して返す。
コマンドは `date '+%s'` で、単位は秒。復帰待ちの開始時刻と現在時刻に使用する。
先頭行の存在と整数形式を前提とし、不正値なら非検査例外がMainへ伝播する。

---

## ログ出力制御

| 呼び出し元              | outLogFlag | checkExitCode | localhostに登録するログ                                  |
|-------------------------|------------|---------------|----------------------------------------------------------|
| update / upgrade        | true       | true          | 起動前にCMDを1回、実行中に標準出力はOUT、標準エラーはERR |
| waitOneMin / getNowTime | false      | false         | 標準エラーのみERR。標準出力は戻り値として利用            |
| shutdown                | 対象外     | 対象外        | 別経路。バックグラウンド起動後にCMDのみ                  |

---

## 要求インタフェース

### フィールド

なし。ログはAplLogを通して追加する。

### メソッド

| メソッド名   | 戻り値型   | 修飾子           | 要件概要                                                                     |
|--------------|------------|------------------|------------------------------------------------------------------------------|
| `update`     | `void`     | `public static`  | `CMD_UPDATE` を引数に `runCommand` を呼び出すラッパー                        |
| `upgrade`    | `void`     | `public static`  | `CMD_UPGRADE` を引数に `runCommand` を呼び出すラッパー                       |
| `shutdown`   | `void`     | `public static`  | 60秒遅延バックグラウンド再起動コマンドを起動する。`waitFor()` は不要         |
| `waitOneMin` | `void`     | `public static`  | 管理端末でsleep 60の完了を待つ                                               |
| `getNowTime` | `long`     | `public static`  | dateの先頭行をUNIX秒として返す                                               |
| `runCommand` | `String[]` | `private static` | コマンド実行・出力読み取り・ログ記録の共通処理。`waitFor()` で完了を待機する |

---

## リモートと管理端末の電源操作

| 呼び出し                  | モード・対象    | コマンド                               | 待機・確認                        |
|---------------------------|-----------------|----------------------------------------|-----------------------------------|
| `SshCommand.reboot(ci)`   | daily・リモート | `sudo shutdown -r now`                 | SSHで指示し、復帰は別工程で確認   |
| `SshCommand.shutdown(ci)` | stop・リモート  | `sudo shutdown -h now`                 | SSHで指示。電源断完了は確認しない |
| `BashExec.shutdown()`     | daily・管理端末 | `(sleep 60 && sudo shutdown -r now) &` | ローカルで起動し、終了を待たない  |

---

## 例外要件

| メソッド名           | 例外クラス             | 想定発生状況                                                   |
|----------------------|------------------------|----------------------------------------------------------------|
| `update`             | `IOException`          | プロセス起動・標準出力／標準エラーの読み取り・ログ初期化の失敗 |
| `update`             | `InterruptedException` | プロセスまたはErrLogの終了待ち中の割り込み                     |
| `upgrade`            | `IOException`          | プロセス起動・標準出力／標準エラーの読み取り・ログ初期化の失敗 |
| `upgrade`            | `InterruptedException` | プロセスまたはErrLogの終了待ち中の割り込み                     |
| `update` / `upgrade` | `RuntimeException`     | 更新の終了コードが0以外、またはErrLog内のその他例外            |
| `shutdown`           | `IOException`          | プロセス起動失敗                                               |

---

## 制約・注意事項

- ログはAplLog.getInstance()へ渡す。日時・サーバIP・ログレベルは受付時に付与され、専用スレッドが随時ファイルへ出力する。
- サーバごとの複数行を一括排他しないため、並列更新中は行が混在する。


- 並列更新中はSSH実行前の時刻取得 `getNowTime()` も各更新スレッドから呼ばれる。各呼び出しのプロセス・出力収集リストはローカルであり、ログのみを共有する。自端末のOS更新は最後に直列実行する。


- 更新中の読み取り失敗時は後続工程を中止するが、開始したプロセスに対して強制終了は指示しない。標準出力の読取異常時は、終了コードを取得できないことがある。
- `SshExec` と異なり実行済みフラグを持たないため、同じコマンドを複数回呼ぶことが可能である。
- `shutdown()` は `InterruptedException` をスローしないが、`update()` / `upgrade()` はスローすること。
- 標準出力の読み取りには文字コード UTF-8 を使用すること。

- `runCommand` の戻り値は標準出力の行配列（空出力は長さ0）。outLogFlagがtrueの場合のみコマンドと各行をAplLogへ渡す。
- `waitOneMin`・`getNowTime` のプロセス起動・読み取り失敗は `IOException`、完了待ち割り込みは `InterruptedException`
  として上位へ伝播する。
