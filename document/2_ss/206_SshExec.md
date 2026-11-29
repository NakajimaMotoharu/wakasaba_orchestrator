# クラス詳細設計：SshExec

## 基本情報

| 項目             | 内容                                                                                                                                                                          |
|------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| 完全修飾クラス名 | `com.wks.util.SshExec`                                                                                                                                                        |
| ファイル名       | `SshExec.java`                                                                                                                                                                |
| 種別             | class（public）                                                                                                                                                               |
| 責務             | JSch ライブラリを使用してSSHセッションを確立し、1コマンドを実行して標準出力を返す。接続確認（疎通チェック）機能も提供する                                                     |
| 依存クラス       | `ConnectionInformation`, `WksConstants`、`AplLog`、`ErrLog`                                                                                                                   |
| 依存ライブラリ   | `com.jcraft.jsch.JSch`, `com.jcraft.jsch.Session`, `com.jcraft.jsch.ChannelExec`（build.gradle: `com.github.mwiede:jsch`、JCraft 版 JSch のフォーク版が同パッケージ名で提供） |

---

## フィールド一覧

| フィールド名    | 型                      | 修飾子          | 説明                                                      |
|-----------------|-------------------------|-----------------|-----------------------------------------------------------|
| `ci`            | `ConnectionInformation` | `private final` | SSH接続に使用するサーバ接続情報                           |
| `cmd`           | `String`                | `private final` | 実行対象コマンド文字列                                    |
| `checkExitCode` | `boolean`               | `private final` | 終了コードの確認有無。2引数版はfalse                      |
| `executed`      | `boolean`               | `private`       | コマンドの実行済みフラグ（2重実行防止用）。初期値 `false` |

---

## コンストラクタ

```java
public SshExec(ConnectionInformation ci, String cmd, boolean checkExitCode);

public SshExec(ConnectionInformation ci, String cmd);
```

`SshExec(ConnectionInformation ci, String cmd, boolean checkExitCode)` は接続情報、コマンド、終了コード確認フラグを保持し、
`executed` をfalseとする。2引数版は `this(ci, cmd, false)` に委譲する。

---

## メソッド一覧

| メソッド名           | 戻り値型   | 修飾子    | 説明                                      |
|----------------------|------------|-----------|-------------------------------------------|
| `isAlive`            | `boolean`  | `public`  | 対象サーバへのSSH接続可否を確認する       |
| `execute`            | `String[]` | `public`  | コマンドを実行し、標準出力を行配列で返す  |
| `getSessionInstance` | `Session`  | `private` | JSch セッションインスタンスを生成して返す |

---

## メソッド詳細

### `isAlive()`

疎通確認の接続タイムアウトは `session.connect(60000)`（60000ミリ秒＝60秒）に固定する。
初期疎通確認と復帰待ちに共用し、通常のコマンド実行用 `execute()` の接続方式は変更しない。

```java
public boolean isAlive() throws JSchException;
```

#### 概要

接続情報に基づいてSSH接続を試み、成功すれば `true`、失敗すれば `false` を返す。  
`SshCommand.waitForBecomeActive()` から繰り返し呼ばれ、サーバが応答可能になるまでのポーリングに使用される。

#### 処理フロー

```
1. getSessionInstance() → session
2. session.connect(60000) を試みる
   成功 → session.disconnect()、true を返す
   JSchException 発生 → false を返す
```

#### 戻り値

| 型        | 説明                                                                                                                 |
|-----------|----------------------------------------------------------------------------------------------------------------------|
| `boolean` | `true`: SSH接続成功（サーバ生存）/ `false`: `session.connect(60000)` が投げるすべての `JSchException` を吸収した結果 |

#### 例外

| 例外クラス      | 発生条件                                                   |
|-----------------|------------------------------------------------------------|
| `JSchException` | セッションインスタンスの生成失敗（秘密鍵読み込みエラー等） |

> `session.connect(60000)` が投げるすべての `JSchException` は `false` で吸収する。`getSessionInstance()`
> が投げる `JSchException`（秘密鍵読込失敗等）は呼び出し元に伝播する。

---

### `execute()`

```java
public String[] execute() throws JSchException, IOException, InterruptedException;
```

#### 概要

SSHセッションを確立し、コンストラクタで指定されたコマンドを `ChannelExec` モードで実行する。  
標準出力をすべて読み取り、行の配列として返す。`executed` フラグにより2重実行を防止する。

#### 処理フロー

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

#### 戻り値

| 型         | 説明                                                                                       |
|------------|--------------------------------------------------------------------------------------------|
| `String[]` | コマンドの標準出力を行に分割した配列。出力がなければ空配列。`executed` 済みの場合は `null` |

#### 例外

| 例外クラス             | 発生条件                                                                    |
|------------------------|-----------------------------------------------------------------------------|
| `JSchException`        | SSH接続・チャンネル接続失敗                                                 |
| `IOException`          | 標準出力・標準エラーの読み取り、またはログ初期化失敗                        |
| `InterruptedException` | チャネル終了待ちまたはErrLog.join中の割り込み                               |
| `RuntimeException`     | 監視対象コマンドの終了コードが0以外（-1を含む）、またはErrLog内のその他例外 |

---

### `getSessionInstance()` ※private

```java
private Session getSessionInstance() throws JSchException;
```

#### 概要

JSch を使用してSSHセッションオブジェクトを生成する。この時点では接続（`connect()`）は行わない。

#### 処理フロー

```
1. new JSch() → jSch
2. jSch.addIdentity(ci.key())  ← 秘密鍵を登録
3. jSch.getSession(ci.user(), ci.host(), ci.port()) → session
4. session.setConfig("StrictHostKeyChecking", "no")  ← known_hostsチェック無効化
5. session を返却
```

#### 戻り値

| 型        | 説明                                  |
|-----------|---------------------------------------|
| `Session` | 未接続状態のSSHセッションインスタンス |

#### 例外

| 例外クラス      | 発生条件                                       |
|-----------------|------------------------------------------------|
| `JSchException` | 秘密鍵の読み込み失敗、またはセッション生成失敗 |

---

## 設計上の注意点

- `executed` フラグにより、同一インスタンスで `execute()` を2回呼ぶことは不可能。再実行が必要な場合は新しいインスタンスを生成する必要がある。
- `StrictHostKeyChecking=no` を設定しているため、既知ホストの検証を行わない。セキュリティ上のトレードオフとして、新しいサーバや再起動後のサーバへの接続が失敗しない。
- `readLine()` は行またはEOFを待つ。OUTを登録した後でコマンドが異常終了しても、登録済みの行を取り消さない。
- `isAlive()` は新しい `Session` インスタンスを毎回生成するが、`getSessionInstance()` を使い回しているため JSch
  インスタンスも毎回生成される。
