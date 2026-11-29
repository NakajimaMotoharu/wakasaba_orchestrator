# 補足資料：例外・エラーハンドリング方針

## 概要

例外の伝播経路と、AplLogによるERR記録・終了処理を定義する。

---

## 基本方針

- 各部品は個別の自動回復を行わず、業務例外をMainまで伝播する。
- MainはワークフローのExceptionを捕捉し、AplLog.outExceptionLog(localhost, e)へ渡す。
- AplLogはprintStackTraceで例外全体を文字列化し、型・メッセージ・発生箇所・原因・Suppressedを各行のERRとして受付する。
- MainはSYS終了ログ追加→endOfLogOutput→joinで受付済みログの出力完了を待つ。
- 初回getInstanceのオープン失敗はワークフロー用catchの外でIOExceptionとして伝播する。Errorは捕捉しない。
- ログスレッドのsleep割り込みは内部でERRを追加して継続する。通知後は追加受付しない。Mainのjoin割り込みは上位へ伝播する。
- PrintStreamの書き込み・クローズ時のエラーフラグ検査は追加しない。

---

## 例外の種類と発生箇所

### 検査例外（Checked Exception）

| 例外クラス                               | 主な発生箇所                          | 原因                                                                                                         |
|------------------------------------------|---------------------------------------|--------------------------------------------------------------------------------------------------------------|
| `FileNotFoundException`（`IOException`） | `SshCommand.wgetPaperMc`              | 管理端末上のPaperMCバージョンファイルのオープン失敗                                                          |
| `IOException`                            | `Main.getServersData`                 | 接続先一覧ファイルの読み込み失敗                                                                             |
| `IOException`                            | `ConnectionInformation.getCiFromFile` | 接続情報ファイルの読み込み失敗                                                                               |
| `IOException`                            | `SshExec.execute`                     | SSH標準出力の読み取り失敗                                                                                    |
| `IOException`                            | `ErrLog.exceptionDetection`           | 標準エラーの読み取り・ログ初期化で保持した例外を実行側へ再送出                                               |
| `IOException`                            | `BashExec.runCommand`                 | ローカルプロセスの起動・出力読み取り失敗                                                                     |
| `IOException`                            | `Curl.exec`                           | HTTPリクエストのネットワーク障害                                                                             |
| `FileNotFoundException`（`IOException`） | `AplLog.getInstance`                  | ログ初回オープン失敗                                                                                         |
| `InterruptedException`                   | `Main`のAplLog.join                   | 出力終了待ち中の割り込み                                                                                     |
| `InterruptedException`                   | `SshExec.execute`                     | SSH待機またはErrLog.join中の割り込み                                                                         |
| `InterruptedException`                   | `SshCommand.waitForBecomeActive`      | ポーリングスリープ中の割り込み                                                                               |
| `InterruptedException`                   | `BashExec.runCommand`                 | プロセスまたはErrLogの終了待ち中の割り込み                                                                   |
| `InterruptedException`                   | `Curl.exec`                           | HTTPリクエスト待機中の割り込み                                                                               |
| `JSchException`                          | `SshExec.isAlive`                     | SSHセッション生成エラー。`session.connect(60000)` が投げるすべての `JSchException` を吸収して `false` を返す |
| `JSchException`                          | `SshExec.execute`                     | SSH接続・チャンネル接続失敗                                                                                  |

### 非検査例外（Unchecked Exception）

| 例外クラス                  | 主な発生箇所                              | 原因                                                  |
|-----------------------------|-------------------------------------------|-------------------------------------------------------|
| `RuntimeException`          | `PaperUrlGen.getPaperMcVersion`           | 全系列に正式版が見つからない（空の一覧を含む）        |
| `RuntimeException`          | `UpdateThread.exceptionDetection`         | 子スレッドが保持したその他Exceptionを原因付きで再送出 |
| `RuntimeException`          | `SshExec.execute` / `BashExec.runCommand` | 監視対象の更新コマンドが0以外で終了（SSHの-1を含む）  |
| `RuntimeException`          | `ErrLog.exceptionDetection`               | 読み取りスレッド内のその他Exceptionを原因付きで再送出 |
| `RuntimeException`          | `SshCommand.mount` / `umount`             | マウント有無が期待状態と不一致                        |
| `RuntimeException`          | `SshCommand.waitForBecomeActive`          | 失敗したSSH接続試行後、指定秒数の経過を検出           |
| `NumberFormatException`     | `BashExec.getNowTime`                     | UNIX時刻の先頭行をlongに変換できない                  |
| `NumberFormatException`     | `ConnectionInformation.getCiFromFile`     | 接続情報ファイルの2行目が整数値でない                 |
| `IndexOutOfBoundsException` | `Main.getServersData`                     | 一覧が6行未満。7行目以降は未使用で例外にしない        |
| `IndexOutOfBoundsException` | `ConnectionInformation.getCiFromFile`     | 接続情報ファイルが4行未満                             |
| `JacksonException` (非検査) | `PaperUrlGen` 全メソッド                  | JSONパース失敗（APIレスポンス形式の変更等）           |
| `NullPointerException`      | `PaperUrlGen` 全メソッド                  | JSONのキーが存在しない場合                            |

---

## 異常時運用

- 初期疎通不可では対象のAPLとlocalhostのERR（Servers Not Active）を記録して保守せず復帰する。
- マウント状態不一致、SSH復帰待ち超過、PaperMC正式版未検出等は例外で後続工程を中止する。
- 正式版未検出時のメッセージはOTHER_PAPERMC_EXCEPTION（No official version was found.）。
- 自動復旧・ロールバックは行わず、運用者がログを確認して手動復旧する。
- PaperMCの例外でもSchubertを起動しない。初期疎通確認の接続失敗以外は成功扱いにしない。
- バージョンファイル出力到達前の例外時は以前の内容が残る。ファイル形式・出力時点はNo.308から変更しない。

---

## 並列更新の例外伝播（No.310）

子スレッドは例外を保持して終了し、親は全join後に一覧順で検出する。
JSchException・IOException・InterruptedExceptionは同じ例外を再送出し、その他ExceptionはRuntimeException(cause)とする。
開始済みのほかの更新をキャンセルせず、例外の集約も行わない。親のjoin割り込み時も子のキャンセルは追加しない。

```
SshExec / BashExec / Curl / PaperUrlGen 等
 → SshCommand / UpdateThread / WksWorkFlow
 → Main.catch(Exception)
 → AplLog.outExceptionLog(localhost, e)
 → キューへ各行ERR追加 → AplLog.runがファイルへ随時出力
 → Main: SYS終了 → 受付終了 → join

AplLog初回オープン失敗 → Main.throws IOException → JVM
AplLog.join割り込み → Main.throws InterruptedException → JVM
```

## 特例：`SshExec.isAlive()` の例外吸収

`SshCommand.waitForBecomeActive()` → `SshExec.isAlive()` の流れにおいて、  
`session.connect(60000)` が投げるすべての `JSchException` は `isAlive()` 内で `false` として吸収される。

```java
public class SshExec {
    public boolean isAlive() throws JSchException {
        // 略
        try {
            session.connect(60000);
        } catch (JSchException e) {
            return false;  // 接続失敗 = サーバ未応答として扱う
        }
        // 略
    }
}
```

これにより、`daily` の再起動指示後と `start` の電源投入後にSSH復帰を待てる。`stop` は停止指示後の復帰を待たない。
なお、`getSessionInstance()` 内での `JSchException`（秘密鍵読込失敗等）は吸収されず上位に伝播する。

---

## ログ未出力・不完全出力のケース

| 状況                     | 結果                                                                                      |
|--------------------------|-------------------------------------------------------------------------------------------|
| 引数が2つでない          | USAGEのみ。AplLogとファイルは作成しない                                                   |
| 一覧が読めない・6行未満  | 開始ログ後にlocalhostのERRとSYS終了を記録。モード判定前に中止                             |
| 一覧読込成功・未知モード | `OTHER_MODE_NOTFOUND` 付き例外をERRに直接記録。個別ファイルは開かず、サーバ操作も行わない |
| 初回ログオープン失敗     | 開始ログ前にIOException。ワークフローを開始しない                                         |
| 業務例外                 | それまでのログと例外各行ERR、SYS終了を記録して終了                                        |
| 終了通知後の追加         | 受付せず破棄する。全発行処理完了後に通知する運用前提                                      |
| コマンド実行途中の異常   | 既に登録したOUT・ERRは残る。未読の行やログ受付終了後の行まで記録される保証はない          |

---

## 更新異常時の運用

- 対象はリモート・管理端末の `sudo apt update` と `sudo apt upgrade -y`
  。終了コード0のみ正常とし、非ゼロ（SSHでコードを取得できない場合の-1を含む）は対象ホスト・終了コード・コマンド付き例外とする。接続や読み取り自体の失敗では、終了コードを得られないこともある。
- 標準エラーの行は対象ホストのERRであり、それだけで更新失敗とはしない。Mainが受け取った例外はlocalhostのERRとなる。SYS終了ログも成功の証明ではない。
- 更新異常は低頻度と想定し、発生時はインシデントとして後続工程を中止する。リモート更新失敗なら全更新スレッドの終了確認後、再起動工程に進まない。管理端末の更新失敗なら管理端末の遅延再起動を起動しない。
- バッチから開始済みのaptを明示的に停止しない。ただしJavaの異常やSSH切断後の完走は保証せず、結果として更新が中断されることは許容する。自動再試行・自動復旧は行わず、ERRログを基に対象ホストの更新状況を確認し、個別に復旧する。
