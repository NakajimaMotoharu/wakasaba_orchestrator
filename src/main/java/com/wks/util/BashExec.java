package com.wks.util;

import com.wks.parts.WksConstants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class BashExec {
    /**
     * updateコマンドの実行
     *
     * @throws IOException          シェルコマンド実行失敗時
     * @throws InterruptedException シェルコマンド実行失敗時
     */
    public static void update() throws IOException, InterruptedException {
        // updateコマンドの実行
        runCommand(WksConstants.CMD_UPDATE, true, true);
    }

    /**
     * upgradeコマンドの実行
     *
     * @throws IOException          シェルコマンド実行失敗時
     * @throws InterruptedException シェルコマンド実行失敗時
     */
    public static void upgrade() throws IOException, InterruptedException {
        // upgradeコマンドの実行
        runCommand(WksConstants.CMD_UPGRADE, true, true);
    }

    /**
     * shutdownコマンドの実行
     *
     * @throws IOException シェルコマンド実行失敗時
     */
    public static void shutdown() throws IOException {
        // 60秒待機+シャットダウンのコマンドを作成
        String shutdownCmd = WksConstants.CMD_SLEEP_SHUTDOWN;

        // コマンドを実行
        String[] cmd = new String[]{WksConstants.CMD_SHELL_HEAD, WksConstants.CMD_SHELL_OPTION, shutdownCmd};

        // ProcessBuilderを指定のコマンドで作成
        ProcessBuilder processBuilder = new ProcessBuilder(cmd);

        // プロセス実行
        processBuilder.start();

        // logファイルにコマンド追記
        AplLog.getInstance().outCommandLog(WksConstants.OTHER_IP_LOCALHOST, shutdownCmd);

        //出力を無視して終了
    }

    /**
     * 1分間待機するコマンドの実行
     *
     * @throws IOException          シェルコマンド実行失敗時
     * @throws InterruptedException シェルコマンド実行失敗時
     */
    public static void waitOneMin() throws IOException, InterruptedException {
        runCommand(WksConstants.CMD_WAIT_ONE_MIN, false, false);
    }

    /**
     * 現在のUNIX時間を取得
     *
     * @return UNIX時間
     * @throws IOException          シェルコマンド実行失敗時
     * @throws InterruptedException シェルコマンド実行失敗時
     */
    public static long getNowTime() throws IOException, InterruptedException {
        return Long.parseLong(runCommand(WksConstants.CMD_GET_TIME, false, false)[0]);
    }

    /**
     * 任意のコマンド実行
     *
     * @param cmd           実行コマンド
     * @param outLogFlag    ログ出力フラグ
     * @param checkExitCode 返り値監視フラグ
     * @return 出力
     * @throws IOException          シェルコマンド実行失敗時
     * @throws InterruptedException シェルコマンド実行失敗時
     */
    private static String[] runCommand(String cmd, boolean outLogFlag, boolean checkExitCode) throws IOException, InterruptedException {
        // アプリログインスタンスの取得
        AplLog aplLog = AplLog.getInstance();

        // 実行コマンドをログに追加
        if (outLogFlag) aplLog.outCommandLog(WksConstants.OTHER_IP_LOCALHOST, cmd);

        // 出力格納用リスト作成
        ArrayList<String> retList = new ArrayList<>();

        // ProcessBuilderを指定のコマンドで作成
        ProcessBuilder processBuilder =
                new ProcessBuilder(WksConstants.CMD_SHELL_HEAD, WksConstants.CMD_SHELL_OPTION, cmd);
        // プロセス実行
        Process process = processBuilder.start();

        // プロセス出力を受け取るInputStreamReaderを作成
        InputStreamReader inputStreamReader = null;

        // プロセス出力を受け取るBufferedReaderを作成
        BufferedReader bufferedReader = null;

        // 標準エラー出力をログ書き出しするThreadを標準エラー出力のStreamで初期化代入
        ErrLog errLog = null;

        try {
            // プロセス出力を受け取るInputStreamReaderを取得
            inputStreamReader = new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8);
            // プロセス出力を受け取るBufferedReaderを取得
            bufferedReader = new BufferedReader(inputStreamReader);

            // 標準エラー出力をログ書き出しするThreadの作成
            errLog = new ErrLog(WksConstants.OTHER_IP_LOCALHOST, process.getErrorStream());
            // 標準エラー出力をログ書き出しするThreadの起動
            errLog.start();


            // 出力を1行ずつlogに追加
            while (true) {
                // 1行読み取り
                String line = bufferedReader.readLine();
                // これ以上読み取れなければ終了
                if (line == null) {
                    // ループ離脱
                    break;
                }
                // logに追加
                if (outLogFlag) aplLog.outOutputLog(WksConstants.OTHER_IP_LOCALHOST, line);
                // 出力リストに追加
                retList.add(line);
            }

            // プロセス終了まで待機
            int processRetCode = process.waitFor();

            // 標準エラー出力をログ書き出しするThreadの終了待機
            if (errLog.isAlive()) errLog.join();

            // 返り値監視フラグが有効かつ返り値が正常でない場合、例外出力
            if (checkExitCode && processRetCode != 0)
                throw new RuntimeException(String.format(WksConstants.OTHER_CMD_RET_ABNORMAL, WksConstants.OTHER_IP_LOCALHOST, processRetCode, cmd));
        } finally {

            // bufferedReaderをクローズ
            if (bufferedReader != null) bufferedReader.close();
            // inputStreamReaderをクローズ
            if (inputStreamReader != null) inputStreamReader.close();
        }

        // 標準エラー出力をログ書き出しするThreadの例外受け取り
        errLog.exceptionDetection();

        // 出力用配列を作成
        String[] ret = new String[retList.size()];
        // 全出力に対してループ
        for (int i = 0; i < ret.length; i++) {
            // 出力用配列にリストの各要素を格納
            ret[i] = retList.get(i);
        }

        return ret;
    }
}
