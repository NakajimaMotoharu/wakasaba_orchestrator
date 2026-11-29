# 変更管理資料 No.312：コマンド出力の逐次ログ化と更新終了コードの確認

## 基本情報

| 項目             | 内容                                                                                                                           |
|------------------|--------------------------------------------------------------------------------------------------------------------------------|
| 変更管理No       | 312                                                                                                                            |
| 変更概要         | SSH・ローカルコマンドの標準出力／標準エラーを行単位で記録し、update・upgradeの終了コードを確認する                             |
| ステータス       | 適用済み（ソース確認・設計書反映済み。実機での更新検証は未実施）                                                               |
| 追加ファイル     | `ErrLog.java`                                                                                                                  |
| 変更対象ファイル | `SshCommand.java`、`SshExec.java`、`BashExec.java`、`WksConstants.java`                                                        |
| 完全修飾クラス名 | `com.wks.util.ErrLog`、`com.wks.cmd.SshCommand`、`com.wks.util.SshExec`、`com.wks.util.BashExec`、`com.wks.parts.WksConstants` |

---

## 変更背景・目的

### 変更前の課題

No.311でログファイルは実行中に参照できるようになったが、コマンドごとの標準出力は完了後にまとめて記録していた。ローカルではプロセス終了を待ってから標準出力を読むため、大量出力時は書き込みと終了待ちが互いに進まなくなるおそれがあった。また、標準エラーを記録せず、更新コマンドが非ゼロで終了しても後続工程に進み得た。

### 変更目的

- 更新中でも、どのホストで何を実行し、何が出力されたかを実行ログで追えるようにする。
- 標準出力と標準エラーを区別し、コマンド終了を待たずに読み取る。
- update・upgradeが正常終了したことを確認できない場合は、後続工程に進まず個別対応に引き継ぐ。

---

## 変更内容

ソース例は変更箇所の抜粋であり、関係しない処理は省略する。

### 追加ファイル：`ErrLog.java`

SSH・ローカル共通の標準エラー読取スレッドを追加。対象ホストと標準エラーのストリームを受け取り、UTF-8で1行読むごとに既存のAplLogへERRとして渡す。ファイルへの書き込みは従来どおりAplLogが行う。

```java
public class ErrLog extends Thread {
    @Override
    public void run() {
        // ... BufferedReaderの生成
        try {
            while (true) {
                String line = bufferedReader.readLine();
                if (line == null) {
                    break;
                }
                AplLog.getInstance().outExceptionLog(hostName, line);
            }
        } catch (FileNotFoundException e) {
            fileNotFoundException = e;
        } catch (IOException e) {
            ioException = e;
        } catch (Exception e) {
            exception = e;
        }
    }
}
```

### 変更ファイル：`SshCommand.java`、`SshExec.java`

SshCommandは実行前にCMDを1回登録する。SshExecは標準出力を読みながら対象ホストのOUTとして登録し、同時にErrLogが標準エラーを読む。戻り値は従来どおり標準出力のみ。呼び出し元での配列の再登録を廃止し、PaperMCの移動・ハッシュ確認でも二重出力しない。終了コード確認はupdate・upgradeのみ有効にし、他のコマンドは従来どおりとする。

```java
public class SshExec {
    public String[] execute() throws JSchException, IOException, InterruptedException {
        // ... 標準出力を読み、チャネルの終了を待つ
        if (checkExitCode && channelExec.getExitStatus() != 0)
            throw new RuntimeException(String.format(WksConstants.OTHER_CMD_RET_ABNORMAL, ci.host(), channelExec.getExitStatus(), cmd));
        // ... finallyでチャネル・セッションの切断とErrLogの終了待ち
    }
}
```

### 変更ファイル：`BashExec.java`

runCommandは標準出力を読んでからプロセス終了を待つ。update・upgradeでは起動前のCMDと読み取った各行のOUTをlocalhostで登録する。時刻取得・1分待機はCMD・OUTを抑止するが、標準エラーは同じErrLogで記録する。別経路の遅延再起動（shutdown）は変更しない。

```java
public class BashExec {
    private static String[] runCommand(String cmd, boolean outLogFlag, boolean checkExitCode)
            throws IOException, InterruptedException {
        // ... 標準エラーを並行して読み、標準出力をEOFまで読む
        int processRetCode = process.waitFor();
        if (errLog.isAlive()) errLog.join();
        if (checkExitCode && processRetCode != 0)
            throw new RuntimeException(String.format(WksConstants.OTHER_CMD_RET_ABNORMAL, WksConstants.OTHER_IP_LOCALHOST, processRetCode, cmd));
        // ... 読取部品の例外を確認し、標準出力を返す
    }
}
```

### 変更ファイル：`WksConstants.java`

更新異常時の例外書式 `OTHER_CMD_RET_ABNORMAL` を追加。対象ホスト、数値の終了コード、実行コマンドを記録する。

```text
The command terminated abnormally: host = %s: exit_code = %d: command = %s
```

---

## 変更による動作の差異

| 観点       | 変更前                   | 変更後                                                                        |
|------------|--------------------------|-------------------------------------------------------------------------------|
| 標準出力   | コマンド終了後に一括記録 | 行を読み取るたびにOUTを登録。標準出力の返却値は維持                           |
| 標準エラー | コマンドログの対象外     | 標準出力と並行して行単位でERRを登録。ERR行があるだけでは失敗にしない          |
| 更新の成否 | 終了コードを確認しない   | SSH・ローカルとも0のみ正常。非ゼロ（SSHの終了状態未取得を示す-1を含む）は例外 |
| 更新以外   | 終了コードを確認しない   | 変更なし。findmnt等は従来どおり呼び出し側の判定を使用                         |

## 変更後の処理フロー

1. 記録対象コマンドのCMDを登録し、コマンドを起動する。
2. 実行側で標準出力、ErrLogで標準エラーを並行して読み、行単位でAplLogへ渡す。改行またはEOFまで行が確定しない場合や、AplLogの書き出し待ちがあるため、即時のファイル反映やOUTとERRの厳密な前後関係は保証しない。
3. 更新ではコマンド終了を待って終了コードを確認する。読取スレッドが保持した例外は、正常に終了確認まで進んだ経路で親に伝える。
4. リモート並列更新は全更新スレッドの終了を待ち、例外があればリモート再起動工程に進まない。後段の管理端末更新で異常となった場合は管理端末の再起動を起動しない。

## 影響範囲

SSHコマンド、管理端末でのコマンド実行、更新ワークフローの異常判定、実行ログと例外調査。ログファイルの配置・形式、サーバ定義、PaperMC
APIおよびバージョンファイルの仕様は変更しない。

## ドキュメント更新結果

| 区分 | 反映先（資料番号）                                                                                                                                                                           | 反映内容                                               |
|------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------------------------------------------------------|
| RD   | [000](../0_rd/000_SYSTEM_OVERVIEW.md)・002・003・006・007・009・010・[011](../0_rd/011_ERR_LOG.md)・[092](../0_rd/092_ERROR_HANDLING.md)                                                     | 逐次記録要件、更新成否、異常時運用、ErrLogの追加       |
| UI   | [100](../1_ui/100_SYSTEM_OVERVIEW.md)・102・103・106・107・109・110・[111](../1_ui/111_ERR_LOG.md)・[192](../1_ui/192_ERROR_HANDLING.md)                                                     | 部品間の分担、コマンド別の判定、後続工程への影響       |
| SS   | [200](../2_ss/200_SYSTEM_OVERVIEW.md)・202・203・[206](../2_ss/206_SshExec.md)・[207](../2_ss/207_BashExec.md)・209・210・[211](../2_ss/211_ErrLog.md)・[292](../2_ss/292_ERROR_HANDLING.md) | 引数、ストリームの読取・終了待ち順序、例外の伝播と書式 |

## 備考

- 更新中の例外は低頻度とする運用上の前提であり、発生率の実測値ではない。異常終了はインシデントとして、ERRログのホスト・コマンド・終了コード（取得できた場合）を手掛かりに、対象ホストの更新状態を確認し、個別に復旧する。
- バッチは開始済みのaptを明示的に強制終了せず、他ホストの更新も取り消さない。一方、Javaの異常やSSH切断時のapt完走は保証しない。結果として更新が中断される可能性は運用上許容し、自動再試行・自動復旧は行わない。
