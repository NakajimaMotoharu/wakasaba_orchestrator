# wakasaba_orchestrator 要件定義書：WksConstants

## 基本情報

| 項目             | 内容                                                                                         |
|------------------|----------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.parts.WksConstants`                                                                 |
| ファイル名       | `WksConstants.java`                                                                          |
| 種別             | class（public）                                                                              |
| 責務             | アプリケーション全体で使用する定数を一元管理する。インスタンス化は想定しない純粋な定数クラス |
| 主な依存クラス   | なし                                                                                         |

---

## 要求機能

### WC-01：定数の一元管理

- アプリケーション全体で使用するファイルパス・コマンド文字列・ログメッセージ・URL・JSON操作文字列・その他の設定値をすべてこのクラスに集約すること。
- 環境変更（ファイルパス・サーバ設定等）が必要な場合、このクラスのみを修正すれば対応できること。

### WC-08：サーバ識別定数

| 定数名            | 値  | 説明                          |
|-------------------|-----|-------------------------------|
| `SERVER_TEST`     | `0` | テストサーバ                  |
| `SERVER_PAPER`    | `1` | PaperMCサーバ                 |
| `SERVER_LLM`      | `2` | ローカルLLMサーバ             |
| `SERVER_SCHUBERT` | `3` | Schubertサーバ                |
| `SERVER_VPN`      | `4` | VPNサーバ                     |
| `SERVER_NAS`      | `5` | NASサーバ（共有操作から除外） |

### WC-09：実行モード定数

| 定数名       | 値      | 用途                       |
|--------------|---------|----------------------------|
| `MODE_DAILY` | `daily` | 通常業務：朝バッチ         |
| `MODE_STOP`  | `stop`  | 特殊業務：臨時の停止       |
| `MODE_START` | `start` | 特殊業務：電源投入後の起動 |

### WC-02：ファイルパス系定数

| 定数名                           | 値                                                     | 説明                                                        |
|----------------------------------|--------------------------------------------------------|-------------------------------------------------------------|
| `PATH_WAKASABA_EXEC`             | `/home/mini/wakasaba_orchestrator/`                    | 管理端末上の共通ディレクトリ                                |
| `PATH_EXEC_LOG`                  | `/home/mini/wakasaba_orchestrator/log/log_%s.txt`      | ログファイル出力先パス。`%s` にAplLog初回生成時刻を埋め込む |
| `PATH_PAPERMC_VERSION`           | `/home/mini/wakasaba_orchestrator/papermc_version.txt` | 管理端末上のPaperMCバージョンファイル出力先                 |
| `PATH_DL_PAPERMC`                | `/home/mini/download/paper.jar`                        | PaperMC JARのダウンロード先パス                             |
| `PATH_DL_PL3XMAP`                | `/home/mini/download/pl3xmap.jar`                      | Pl3xMap JARのダウンロード先パス                             |
| `PATH_PROD_PAPERMC`              | `/home/mini/mcs/prod/paper.jar`                        | PaperMC JAR本番配置先パス                                   |
| `PATH_PROD_PL3XMAP`              | `/home/mini/mcs/prod/plugins/pl3xmap.jar`              | Pl3xMap JAR本番配置先パス                                   |
| `PATH_BACKUP_SHELL`              | `/home/mini/mcs/shell/backup.sh`                       | バックアップシェルスクリプトのパス                          |
| `PATH_PROD_SCHUBERT_APP`         | `/home/mini/schubert/`                                 | Schubertアプリ格納ディレクトリ                              |
| `PATH_PROD_SCHUBERT_START_SHELL` | `/home/mini/schubert/start_schubert.sh`                | Schubert起動シェルパス                                      |
| `PATH_PROD_SCHUBERT_STOP_SHELL`  | `/home/mini/schubert/stop_schubert.sh`                 | Schubert停止シェルパス                                      |

`PATH_EXEC_LOG` は `PATH_WAKASABA_EXEC + "log/log_%s.txt"`、`PATH_PAPERMC_VERSION` は
`PATH_WAKASABA_EXEC + "papermc_version.txt"` として構成すること。既存ログの出力先は変更しないこと。

### WC-03：Linuxコマンド系定数

| 定数名                   | 値                                                                           | 説明                                                  |
|--------------------------|------------------------------------------------------------------------------|-------------------------------------------------------|
| `CMD_UPDATE`             | `sudo apt update`                                                            | パッケージリスト更新コマンド                          |
| `CMD_UPGRADE`            | `sudo apt upgrade -y`                                                        | パッケージアップグレードコマンド（自動承認）          |
| `CMD_REBOOT`             | `sudo shutdown -r now`                                                       | 即時再起動コマンド                                    |
| `CMD_SHUTDOWN`           | `sudo shutdown -h now`                                                       | リモート停止コマンド                                  |
| `CMD_WGET_PAPERMC`       | `wget -O /home/mini/download/paper.jar --user-agent="%s" %s`                 | PaperMCダウンロードコマンド。`%s` にUA・URLを埋め込む |
| `CMD_WGET_PL3XMAP`       | `wget -O /home/mini/download/pl3xmap.jar --user-agent="%s" %s`               | Pl3xMapダウンロードコマンド。`%s` にUA・URLを埋め込む |
| `CMD_PAPERMC_HASH`       | `sha256sum /home/mini/download/paper.jar`                                    | PaperMC JARのSHA256ハッシュ取得コマンド               |
| `CMD_PAPERMC_RM`         | `rm /home/mini/mcs/prod/paper.jar`                                           | 本番PaperMC JAR削除コマンド                           |
| `CMD_PAPERMC_MV`         | `mv /home/mini/download/paper.jar /home/mini/mcs/prod/paper.jar`             | PaperMC JARを本番へ移動するコマンド                   |
| `CMD_PL3XMAP_HASH`       | `sha512sum /home/mini/download/pl3xmap.jar`                                  | Pl3xMap JARのSHA512ハッシュ取得コマンド               |
| `CMD_PL3XMAP_RM`         | `rm /home/mini/mcs/prod/plugins/pl3xmap.jar`                                 | 本番Pl3xMap JAR削除コマンド                           |
| `CMD_PL3XMAP_MV`         | `mv /home/mini/download/pl3xmap.jar /home/mini/mcs/prod/plugins/pl3xmap.jar` | Pl3xMap JARを本番へ移動するコマンド                   |
| `CMD_PAPERMC_START`      | `sudo systemctl start papermc`                                               | PaperMCサービス起動コマンド                           |
| `CMD_PAPERMC_END`        | `sudo systemctl stop papermc`                                                | PaperMCサービス停止コマンド                           |
| `CMD_PAPERMC_BACKUP`     | `sh /home/mini/mcs/shell/backup.sh`                                          | バックアップシェル実行コマンド                        |
| `CMD_SCHUBERT_START`     | `sh /home/mini/schubert/start_schubert.sh`                                   | Schubert起動コマンド                                  |
| `CMD_SCHUBERT_END`       | `sh /home/mini/schubert/stop_schubert.sh`                                    | Schubert停止コマンド                                  |
| `CMD_DO_NOTHING`         | `:`                                                                          | Bashのno-opコマンド。SSH疎通確認用                    |
| `CMD_WAIT_ONE_MIN`       | `sleep 60`                                                                   | 管理端末での固定60秒待機コマンド                      |
| `CMD_SLEEP_SHUTDOWN`     | `(sleep 60 && sudo shutdown -r now) &`                                       | 60秒後にバックグラウンドで再起動するコマンド          |
| `CMD_SHELL_HEAD`         | `sh`                                                                         | シェル実行コマンド（ProcessBuilder用）                |
| `CMD_SHELL_OPTION`       | `-c`                                                                         | シェル実行オプション（ProcessBuilder用）              |
| `CMD_MOUNT_NAS`          | `sudo mount /nas`                                                            | NAS共有接続                                           |
| `CMD_UMOUNT_NAS`         | `sudo umount /nas`                                                           | NAS共有解除                                           |
| `CMD_MOUNT_STATUS_NAS`   | `findmnt /nas`                                                               | NASマウント有無確認                                   |
| `CMD_MOUNT_SHARE`        | `sudo mount /share`                                                          | SHARE共有接続                                         |
| `CMD_UMOUNT_SHARE`       | `sudo umount /share`                                                         | SHARE共有解除                                         |
| `CMD_MOUNT_STATUS_SHARE` | `findmnt /share`                                                             | SHAREマウント有無確認                                 |
| `CMD_GET_TIME`           | `date '+%s'`                                                                 | 管理端末のUNIX時刻（秒）取得                          |

### WC-04：ログメッセージ系定数

| 定数名                   | 値                        | 説明                             |
|--------------------------|---------------------------|----------------------------------|
| `LOG_LEVEL_SYSTEM`       | `SYS`                     | システムログ                     |
| `LOG_LEVEL_APPLICATIONS` | `APL`                     | アプリログ                       |
| `LOG_LEVEL_COMMAND`      | `CMD`                     | コマンドログ                     |
| `LOG_LEVEL_EXCEPTION`    | `ERR`                     | 標準エラー・例外・異常メッセージ |
| `LOG_LEVEL_OUTPUT`       | `OUT`                     | 標準出力ログ                     |
| `LOG_PARTS_DOL`          | `$ `                      | CMD本文接頭辞                    |
| `LOG_PARTS_LF`           | `\n`                      | LF改行                           |
| `LOG_FORMAT`             | `[%s %s %s]: %s ＋ LF`    | 日時・サーバIP・レベル・本文     |
| `LOG_START_MESSAGE`      | `BATCH MAINTENANCE START` | 開始通知                         |
| `LOG_FINISH_MESSAGE`     | `BATCH MAINTENANCE END`   | 終了通知                         |

### WC-05：URLフォーマット系定数

| 定数名                | 値                                                             | 説明                                                        |
|-----------------------|----------------------------------------------------------------|-------------------------------------------------------------|
| `URL_PAPERMC_VERSION` | `https://fill.papermc.io/v3/projects/paper`                    | PaperMCバージョン一覧取得API                                |
| `URL_PAPERMC_DL_URL`  | `https://fill.papermc.io/v3/projects/paper/versions/%s/builds` | PaperMCビルド情報取得API。`%s` にバージョン文字列を埋め込む |
| `URL_PL3XMAP_DL_URL`  | `https://api.modrinth.com/v2/project/pl3xmap/version`          | Modrinth APIによるPl3xMapバージョン情報取得                 |

### WC-06：JSON操作文字列系定数

| 定数名               | 値               | 説明                                                 |
|----------------------|------------------|------------------------------------------------------|
| `JSON_PAPERMC_GV`    | `versions`       | PaperMC APIのバージョン一覧キー                      |
| `JSON_PAPERMC_DL`    | `downloads`      | PaperMC APIのダウンロード情報キー                    |
| `JSON_PAPERMC_SD`    | `server:default` | PaperMC APIのサーバ種別キー                          |
| `JSON_PAPERMC_URL`   | `url`            | PaperMC APIのダウンロードURLキー                     |
| `JSON_PAPERMC_CS`    | `checksums`      | PaperMC APIのチェックサム情報キー                    |
| `JSON_PAPERMC_SHA`   | `sha256`         | PaperMC APIのSHA256値キー                            |
| `JSON_PL3XMAP_GV`    | `game_versions`  | Modrinth APIの対応ゲームバージョンキー               |
| `JSON_PL3XMAP_FILES` | `files`          | Modrinth APIのファイル情報キー                       |
| `JSON_PL3XMAP_URL`   | `url`            | Modrinth APIのダウンロードURLキー                    |
| `JSON_PL3XMAP_HASH`  | `hashes`         | Modrinth APIのハッシュ情報キー                       |
| `JSON_PL3XMAP_SHA`   | `sha512`         | Modrinth APIのSHA512値キー                           |
| `JSON_ES`            | （空文字）       | 正式版探索時のバージョン文字列の初期値               |
| `JSON_HYPHEN`        | `-`              | pre・rc等の除外判定文字                              |
| `JSON_REPLACE_DQ`    | `"`              | JSONノード文字列のダブルクオーテーション（除去対象） |
| `JSON_REPLACE_ES`    | （空文字）       | ダブルクオーテーション除去後の置換文字列             |

### WC-07：その他の定数

| 定数名                         | 値                                                                           | 説明                                                     |
|--------------------------------|------------------------------------------------------------------------------|----------------------------------------------------------|
| `OTHER_PAPERMC_EXCEPTION`      | `No official version was found.`                                             | 正式版未検出時の実行時例外メッセージ                     |
| `OTHER_ARGS_MSG`               | `The length of the arguments must be 2.`                                     | 引数個数不正時のUSAGEメッセージ                          |
| `OTHER_MODE_NOTFOUND`          | `The mode you specified could not be found: %s`                              | 未知モードのERRメッセージ（%sは指定値）                  |
| `OTHER_TIME_ZONE`              | `Asia/Tokyo`                                                                 | 日時文字列生成に使用するタイムゾーン                     |
| `OTHER_DATE_TIME_FMT`          | `yyyyMMddHHmmss`                                                             | 日時フォーマット文字列                                   |
| `OTHER_USER_AGENT`             | `wakasaba_orchestrator/1.0`                                                  | HTTPリクエストのUser-Agent文字列                         |
| `OTHER_SERVER_INFO`            | `{host: "%s", port: %d, user: "%s"}`                                         | サーバ情報のログ出力フォーマット（秘密鍵パスを含まない） |
| `OTHER_CHANNEL_EXEC_OPTION`    | `exec`                                                                       | JSchの `openChannel` に渡すチャンネル種別                |
| `OTHER_SSH_CONFIG`             | `StrictHostKeyChecking`                                                      | SSH接続設定キー（known_hostsチェック）                   |
| `OTHER_SSH_CONFIG_VAL`         | `no`                                                                         | known_hostsチェックを無効化する設定値                    |
| `OTHER_IP_LOCALHOST`           | `localhost`                                                                  | 管理端末のログIP欄                                       |
| `OTHER_CMD_RET_ABNORMAL`       | `The command terminated abnormally: host = %s: exit_code = %d: command = %s` | 更新異常時の対象ホスト・終了コード・コマンド             |
| `OTHER_NOT_ALIVE_MSG`          | `Servers Not Active`                                                         | 初期疎通不可で全体の保守を開始しない場合の警告ログ       |
| `OTHER_CONNECTION_CHECK`       | `Checking Connection`                                                        | 初期疎通確認対象の接続情報                               |
| `OTHER_MOUNT_STATUS_EXCEPTION` | `The mount status is not normal.`                                            | マウント状態不一致の実行時例外                           |
| `SERVER_REBOOT_WAIT_LIMIT`     | `600`                                                                        | 各サーバの再起動後復帰待ち目安（秒）                     |
| `OTHER_REBOOT_EXCEPTION`       | `The server did not restart successfully: %s`                                | 復帰待ち超過の例外（接続情報を埋込）                     |

---

## 要求インタフェース

- 全定数は `public static final` として宣言すること。
- インスタンス化は不要な設計とすること（必要に応じて privateコンストラクタを定義してよい）。

---

## 制約・注意事項

- アプリケーション関連ファイルパスは `/home/mini/` 以下に固定されており、実行環境に依存する。環境変更時はこのクラスの定数のみを修正すれば対応できること。
- ファイルパスに依存するすべてのコマンド定数（`CMD_WGET_PAPERMC` / `CMD_WGET_PL3XMAP` /
  `CMD_PAPERMC_HASH` / `CMD_PAPERMC_RM` / `CMD_PAPERMC_MV` /
  `CMD_PL3XMAP_HASH` / `CMD_PL3XMAP_RM` / `CMD_PL3XMAP_MV` /
  `CMD_PAPERMC_BACKUP` / `CMD_SCHUBERT_START` / `CMD_SCHUBERT_END`
  ）はパス定数のコンパイル時定数連結で組み立てられているため、パス定数を変更するとこれらすべてのコマンド定数に自動反映されること。
- 本クラスはインスタンス化を意図しないが、現在の実装では private コンストラクタが定義されていない。設計意図をコードで明示するために
  private コンストラクタの追加を検討すること。
