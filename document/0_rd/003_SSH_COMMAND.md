# wakasaba_orchestrator 要件定義書：SshCommand

## 基本情報

| 項目             | 内容                                                                                              |
|------------------|---------------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.cmd.SshCommand`                                                                          |
| ファイル名       | `SshCommand.java`                                                                                 |
| 種別             | class（public）                                                                                   |
| 責務             | SSH経由で実行する各種コマンドの業務ロジックラッパー。コマンドの組み立て・実行・ログ記録を集約する |
| 主な依存クラス   | `AplLog`、`SshExec`、`ConnectionInformation`、`Curl`、`PaperUrlGen`、`WksConstants`、`BashExec`   |

---

## 要求機能

### SC-01：OSパッケージ更新コマンドの実行

- `sudo apt update` を対象サーバ上で実行できること。
- 実行前にCMDを1回登録すること。標準出力・標準エラーの逐次記録は実行部品に委ねること。

### SC-02：OSパッケージアップグレードコマンドの実行

- `sudo apt upgrade -y` を対象サーバ上で実行できること。
- 実行前にCMDを1回登録すること。標準出力・標準エラーの逐次記録は実行部品に委ねること。

### SC-03：サーバ再起動・停止コマンドの実行

- `sudo shutdown -r now` を対象サーバ上で実行できること。
- 実行前にCMDを1回登録すること。標準出力・標準エラーの逐次記録は実行部品に委ねること。

`reboot` は朝バッチ用。`shutdown` は停止モード専用で、対象サーバへ `sudo shutdown -h now`
を指示する。どちらも終了コードを判定せず、取得できないことだけでは例外にしない。

### SC-04：PaperMCサービス停止コマンドの実行

- `sudo systemctl stop papermc` を対象サーバ上で実行できること。
- 実行前にCMDを1回登録すること。標準出力・標準エラーの逐次記録は実行部品に委ねること。

### SC-05：PaperMCサービス起動コマンドの実行

- `sudo systemctl start papermc` を対象サーバ上で実行できること。
- 実行前にCMDを1回登録すること。標準出力・標準エラーの逐次記録は実行部品に委ねること。

### SC-06：バックアップシェルスクリプトの実行

- バックアップシェルスクリプト（`sh /home/mini/mcs/shell/backup.sh`）を対象サーバ上で実行できること。
- 実行前にCMDを1回登録すること。標準出力・標準エラーの逐次記録は実行部品に委ねること。

### SC-07：PaperMC/Pl3xMap最新版のダウンロード

- PaperMC公式APIを呼び出し、`PaperUrlGen.getPaperMcVersion` でpre・rc等を除外した最新正式版のバージョン文字列を取得できること。
- 取得したバージョン文字列でビルド情報APIを呼び出し、最新ビルドのダウンロードURLを取得できること。
- 取得したダウンロードURLを埋め込んだwgetコマンドをリモートサーバ上で実行し、PaperMC JARを所定のダウンロードディレクトリへ保存できること。
- Modrinth APIを呼び出し、Pl3xMapの最新ダウンロードURLを取得できること。
- 取得したPl3xMapダウンロードURLが `null` でない場合に限り、wgetコマンドをリモートサーバ上で実行し、Pl3xMap
  JARを所定のダウンロードディレクトリへ保存できること。
- Pl3xMapのバージョンがPaperMCのバージョンと一致しない場合（ダウンロードURLが `null` の場合）、Pl3xMapのダウンロードをスキップすること。

### SC-08：JARファイルのSHA検証・本番配置

- ダウンロード済みPaperMC JARのSHA-256チェックサムをリモートサーバ上で計算し、PaperMC APIから取得した期待値と比較できること。
- SHA-256期待値を取得するバージョンも `PaperUrlGen.getPaperMcVersion` により最新正式版を選択すること。
- SHA-256が一致する場合、本番ディレクトリの旧PaperMC JARを削除し、ダウンロードファイルを本番ディレクトリへ移動できること。
- SHA-256が一致しない場合、PaperMC JARのファイル移動をスキップすること。
- Pl3xMapの旧JARファイルは、バージョン一致・SHA検証の結果にかかわらず本番プラグインディレクトリから削除すること。
- `expectedSHA512` が `null` でない場合（バージョン一致の場合）にのみ、ダウンロード済みPl3xMap
  JARのSHA-512チェックサムをリモートサーバ上で計算し、Modrinth APIから取得した期待値（`expectedSHA512`）と比較できること。
- `expectedSHA512` が `null` でない場合（バージョン一致の場合）にのみSHA-512検証を実施し、一致する場合、ダウンロードファイルを本番プラグインディレクトリへ移動できること。
- `expectedSHA512` が `null` の場合（バージョン不一致の場合）、SHA-512検証・ファイル移動の両方をスキップすること。

#### SHA検証仕様

| 対象        | アルゴリズム | 期待値取得元                      | 比較文字数  |
|-------------|--------------|-----------------------------------|-------------|
| PaperMC JAR | SHA-256      | PaperMC API（`checksums.sha256`） | 先頭64文字  |
| Pl3xMap JAR | SHA-512      | Modrinth API（`hashes.sha512`）   | 先頭128文字 |

### SC-09：コマンド実行前のサーバ疎通確認（共通処理）

- すべてのSSHコマンド実行前に、対象サーバへのSSH接続が可能な状態になるまで待機すること。
- 待機はポーリング（1秒間隔での接続試行）によって実現すること。
- これにより、サーバ再起動後の後続コマンドも自動的に正常実行できること。

### SC-10：固定待機の移管

- SSH経由の固定待機は削除し、管理端末の `BashExec.waitOneMin()` へ移管すること。

### SC-11：Schubertシステムの停止・起動

- `sh /home/mini/schubert/stop_schubert.sh` を対象サーバ上で実行できること。
- `sh /home/mini/schubert/start_schubert.sh` を対象サーバ上で実行できること。
- 両コマンドの実行前にSSH疎通確認を行い、実行前にCMDを1回登録すること。標準出力・標準エラーの逐次記録は実行部品に委ねること。

### SC-12：処理開始時のサーバ疎通判定

- `WksWorkFlow` から指定された接続情報に対して、対象サーバへSSH接続可能か判定できること。
- 判定には `SshExec.isAlive()` を使用し、コマンド実行および標準出力ログの追加は行わないこと。
- 疎通可能な場合は `true`、疎通不可の場合は `false` を返却すること。

### SC-13：PaperMCバージョンファイルの出力

- `wgetPaperMc` のPaperMC・Pl3xMapダウンロード処理後、管理端末上の `PATH_PAPERMC_VERSION`（
  `/home/mini/wakasaba_orchestrator/papermc_version.txt`）へ取得対象のバージョン文字列を出力すること。
- `PrintStream` の `print` により、ラベル・ダブルクオーテーション・末尾改行を付けずに書き込み、`close`
  すること。ファイルがあれば上書きすること。
- Pl3xMapのダウンロードをバージョン不一致でスキップした場合もファイル出力すること。
- 出力は `movePaperMc` のSHA検証・本番配置より前とし、配置・起動完了を示すファイルとしては扱わないこと。

---

### SC-14：共有の解除・復旧と状態確認

- NAS以外のリモートサーバに対して `/nas`・`/share` の解除・再接続を行うこと。
- アンマウント後にfindmnt出力が残る場合、マウント後に出力がない場合は実行時例外で中止すること。
- 共通実行処理は標準出力を `String[]` として返せること。

### SC-15：上限指定のSSH復帰待ち

- 上限秒数を指定した公開待機メソッドを提供すること。管理端末のUNIX時刻で経過時間を計測すること。
- 疎通確認の接続タイムアウトは60秒、失敗後の待機は1秒とすること。
- 失敗後に期限超過を検出した場合は接続情報付き実行時例外とし、期限後でも最後の試行で接続できれば続行すること。
- 1引数版の既定上限は `Integer.MAX_VALUE` 秒とすること。

---

## 要求インタフェース

### フィールド

なし。ログはAplLogを通して追加する。

### メソッド

| メソッド名                       | 戻り値型   | 修飾子           | 要件概要                                                                                    |
|----------------------------------|------------|------------------|---------------------------------------------------------------------------------------------|
| `update`                         | `void`     | `public static`  | `CMD_UPDATE` を引数に `runCommand` を呼び出すラッパー                                       |
| `upgrade`                        | `void`     | `public static`  | `CMD_UPGRADE` を引数に `runCommand` を呼び出すラッパー                                      |
| `reboot`                         | `void`     | `public static`  | `CMD_REBOOT` を引数に `runCommand` を呼び出すラッパー                                       |
| `shutdown`                       | `void`     | `public static`  | `CMD_SHUTDOWN` を引数に `runCommand` を呼び出すラッパー                                     |
| `stopPaperMC`                    | `void`     | `public static`  | `CMD_PAPERMC_END` を引数に `runCommand` を呼び出すラッパー                                  |
| `startSchubert`                  | `void`     | `public static`  | `CMD_SCHUBERT_START` を引数に `runCommand` を呼び出すラッパー                               |
| `stopSchubert`                   | `void`     | `public static`  | `CMD_SCHUBERT_END` を引数に `runCommand` を呼び出すラッパー                                 |
| `startPaperMC`                   | `void`     | `public static`  | `CMD_PAPERMC_START` を引数に `runCommand` を呼び出すラッパー                                |
| `backupPaperMC`                  | `void`     | `public static`  | `CMD_PAPERMC_BACKUP` を引数に `runCommand` を呼び出すラッパー                               |
| `wgetPaperMc`                    | `void`     | `public static`  | PaperMC/Pl3xMap JARをリモートサーバへダウンロードし、管理端末へバージョンファイルを出力する |
| `movePaperMc`                    | `void`     | `public static`  | SHA検証後に本番ディレクトリへJARを移動する                                                  |
| `isAlive`                        | `boolean`  | `public static`  | 対象サーバへSSH接続可能か判定する                                                           |
| `mount`                          | `void`     | `public static`  | /nas・/share接続と状態確認                                                                  |
| `umount`                         | `void`     | `public static`  | /nas・/share解除と状態確認                                                                  |
| `runCommand`                     | `String[]` | `private static` | 疎通確認後にコマンドを実行しログを記録する共通処理                                          |
| `waitForBecomeActive`            | `void`     | `public static`  | SSH接続可能になるまでポーリング待機する                                                     |
| `waitForBecomeActive(ci, limit)` | `void`     | `public static`  | 上限秒数指定の復帰待ち                                                                      |

更新時だけ3引数版にtrueを渡して終了コードを確認する。2引数版はfalseに委譲し、findmnt等の判定は従来どおり標準出力を使用する。

---

## 例外要件

| 例外クラス                   | 想定発生状況                                                                                                    |
|------------------------------|-----------------------------------------------------------------------------------------------------------------|
| `JSchException`              | SSH接続・チャンネル接続失敗                                                                                     |
| `InterruptedException`       | SSHコマンド実行中の割り込み・ポーリングスリープ中の割り込み                                                     |
| `IOException`                | SSHの標準出力・標準エラーの読み取り失敗・HTTP通信失敗・バージョンファイルのオープン失敗・管理端末の時刻取得失敗 |
| `RuntimeException`（非検査） | PaperMC正式版が全系列に見つからない場合・マウント状態不一致・復帰待ち超過・更新終了コード異常                   |

---

## 制約・注意事項

- ログはAplLog.getInstance()へ渡す。日時・サーバIP・ログレベルは受付時に付与され、専用スレッドが随時ファイルへ出力する。
- サーバごとの複数行を一括排他しないため、並列更新中は行が混在する。


- OS更新工程では、異なる接続先の `update`・`upgrade` が複数の `UpdateThread` から同時に呼ばれる。各台のコマンド順は維持する。


- バージョンファイルの親ディレクトリは存在し、実行ユーザに作成・上書き権限があること。十分なディスク容量を前提とし、
  `PrintStream` の書き込み・クローズ時のエラーフラグ確認は行わないこと。
- 初期疎通不可で全体の保守を開始しなかった場合や、ファイル出力到達前に例外が発生した場合はバージョンファイルを更新しないこと。
- `runCommand` はコマンド実行前に必ず `waitForBecomeActive` を呼ぶため、再起動中のサーバへも自動で待機・リトライが行われること。
- `isAlive` は `WksWorkFlow` の処理開始時疎通確認で使用し、全体の保守開始可否を判断するための判定値を返すこと。
- `movePaperMc` は `runCommand` を経由せず、`SshExec` を直接操作してコマンドを実行すること。SHA検証の結果によってコマンドの実行有無を制御する必要があるため、共通処理である
  `runCommand` には委譲できない設計となっている。
- `movePaperMc` におけるPl3xMapの旧ファイル削除（`CMD_PL3XMAP_RM`）は、新バージョンのダウンロード有無にかかわらず**常に実行
  **すること。これにより古いバージョンのPl3xMapが残留しないことを保証する。
- `wgetPaperMc` と `movePaperMc` の両方で独立してAPIを呼び出しバージョン情報を取得すること。
