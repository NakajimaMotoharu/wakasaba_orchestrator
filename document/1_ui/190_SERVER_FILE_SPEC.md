# wakasaba_orchestrator 基本設計書 補足：接続情報ファイル仕様

## 概要

起動引数は第1引数がモード、第2引数が接続先一覧ファイルのパス。Mainはまず一覧を読み、選択されたワークフローが一覧中の各ファイルを
`ConnectionInformation.getCiFromFile()` でSSH接続情報に変換する。

## 接続先一覧ファイル

UTF-8で1行につき1つの接続情報ファイルのパスを記載する。例：`/path/to/servers.txt`

```text
/path/to/server0.txt
/path/to/server1.txt
/path/to/server2.txt
/path/to/server3.txt
/path/to/server4.txt
/path/to/server5.txt
```

先頭6行を順に使用し、7行目以降は読み込んでも操作対象にはしない。6行未満は一覧の解析時に例外となる。行のトリムや空行・コメント行の読み飛ばしはしない。相対パスは一覧の親ディレクトリではなく、Javaプロセスの作業ディレクトリが基準となる。

---

## 個別接続情報ファイル

テキストファイル（UTF-8推奨）で、**1行1値**の形式。行の順番は固定。

```
<host>
<port>
<user>
<key>
```

### 各行の仕様

| 行番号 | 項目 | 型     | 説明                              | 例                       |
|--------|------|--------|-----------------------------------|--------------------------|
| 1行目  | host | 文字列 | SSH接続先IPアドレスまたはホスト名 | `192.168.1.100`          |
| 2行目  | port | 整数   | SSH接続ポート番号                 | `22`                     |
| 3行目  | user | 文字列 | SSH接続ユーザ名                   | `mini`                   |
| 4行目  | key  | 文字列 | SSH認証用秘密鍵ファイルの絶対パス | `/home/mini/.ssh/id_rsa` |

### ファイル例

```
192.168.1.100
22
mini
/home/mini/.ssh/id_rsa
```

---

## 実行コマンド例

モードごとの独立した実行例（連続実行する手順ではない）。

```bash
# 朝バッチ（定期実行）
java -jar wakasaba_orchestrator-1.0-SNAPSHOT-all.jar daily /path/to/servers.txt
# 停止（臨時・手動）
java -jar wakasaba_orchestrator-1.0-SNAPSHOT-all.jar stop /path/to/servers.txt
# 起動（外部で電源を入れた後、手動）
java -jar wakasaba_orchestrator-1.0-SNAPSHOT-all.jar start /path/to/servers.txt
```

| 一覧の行 / 配列添字  | 対象サーバ           | 朝バッチの処理内容                                                   |
|----------------------|----------------------|----------------------------------------------------------------------|
| 1行目 / `servers[0]` | サーバ0              | OSアップデート・アップグレード・再起動                               |
| 2行目 / `servers[1]` | サーバ1（PaperMC）   | 共有解除・OS更新・再起動・共有復旧後にバックアップ・取得・配置・起動 |
| 3行目 / `servers[2]` | サーバ2              | OSアップデート・アップグレード・再起動                               |
| 4行目 / `servers[3]` | サーバ3（Schubert）  | 停止・共有解除・OS更新・再起動・共有復旧・起動                       |
| 5行目 / `servers[4]` | サーバ4（VPNサーバ） | OSアップデート・アップグレード・再起動                               |
| 6行目 / `servers[5]` | サーバ5（NAS）       | OS更新・再起動・復帰待ち（自身への共有操作は除外）                   |

---

どのモードでも個別ファイルを6件すべて読み込んでからサーバを操作する。`daily`・`stop` は全機の初期疎通を確認し、`start`
は全機のSSH復帰を待つ。共有操作はサーバ0～4のみ、管理端末のOS更新・遅延再起動は `daily` のみ。

## 注意事項

- 行末の空白・改行コードに注意。`Files.readAllLines()` は改行文字を除いた行を返すが、行末スペースはそのまま含まれる。
- 2行目（port）が整数値に変換できない場合、`NumberFormatException`（非検査例外）が発生してプログラムが異常終了する。
- ファイルが4行未満の場合、`IndexOutOfBoundsException`（非検査例外）が発生する。
- 秘密鍵ファイルはSSH公開鍵認証に対応したOpenSSH形式を想定している（JSchの `addIdentity` に準拠）。
- セキュリティ上、接続情報ファイルのパーミッションは適切に制限すること（`chmod 600` 推奨）。

接続情報の読み込み処理の詳細については [105_CONNECTION_INFORMATION.md](./105_CONNECTION_INFORMATION.md) を参照。
