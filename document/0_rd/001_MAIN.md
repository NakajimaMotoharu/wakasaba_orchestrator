# wakasaba_orchestrator 要件定義書：Main

## 基本情報

| 項目             | 内容                                                                                                   |
|------------------|--------------------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.main.Main`                                                                                    |
| ファイル名       | `Main.java`                                                                                            |
| 種別             | class（public）                                                                                        |
| 責務             | 引数検証・接続先一覧の読込・モード別ワークフロー起動・AplLogによる開始/例外/終了ログ受付と出力終了待ち |
| 主な依存クラス   | `WksWorkFlow`、`WksConstants`、`AplLog`                                                                |

---

## 要求機能

### MN-01：引数検証

モードと接続先一覧の2引数を要求すること。個数が異なる場合はUSAGEを表示し、ログ初期化を行わないこと。

### MN-02：ログ初期化と開始通知

Mainで初回getInstanceを完了し、localhostのSYSでLOG_START_MESSAGEを追加してから業務処理を開始すること。

### MN-03：例外記録と終了待ち

ワークフローのExceptionを捕捉してlocalhostのERRへ渡し、終了ログ追加・受付終了通知・joinの順で出力を完了させること。
例外を理由とする自動復旧は行わないこと。

---

## 要求インタフェース

| メソッド名                        | 戻り値型   | 修飾子           | 要件                                                |
|-----------------------------------|------------|------------------|-----------------------------------------------------|
| `main(String[] args)`             | `void`     | `public static`  | 2引数検証・一覧読込・モード分岐・ログ開始／終了管理 |
| `getServersData(String filePath)` | `String[]` | `private static` | 接続先一覧の先頭6行を順序どおりに返す               |

---

## 要求処理順序

```
1. Mainで2引数を検証
2. AplLog.getInstance(): 初回だけ生成・ファイルオープン・自動start
3. MainがlocalhostのSYS開始ログを追加
4. 接続先一覧を読み、モードに対応するワークフローを実行する
5. 一覧読込・ワークフローの例外、または未知モードのメッセージ付き例外をlocalhostのERRに追加
6. 全ログ発行処理の完了後、MainがlocalhostのSYS終了ログを追加
7. endOfLogOutput(): 受付終了を通知（この呼び出しだけでは完了待ちしない）
8. AplLogは受付済みログを排出し、PrintStreamをcloseして終了
9. Mainはjoin()で出力スレッドの終了を待って復帰
```

| モード  | 呼び出し先                  | 処理範囲                                                                             |
|---------|-----------------------------|--------------------------------------------------------------------------------------|
| `daily` | `execScheduledJob(servers)` | 朝バッチ。従来どおり全機を保守し、最後に管理端末を更新・再起動する                   |
| `stop`  | `execShutdown(servers)`     | 全機疎通確認 → 両サービス停止・60秒待機 → NAS以外の共有解除 → 全リモート機に停止指示 |
| `start` | `execStart(servers)`        | 外部で電源投入した全機のSSH復帰待ち → NAS以外の共有復旧 → PaperMC・Schubert起動      |

`getServersData(args[1])` はモード判定より先に実行する。先頭6行のパスをサーバ0～5の順で返す。7行目以降は無視する。

引数個数不正時は `System.out.println(OTHER_ARGS_MSG)` のみで終了する。
開始メッセージは `BATCH MAINTENANCE START`、終了メッセージは `BATCH MAINTENANCE END`。
Mainの公開ログフィールド・一括ファイル出力・日時生成は廃止し、AplLogへ責務を移す。

---

## 例外要件

| 箇所            | 例外                                              | 扱い                                                       |
|-----------------|---------------------------------------------------|------------------------------------------------------------|
| 初回getInstance | FileNotFoundException（IOException）              | 開始ログ追加前の失敗。ワークフロー用catchの外で上位へ伝播  |
| 接続先一覧読込  | IOException、6行未満はIndexOutOfBoundsException等 | localhostのERRに記録。モード判定・ホスト操作には進まない   |
| 未知のモード    | `OTHER_MODE_NOTFOUND` 付きRuntimeExceptionを生成  | throwはせず、localhostのERRに直接渡して共通終了処理へ      |
| ワークフロー    | Exception                                         | AplLog.outExceptionLog(localhost, e)へ渡し、終了処理へ進む |
| AplLog.join     | InterruptedException                              | mainのthrowsで上位へ伝播                                   |

Errorは捕捉対象外であり、正常な終了処理・ログ完了を保証しない。

---

## 制約・注意事項

- ログのファイル名はAplLog初回生成時刻で決まり、バッチ終了時刻ではない。
- 全ログ発行スレッドの完了後に最終ログを追加する通常経路を前提とする。
- endOfLogOutputは非同期の終了通知であり、ファイルクローズの完了確認にはjoinが必要。
- ファイル出力先の存在と権限を事前に用意する。詳細は同階層のAplLog設計書を参照。
