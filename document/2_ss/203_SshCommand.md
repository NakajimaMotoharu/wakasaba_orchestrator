# クラス詳細設計：SshCommand

## 基本情報

| 項目             | 内容                                                                                              |
|------------------|---------------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.cmd.SshCommand`                                                                          |
| ファイル名       | `SshCommand.java`                                                                                 |
| 種別             | class（public）                                                                                   |
| 責務             | SSH経由で実行する各種コマンドの業務ロジックラッパー。コマンドの組み立て・実行・ログ記録を集約する |
| 依存クラス       | `AplLog`、`SshExec`, `ConnectionInformation`, `Curl`, `PaperUrlGen`, `WksConstants`, `BashExec`   |

---

## フィールド一覧

なし。ログはAplLogを通して追加する。

---

## メソッド一覧

| メソッド名                       | 戻り値型   | 修飾子           | 説明                                                                     |
|----------------------------------|------------|------------------|--------------------------------------------------------------------------|
| `update`                         | `void`     | `public static`  | `sudo apt update` を実行する                                             |
| `upgrade`                        | `void`     | `public static`  | `sudo apt upgrade -y` を実行する                                         |
| `reboot`                         | `void`     | `public static`  | `sudo shutdown -r now` を実行する                                        |
| `shutdown`                       | `void`     | `public static`  | `sudo shutdown -h now` を実行する                                        |
| `wgetPaperMc`                    | `void`     | `public static`  | PaperMC・Pl3xMapをダウンロードし、管理端末へバージョンファイルを出力する |
| `movePaperMc`                    | `void`     | `public static`  | ダウンロードしたPaperMC・Pl3xMapをSHA検証後に本番ディレクトリへ移動する  |
| `startPaperMC`                   | `void`     | `public static`  | `sudo systemctl start papermc` を実行する                                |
| `stopPaperMC`                    | `void`     | `public static`  | `sudo systemctl stop papermc` を実行する                                 |
| `startSchubert`                  | `void`     | `public static`  | Schubert起動シェルを実行する                                             |
| `stopSchubert`                   | `void`     | `public static`  | Schubert停止シェルを実行する                                             |
| `backupPaperMC`                  | `void`     | `public static`  | バックアップシェルを実行する                                             |
| `isAlive`                        | `boolean`  | `public static`  | 対象サーバへSSH接続可能か判定する                                        |
| `mount`                          | `void`     | `public static`  | /nas・/share接続と状態確認                                               |
| `umount`                         | `void`     | `public static`  | /nas・/share解除と状態確認                                               |
| `runCommand`                     | `String[]` | `private static` | 任意コマンドの実行・ログ記録の共通処理                                   |
| `waitForBecomeActive`            | `void`     | `public static`  | 対象サーバが疎通可能になるまでポーリング待機する                         |
| `waitForBecomeActive(ci, limit)` | `void`     | `public static`  | 上限秒数指定の復帰待ち                                                   |

---

## メソッド詳細

### `update(ConnectionInformation ci)`

```java
public static void update(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_UPDATE, true)` を呼び出す単純なラッパー。

---

### `upgrade(ConnectionInformation ci)`

```java
public static void upgrade(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_UPGRADE, true)` を呼び出す単純なラッパー。

---

### `reboot(ConnectionInformation ci)`

```java
public static void reboot(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_REBOOT)` を呼び出す単純なラッパー。
朝バッチでリモートの即時再起動（`sudo shutdown -r now`）を指示する。

---

### `shutdown(ConnectionInformation ci)`

```java
public static void shutdown(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_SHUTDOWN)` を呼び出す単純なラッパー。  
停止モードでリモートの停止（`sudo shutdown -h now`）を指示する。再起動・停止とも終了コードの確認は無効。終了コード未取得を理由に異常終了せず、実際の電源断完了も判定しない。

---

### `wgetPaperMc(ConnectionInformation ci)`

```java
public static void wgetPaperMc(ConnectionInformation ci)
        throws IOException, InterruptedException, JSchException;
```

PaperMCの最新正式版および対応するPl3xMapのJARをリモートサーバ上にダウンロードし、管理端末へPaperMCバージョンファイルを出力する。

#### 処理フロー

```
1. userAgent = WksConstants.OTHER_USER_AGENT を設定
2. Curl.exec(userAgent, URL_PAPERMC_VERSION) → versionJson
3. PaperUrlGen.getPaperMcVersion(versionJson) → version（pre・rc等を除外した最新正式版）
4. Curl.exec(userAgent, URL_PAPERMC_DL_URL % version) → urlJson
5. PaperUrlGen.getPaperMcUrl(urlJson) → url（PaperMC JARのダウンロードURL）
6. cmd = CMD_WGET_PAPERMC % (userAgent, url) を組み立て
7. runCommand(ci, cmd) → リモートサーバ上でwgetを実行、PATH_DL_PAPERMCに保存

8. Curl.exec(userAgent, URL_PL3XMAP_DL_URL) → pl3xMapUrlJson
9. PaperUrlGen.getPl3xMapUrl(pl3xMapUrlJson, version) → pl3xMapUrl
   ├─ pl3xMapUrl == null の場合: Pl3xMapのダウンロードはスキップ
   └─ pl3xMapUrl != null の場合:
      10. cmd = CMD_WGET_PL3XMAP % (userAgent, pl3xMapUrl) を組み立て
      11. runCommand(ci, cmd) → リモートサーバ上でwgetを実行、PATH_DL_PL3XMAPに保存

12. 管理端末上で new PrintStream(WksConstants.PATH_PAPERMC_VERSION) → ps
13. ps.print(version) → バージョン文字列を上書き（末尾改行なし）
14. ps.close()
```

> Pl3xMapのダウンロードは、Pl3xMapの対応バージョンがPaperMC最新版と一致する場合のみ実行される。

#### バージョンファイル出力

| 項目                 | 内容                                                                           |
|----------------------|--------------------------------------------------------------------------------|
| 出力端末             | wakasaba_orchestrator実行端末（管理端末）                                      |
| 定数・パス           | `PATH_PAPERMC_VERSION`：`/home/mini/wakasaba_orchestrator/papermc_version.txt` |
| 内容                 | `version` の文字列のみ。ラベル・ダブルクオーテーション・末尾改行なし           |
| 文字コード・更新方式 | `PrintStream(String)` の既定文字コード。新規作成または上書き                   |
| タイミング           | Pl3xMapの条件分岐後、`movePaperMc` のSHA検証・本番配置前                       |

Pl3xMapをバージョン不一致でダウンロードしない場合も、バージョンファイルは出力する。
このファイルはダウンロード対象のバージョンを示し、本番配置・起動完了を保証しない。

#### 追加の例外発生箇所

- 正式版が全系列に存在しなければ、`getPaperMcVersion` が `RuntimeException(OTHER_PAPERMC_EXCEPTION)` を送出する。
- `new PrintStream(PATH_PAPERMC_VERSION)` のオープン失敗は `FileNotFoundException`（`IOException` のサブクラス）として伝播する。
- いずれも `WksWorkFlow` を経由し、`Main.main` の既存の例外捕捉でスタックトレースをログへ記録する。

---

### `movePaperMc(ConnectionInformation ci)`

```java
public static void movePaperMc(ConnectionInformation ci)
        throws IOException, InterruptedException, JSchException;
```

ダウンロード済みのPaperMC・Pl3xMap JARファイルをSHAチェックサムで検証し、正常な場合のみ本番ディレクトリへ移動する。

#### 処理フロー

```
[事前情報取得]
1. Curl.exec → versionJson → PaperUrlGen.getPaperMcVersion → version（最新正式版）
2. Curl.exec → sha256Json → expectedSHA256（PaperMCのSHA256期待値）
3. Curl.exec → sha512Json → expectedSHA512（Pl3xMapのSHA512期待値、バージョン不一致時null）

[PaperMC検証・配置]
（以下の各executeでは、標準出力・標準エラーを実行中に行単位で登録）
4. waitForBecomeActive(ci)
5. 実行コマンドをCMDに1回登録
6. SshExec(ci, CMD_PAPERMC_HASH).execute() → ret（sha256sum出力）
7. ret[0].substring(0, 64) == expectedSHA256 ?
   Yes:
     8.  waitForBecomeActive(ci)
     9. 実行コマンドをCMDに1回登録
     10. SshExec(ci, CMD_PAPERMC_RM).execute()  → 本番JARを削除
     11. waitForBecomeActive(ci)
     12. 実行コマンドをCMDに1回登録
     13. SshExec(ci, CMD_PAPERMC_MV).execute()  → DLファイルを本番へ移動
   No: スキップ（ハッシュ不一致のためファイルは移動しない）

[Pl3xMap旧ファイル削除（常に実行）]
14. waitForBecomeActive(ci)
15. 実行コマンドをCMDに1回登録
16. SshExec(ci, CMD_PL3XMAP_RM).execute()  → 本番プラグインJARを削除

[Pl3xMap検証・配置（expectedSHA512 != null の場合のみ）]
17. waitForBecomeActive(ci)
18. 実行コマンドをCMDに1回登録
19. SshExec(ci, CMD_PL3XMAP_HASH).execute() → ret（sha512sum出力）
20. ret[0].substring(0, 128) == expectedSHA512 ?
    Yes:
      21. waitForBecomeActive(ci)
      22. 実行コマンドをCMDに1回登録
      23. SshExec(ci, CMD_PL3XMAP_MV).execute() → DLファイルを本番へ移動
    No: スキップ
```

#### ハッシュ検証仕様

| 対象        | アルゴリズム | 期待値取得元                      | 比較文字数  |
|-------------|--------------|-----------------------------------|-------------|
| PaperMC JAR | SHA-256      | PaperMC API（`checksums.sha256`） | 先頭64文字  |
| Pl3xMap JAR | SHA-512      | Modrinth API（`hashes.sha512`）   | 先頭128文字 |

---

### `startPaperMC(ConnectionInformation ci)`

```java
public static void startPaperMC(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_PAPERMC_START)` を呼び出す単純なラッパー。

---

### `stopPaperMC(ConnectionInformation ci)`

```java
public static void stopPaperMC(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_PAPERMC_END)` を呼び出す単純なラッパー。

---

### `startSchubert(ConnectionInformation ci)`

```java
public static void startSchubert(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_SCHUBERT_START)` を呼び出し、
`sh /home/mini/schubert/start_schubert.sh` を実行する単純なラッパー。

---

### `stopSchubert(ConnectionInformation ci)`

```java
public static void stopSchubert(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_SCHUBERT_END)` を呼び出し、
`sh /home/mini/schubert/stop_schubert.sh` を実行する単純なラッパー。

---

### `backupPaperMC(ConnectionInformation ci)`

```java
public static void backupPaperMC(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`runCommand(ci, WksConstants.CMD_PAPERMC_BACKUP)` を呼び出す単純なラッパー。  
`sh /home/mini/mcs/shell/backup.sh` を実行する。

---

### `runCommand(ConnectionInformation ci, String cmd)` ※private

```java
private static String[] runCommand(ConnectionInformation ci, String cmd)
        throws JSchException, InterruptedException, IOException;

private static String[] runCommand(ConnectionInformation ci, String cmd, boolean checkExitCode)
        throws JSchException, InterruptedException, IOException;
```

コマンド実行の共通処理。`update`・`upgrade`・`reboot`・`shutdown`・`startPaperMC`・`stopPaperMC`・`startSchubert`・
`stopSchubert`・`backupPaperMC`・`wgetPaperMc`・`mount`・`umount`
から呼ばれる（
`movePaperMc` は内部で直接 `SshExec` を操作するため、このメソッドを経由しない）。

更新時だけ3引数版にtrueを渡して終了コードを確認する。2引数版はfalseに委譲し、findmnt等の判定は従来どおり標準出力を使用する。

#### 処理フロー

```
1. 2引数版ならcheckExitCode=falseで3引数版へ委譲する
2. waitForBecomeActive(ci)後、SshExec(ci, cmd, checkExitCode)を生成する
3. AplLog.outCommandLog(ci.host(), cmd)でCMDを1回登録する
4. execute()の標準出力配列をそのまま返す。呼び出し側でOUTを再登録しない
```

---

### `waitForBecomeActive(ConnectionInformation ci, int limit)`

```java
public static void waitForBecomeActive(ConnectionInformation ci, int limit)
        throws JSchException, InterruptedException, IOException;
```

`limit` は秒単位で、各呼び出しの開始時刻を `BashExec.getNowTime()` で取得する。

```
1. startUnixTime = BashExec.getNowTime()
2. SshExec(ci, CMD_DO_NOTHING) を生成
3. while (!sshExec.isAlive()):
     startUnixTime + limit < BashExec.getNowTime() なら
       RuntimeException(OTHER_REBOOT_EXCEPTION % ci.toString())
     Thread.sleep(1000)
4. 接続成功で復帰
```

再起動後の明示待機では `SERVER_REBOOT_WAIT_LIMIT = 600` 秒を渡す。
各接続確認は `session.connect(60000)` を使用するが、全体の600秒は厳密な締切ではない。
失敗した接続試行後に期限超過を確認し、最後の試行で接続成功した場合は期限後でも後続へ進む。

### `waitForBecomeActive(ConnectionInformation ci)`

```java
public static void waitForBecomeActive(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

`waitForBecomeActive(ci, Integer.MAX_VALUE)` へ委譲する。
通常のコマンド実行前および `movePaperMc` から利用する。600秒を適用するのはワークフローの再起動後明示待機である。

---

### `isAlive(ConnectionInformation ci)`

```java
public static boolean isAlive(ConnectionInformation ci)
        throws JSchException;
```

処理開始時点で対象サーバへSSH接続可能か判定する。`SshExec.isAlive()` を呼び出し、その結果を返却する。
この疎通判定部品内ではコマンド実行および標準出力ログの追加は行わない。確認対象APLは呼び出し元のWksWorkFlowで追加する。

#### 処理フロー

```
1. SshExec(ci, CMD_DO_NOTHING) のインスタンスを生成
2. sshExec.isAlive() の結果を返却
```

| 使用定数         | 値    | 意味                                    |
|------------------|-------|-----------------------------------------|
| `CMD_DO_NOTHING` | `":"` | Bashのno-opコマンド。接続確認のみに使用 |

---

### `mount(ConnectionInformation ci)` / `umount(ConnectionInformation ci)`

```java
public static void mount(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;

public static void umount(ConnectionInformation ci)
        throws JSchException, InterruptedException, IOException;
```

| 工程 | mount                                 | umount                              |
|------|---------------------------------------|-------------------------------------|
| 1    | `runCommand(ci, CMD_MOUNT_NAS)`       | `runCommand(ci, CMD_UMOUNT_NAS)`    |
| 2    | `runCommand(ci, CMD_MOUNT_SHARE)`     | `runCommand(ci, CMD_UMOUNT_SHARE)`  |
| 3    | `findmnt /nas` に出力がなければ例外   | `findmnt /nas` に出力があれば例外   |
| 4    | `findmnt /share` に出力がなければ例外 | `findmnt /share` に出力があれば例外 |

状態不一致は `RuntimeException(OTHER_MOUNT_STATUS_EXCEPTION)` とする。
使用中で解除できない場合も、確認コマンドが正常なら残存マウントを検出して後続を止める。
アンマウントのリトライ、終了コード取得、共有元の期待値照合は追加しない。
NAS自身を除外する責務は `WksWorkFlow` にあり、ここでは指定された接続先のみ操作する。

---

## 設計上の注意点

- ログはAplLog.getInstance()へ渡す。日時・サーバIP・ログレベルは受付時に付与され、専用スレッドが随時ファイルへ出力する。
- サーバごとの複数行を一括排他しないため、並列更新中は行が混在する。


- OS更新工程では、異なる接続先の `update`・`upgrade` が複数の `UpdateThread` から同時に呼ばれる。各台のコマンド順は維持する。


- バージョンファイルの親ディレクトリの存在、実行ユーザの作成・上書き権限、十分なディスク容量を前提とする。親ディレクトリの自動作成や
  `PrintStream` の書き込み・クローズ時のエラーフラグ確認は行わない。
- 初期疎通不可による全体中止やファイル出力到達前の例外発生時はバージョンファイルを更新せず、既存ファイルがあれば以前の内容が残る。
- `runCommand` はすべてのコマンド実行の前に `waitForBecomeActive` を呼ぶため、サーバが再起動中であっても応答待ちで自動リトライされる。
- `isAlive` は `WksWorkFlow` の処理開始時疎通確認で使用し、全体の保守開始可否を判断するための判定値を返す。
- `movePaperMc` におけるPl3xMapの旧ファイル削除（`CMD_PL3XMAP_RM`）は、新バージョンのダウンロード有無に関わらず
  **常に実行**
  される。これにより、バージョン不一致時でも旧ファイルは削除される。
- `wgetPaperMc` と `movePaperMc` の両方でAPIを呼び出してバージョン情報を取得しており、処理の間にAPIレスポンスが変わるケースへの考慮はない（実用上ほぼ問題なし）。
