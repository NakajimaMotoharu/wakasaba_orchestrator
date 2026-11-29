# 変更管理資料 No.313：停止・起動モード追加と接続先一覧ファイルへの移行

## 基本情報

| 項目             | 内容                                                                                                        |
|------------------|-------------------------------------------------------------------------------------------------------------|
| 変更管理No       | 313                                                                                                         |
| 変更概要         | 朝バッチ・停止・起動をモードで選択し、各サーバの接続情報ファイルを共通の一覧から取得する                    |
| ステータス       | 適用済み（ソース確認・設計書反映済み。実機での停止・起動は未検証）                                          |
| 変更対象ファイル | `Main.java`、`WksWorkFlow.java`、`SshCommand.java`、`WksConstants.java`                                     |
| 完全修飾クラス名 | `com.wks.main.Main`、`com.wks.workflow.WksWorkFlow`、`com.wks.cmd.SshCommand`、`com.wks.parts.WksConstants` |

---

## 変更背景・目的

### 変更前の課題

起動時に6台分の接続情報ファイルを引数で指定し、常にOS更新・再起動を含む朝バッチを実行していた。臨時メンテナンス時に、更新せずに全機を停止する操作と、電源投入後に共有・サービスだけを復旧する操作を個別に選べなかった。

### 変更目的

朝バッチの処理順を維持しつつ、手動の停止・起動を独立した操作にする。3モードとも同じ接続先一覧を使い、起動のたびに6件を列挙する必要をなくす。

---

## 変更内容

ソース例は変更箇所の抜粋であり、関係しない処理は省略する。

### 変更ファイル：`Main.java`

起動形式を `java -jar <JAR> <mode> <接続先一覧ファイル>` に変更。引数が2個なら開始ログを登録し、一覧を読んでからモードを判定する。旧形式を含めて引数個数が異なる場合は標準出力に
`The length of the arguments must be 2.` を表示し、ログ初期化もサーバ操作も行わない。

```java
public class Main {
    private static String[] getServersData(String filePath) throws IOException {
        List<String> lines = Files.readAllLines(Paths.get(filePath));
        return new String[]{
                lines.get(0), lines.get(1), lines.get(2),
                lines.get(3), lines.get(4), lines.get(5)
        };
    }
}
```

一覧はUTF-8で、先頭6行が従来のサーバ0～5のパスに対応する。7行目以降は使用せず、6行未満・読込不可の場合はMainで例外をERRに記録する。モードが不明なら、一覧の読込成功後に
`OTHER_MODE_NOTFOUND` を用いてERRを登録する。いずれもワークフローは開始せず、共通の終了ログ・ログ出力終了待ちへ進む。

### 変更ファイル：`WksWorkFlow.java`

```java
public class WksWorkFlow {
    public static void execShutdown(String[] servers) throws IOException, InterruptedException, JSchException {
        ConnectionInformation[] cis = setConnectionInformation(servers);
        if (!isAllAlive(cis)) {
            AplLog.getInstance().outExceptionLog(WksConstants.OTHER_IP_LOCALHOST, WksConstants.OTHER_NOT_ALIVE_MSG);
            return;
        }
        systemStop(cis);
        allUMount(cis);
        allShutdown(cis);
    }

    public static void execStart(String[] servers) throws IOException, InterruptedException, JSchException {
        ConnectionInformation[] cis = setConnectionInformation(servers);
        allRebootComplete(cis);
        allMount(cis);
        systemStart(cis);
    }
}
```

### 変更ファイル：`SshCommand.java`、`WksConstants.java`

リモートの再起動と停止を別のメソッド・定数に分ける。朝バッチの `allReboot` は `reboot` を、停止モードの `allShutdown` は
`shutdown` を呼び出す。

```java
public class SshCommand {
    public static void reboot(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        runCommand(ci, WksConstants.CMD_REBOOT);
    }

    public static void shutdown(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        runCommand(ci, WksConstants.CMD_SHUTDOWN);
    }
}
```

| 定数                                      | 値                                              | 用途                         |
|-------------------------------------------|-------------------------------------------------|------------------------------|
| `MODE_DAILY` / `MODE_STOP` / `MODE_START` | `daily` / `stop` / `start`                      | Mainのモード分岐（小文字）   |
| `CMD_REBOOT`                              | `sudo shutdown -r now`                          | リモート再起動（従来の動作） |
| `CMD_SHUTDOWN`                            | `sudo shutdown -h now`                          | リモート停止                 |
| `OTHER_MODE_NOTFOUND`                     | `The mode you specified could not be found: %s` | 未知モードをERRに記録        |

管理端末の `BashExec.shutdown()` は従来どおり朝バッチ専用の60秒遅延再起動であり、停止モードでは呼び出さない。

## 変更による動作の差異

| 観点             | 変更前                                | 変更後                                                                                           |
|------------------|---------------------------------------|--------------------------------------------------------------------------------------------------|
| 入力             | 6個の接続情報ファイルのパスを直接指定 | モードと一覧ファイルの2引数。個別ファイルの4行形式は変更なし                                     |
| 定期実行         | 毎回、朝バッチを実行                  | `daily` を指定すれば従来の保守を実行                                                             |
| 臨時メンテナンス | 停止のみ・起動のみの選択不可          | `stop` と `start` を別々に手動実行。更新・バックアップ・ダウンロード・管理端末の再起動は行わない |

## 変更後の処理フロー

1. **daily（朝バッチ）**：全機疎通確認 → 両サービス停止・60秒待機 → 共有解除 → 6台並列更新 → 全機に再起動指示・60秒待機 →
   全機復帰待ち → 共有復旧 → PaperMCバックアップ・更新・配置 → 両サービス起動 → 管理端末更新・遅延再起動。
2. **stop（手動停止）**：全機疎通確認（1台でも不可なら停止操作前に中止）→ PaperMC・Schubert停止・60秒待機 → サーバ0～4の
   `/nas`・`/share` を解除・確認 → リモート0～5に順に停止指示。電源断の完了は確認せず、管理端末は稼働を継続する。
3. **start（手動起動）**：外部で電源投入・再起動したリモート0～5のSSH復帰を順に待つ（各台600秒目安）→
   全機の復帰後、サーバ0～4の共有をマウント・確認 → PaperMC、Schubertの順に起動する。電源投入・再起動指示や事前の固定60秒待機は行わない。

## 影響範囲

起動元（朝バッチのスケジューラ・手動手順）、Mainの入力仕様、リモートの保守工程、SSHコマンドと関連定数。各ホストの既存の接続情報ファイル、CR312のログ形式・更新終了コード判定に変更はない。

## ドキュメント更新結果

| 区分 | 反映資料番号                                                                                                                                                                                                                                                                                                                 | 反映内容                                         |
|------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------|
| RD   | [000](../0_rd/000_SYSTEM_OVERVIEW.md)・[001](../0_rd/001_MAIN.md)・[002](../0_rd/002_WKS_WORK_FLOW.md)・[003](../0_rd/003_SSH_COMMAND.md)・[007](../0_rd/007_BASH_EXEC.md)・[009](../0_rd/009_WKS_CONSTANTS.md)・[010](../0_rd/010_APL_LOG.md)・[090](../0_rd/090_SERVER_FILE_SPEC.md)・[092](../0_rd/092_ERROR_HANDLING.md) | モードごとの要求・対象範囲、入力、失敗時の扱い   |
| UI   | [100](../1_ui/100_SYSTEM_OVERVIEW.md)・[101](../1_ui/101_MAIN.md)・[102](../1_ui/102_WKS_WORK_FLOW.md)・[103](../1_ui/103_SSH_COMMAND.md)・[107](../1_ui/107_BASH_EXEC.md)・[109](../1_ui/109_WKS_CONSTANTS.md)・[110](../1_ui/110_APL_LOG.md)・[190](../1_ui/190_SERVER_FILE_SPEC.md)・[192](../1_ui/192_ERROR_HANDLING.md) | 起動時の分岐、操作別の工程、コマンド・設定の対応 |
| SS   | [200](../2_ss/200_SYSTEM_OVERVIEW.md)・[201](../2_ss/201_Main.md)・[202](../2_ss/202_WksWorkFlow.md)・[203](../2_ss/203_SshCommand.md)・[207](../2_ss/207_BashExec.md)・[209](../2_ss/209_WksConstants.md)・[210](../2_ss/210_AplLog.md)・[290](../2_ss/290_SERVER_FILE_SPEC.md)・[292](../2_ss/292_ERROR_HANDLING.md)       | 一覧読込・メソッド・定数・例外・処理順           |

## 備考

- 移行時は既存の6パスを順序を変えずに一覧ファイルへ移し、スケジューラの引数を `daily <一覧ファイル>`
  に切り替える。相対パスは一覧の配置先ではなく、Javaプロセスの作業ディレクトリを基準に解決される。
- 自動実行はdailyのみ。stop・startを手動実行する際は朝バッチや他の操作と重ねない。アプリケーション側に多重起動を排除する仕組みは追加していない。
-
SSHの再起動・停止指示は終了コードを成否判定に用いない。切断で終了コードが取得できなくても、それだけでは異常としない。接続・読取自体の例外は従来どおり伝播する。停止指示が受け付けられたことや、各機の電源断完了を保証するものではなく、必要な確認は運用側で行う。
