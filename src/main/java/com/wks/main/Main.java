package com.wks.main;

import com.wks.parts.WksConstants;
import com.wks.util.AplLog;
import com.wks.workflow.WksWorkFlow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.List;

/**
 * 実行クラス
 */
public class Main {
    /**
     * エントリポイント
     *
     * @param args 2つ要求(モード, 接続先ファイル)
     * @throws IOException          ログファイル書き込み失敗
     * @throws InterruptedException ログファイル書き込み失敗
     */
    public static void main(String[] args) throws IOException, InterruptedException {
        if (args.length == 2) {
            // 引数が2つあるとき正常実行開始
            // 開始ログ書き込み
            AplLog.getInstance().outSystemLog(WksConstants.OTHER_IP_LOCALHOST, WksConstants.LOG_START_MESSAGE);

            try {
                String[] servers = getServersData(args[1]);

                switch (args[0]) {
                    case WksConstants.MODE_DAILY ->
                        // ワークフローに従い各サーバにアクセス・処理実行
                            WksWorkFlow.execScheduledJob(servers);
                    case WksConstants.MODE_START ->
                        // システム起動
                            WksWorkFlow.execStart(servers);
                    case WksConstants.MODE_STOP ->
                        // システムシャットダウン
                            WksWorkFlow.execShutdown(servers);
                    case null, default ->
                        // モードが見つからなかった場合例外出力
                            AplLog.getInstance().outExceptionLog(WksConstants.OTHER_IP_LOCALHOST, new RuntimeException(String.format(WksConstants.OTHER_MODE_NOTFOUND, args[0])));
                }
            } catch (Exception e) {
                // 例外をログに書き込み
                AplLog.getInstance().outExceptionLog(WksConstants.OTHER_IP_LOCALHOST, e);
            }
            // 終了ログ書き込み
            AplLog.getInstance().outSystemLog(WksConstants.OTHER_IP_LOCALHOST, WksConstants.LOG_FINISH_MESSAGE);
            // ログファイルクロージング
            AplLog.getInstance().endOfLogOutput();
            // ログ書込完了待合
            AplLog.getInstance().join();
        } else {
            // 引数が2つないときは引数不足時のメッセージを出力し終了
            System.out.println(WksConstants.OTHER_ARGS_MSG);
        }

    }

    /**
     * サーバ情報の取得
     *
     * @param filePath サーバ情報ファイルから取得
     * @return サーバ情報
     * @throws IOException ファイル読み取り失敗
     */
    private static String[] getServersData(String filePath) throws IOException {
        // サーバ情報ファイルから取得
        List<String> lines = Files.readAllLines(Paths.get(filePath));

        // サーバ情報を返却
        return new String[]{
                lines.get(0),
                lines.get(1),
                lines.get(2),
                lines.get(3),
                lines.get(4),
                lines.get(5)
        };
    }
}
