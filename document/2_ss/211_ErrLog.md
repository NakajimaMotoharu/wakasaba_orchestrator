# クラス詳細設計：ErrLog

## 基本情報

| 項目             | 内容                                                                      |
|------------------|---------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.util.ErrLog`                                                     |
| ファイル名       | `ErrLog.java`                                                             |
| 種別             | class（public、Thread継承）                                               |
| 責務             | コマンドの標準エラーを並行して読み、対象ホストのERRとして行単位で登録する |
| 依存クラス       | [AplLog](210_AplLog.md)                                                   |

---

## フィールド一覧

| 名称                    | 型・修飾子                      | 用途                                 |
|-------------------------|---------------------------------|--------------------------------------|
| `hostName`              | `private final String`          | ERRのホスト欄                        |
| `inputStream`           | `private final InputStream`     | コマンドの標準エラー                 |
| `fileNotFoundException` | `private FileNotFoundException` | ログ初期化等の失敗を保持。初期値null |
| `ioException`           | `private IOException`           | その他の入出力失敗を保持。初期値null |
| `exception`             | `private Exception`             | その他の例外を保持。初期値null       |

## メソッド詳細

### `public ErrLog(String hostName, InputStream inputStream)`

ホストとストリームをフィールドに設定する。コンストラクタ内でスレッド起動やログファイルのオープンは行わない。

### `public void run()`

1. `new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))` を生成する。
2. `readLine()` がnullなら終了する。それ以外（空行を含む）は `AplLog.getInstance().outExceptionLog(hostName, line)`
   に渡し、次の行を読む。
3. ループ内の例外はFileNotFoundException、IOException、その他Exceptionの順に捕捉し、対応するフィールドへ保存して終了する。ERRの文面から例外を生成する処理はない。

### `public void exceptionDetection() throws IOException`

保存済みのFileNotFoundExceptionまたはIOExceptionがあればそのまま送出し、その他のExceptionは
`new RuntimeException(exception)` で送出する。すべてnullなら何もしない。

## 呼び出し側との契約

- 正常経路は実行側がErrLogの終了を確認してから例外を照会する。Bash側で標準出力の読取に失敗した場合など、すべての異常経路でjoinや例外照会を行うわけではない。
- ErrLog自身はチャネルの切断、プロセス終了、ログファイルのクローズを行わない。ファイルに書き出すのはAplLogである。
