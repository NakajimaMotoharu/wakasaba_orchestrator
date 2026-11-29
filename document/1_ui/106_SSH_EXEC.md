# wakasaba_orchestrator 基本設計書：SshExec

## 基本情報

| 項目             | 内容                                                                                                                                                                          |
|------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.util.SshExec`                                                                                                                                                        |
| ファイル名       | `SshExec.java`                                                                                                                                                                |
| 種別             | class（public）                                                                                                                                                               |
| 責務             | JSch ライブラリを使用して SSH セッションを確立し、1コマンドを実行して標準出力を返す。接続確認（疎通チェック）機能も提供する                                                   |
| 主な依存クラス   | `ConnectionInformation`、`WksConstants`、`AplLog`、`ErrLog`                                                                                                                   |
| 依存ライブラリ   | `com.jcraft.jsch.JSch`、`com.jcraft.jsch.Session`、`com.jcraft.jsch.ChannelExec`（build.gradle: `com.github.mwiede:jsch`、JCraft 版 JSch のフォーク版が同パッケージ名で提供） |

---

## フィールド一覧

| フィールド名    | 型                      | 修飾子          | 説明                                                      |
|-----------------|-------------------------|-----------------|-----------------------------------------------------------|
| `ci`            | `ConnectionInformation` | `private final` | SSH 接続に使用するサーバ接続情報                          |
| `cmd`           | `String`                | `private final` | 実行対象コマンド文字列                                    |
| `checkExitCode` | `boolean`               | `private final` | 終了コードの確認有無。2引数版はfalse                      |
| `executed`      | `boolean`               | `private`       | コマンドの実行済みフラグ（2重実行防止用）。初期値 `false` |

---

## コンストラクタ

`SshExec(ConnectionInformation ci, String cmd, boolean checkExitCode)` は接続情報、コマンド、終了コード確認フラグを保持し、
`executed` をfalseとする。2引数版は `this(ci, cmd, false)` に委譲する。

---

## メソッド一覧

| メソッド名           | 戻り値型   | 修飾子    | 説明                                                |
|----------------------|------------|-----------|-----------------------------------------------------|
| `isAlive`            | `boolean`  | `public`  | 対象サーバへの SSH 接続可否を確認して返す           |
| `execute`            | `String[]` | `public`  | コマンドを実行し、標準出力を行配列で返す            |
| `getSessionInstance` | `Session`  | `private` | JSch セッションインスタンスを生成して返す（未接続） |

---

## 処理フロー

### `isAlive()`

疎通確認の接続タイムアウトは `session.connect(60000)`（60000ミリ秒＝60秒）に固定する。
初期疎通確認と復帰待ちに共用し、通常のコマンド実行用 `execute()` の接続方式は変更しない。

`SshCommand.waitForBecomeActive()` から呼ばれ、サーバ応答確認のポーリングに使用される。

```
1. getSessionInstance() → session
2. session.connect(60000) を試みる
   成功 → session.disconnect()、true を返す
   JSchException 発生 → false を返す（すべて吸収）
```

---

### `execute()`

SSH セッションを確立し、コマンドを `ChannelExec` モードで実行する。標準出力を全行収集して配列で返す。

```
1. executedならnullを返す。初回はexecutedをtrueにする
2. セッションを接続し、execチャネルにcmdを設定する
3. getInputStream()で標準出力を取得し、getErrStream()とci.host()でErrLogを生成する
4. チャネルを接続し、UTF-8の標準出力リーダーを生成してErrLogをstartする
5. 標準出力をreadLine()でEOFまで読み、各行をOUTとして登録し、返却用リストにも追加する
6. チャネルが閉じるまで1秒間隔で待つ
7. checkExitCodeがtrueならgetExitStatus()を確認し、0以外なら対象ホスト・終了コード・コマンド付き例外
8. finallyで接続済みのチャネル、セッションの順に切断し、起動済みで動作中のErrLogをjoinする
9. 正常経路ではErrLog.exceptionDetection()後、標準出力だけをString[]で返す
```

---

### `getSessionInstance()` ※private

```
1. new JSch() → jSch
2. jSch.addIdentity(ci.key())  ← 秘密鍵を登録
3. jSch.getSession(ci.user(), ci.host(), ci.port()) → session
4. session.setConfig("StrictHostKeyChecking", "no")  ← known_hosts チェック無効化
5. session を返す（この時点では未接続）
```

---

## 例外

| メソッド名 | 例外クラス             | 発生条件                                                                                                                      |
|------------|------------------------|-------------------------------------------------------------------------------------------------------------------------------|
| `isAlive`  | `JSchException`        | セッション生成失敗（秘密鍵読込エラー等）。`session.connect(60000)` が投げるすべての `JSchException` を吸収して `false` を返す |
| `execute`  | `JSchException`        | SSH 接続・チャンネル接続失敗                                                                                                  |
| `execute`  | `IOException`          | 標準出力・標準エラーの読み取り、またはログ初期化失敗                                                                          |
| `execute`  | `InterruptedException` | チャネル終了待ちまたはErrLog.join中の割り込み                                                                                 |
| `execute`  | `RuntimeException`     | 監視対象コマンドの終了コードが0以外（-1を含む）、またはErrLog内のその他例外                                                   |

---

## 設計上の注意点

- `executed` フラグにより、同一インスタンスで `execute()` を2回呼ぶことはできない。再実行が必要な場合は新しいインスタンスを生成する。
- `StrictHostKeyChecking=no` により known_hosts 検証を行わないため、再起動後のサーバへの接続が失敗しない。
- `isAlive()` における `session.connect(60000)` が投げるすべての `JSchException` は吸収して `false` を返す。
  `getSessionInstance()` 内での
  `JSchException`（秘密鍵読込失敗等）は呼出し元に伝播する。
- 標準出力のEOFとチャネルの終了は別に確認する。標準エラーの行だけでは失敗と判定しない。
