package com.wks.util;

import java.io.*;
import java.nio.charset.StandardCharsets;

/**
 * エラーログ出力用Thread
 */
public class ErrLog extends Thread {
    /**
     * 接続先格納先
     */
    private final String hostName;
    /**
     * 標準エラー出力用Stream
     */
    private final InputStream inputStream;
    /**
     * IOExceptionが発生していた場合の一時格納先
     */
    private IOException ioException = null;
    /**
     * FileNotFoundExceptionが発生していた場合の一時格納先
     */
    private FileNotFoundException fileNotFoundException = null;
    /**
     * その他Exceptionが発生していた場合の一時格納先
     */
    private Exception exception = null;

    /**
     * コンストラクタ
     *
     * @param hostName    接続先
     * @param inputStream 標準エラー出力用Stream
     */
    public ErrLog(String hostName, InputStream inputStream) {
        // 接続先初期化
        this.hostName = hostName;
        // 標準エラー出力用Streamの初期化
        this.inputStream = inputStream;
    }

    /**
     * エラーログ出力用thread
     */
    @Override
    public void run() {
        // 出力読み取り用BufferedReaderを作成
        BufferedReader bufferedReader =
                new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));

        try {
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
                AplLog.getInstance().outExceptionLog(hostName, line);
            }
        } catch (FileNotFoundException e) {
            // FileNotFoundExceptionが発生した場合例外格納
            fileNotFoundException = e;
        } catch (IOException e) {
            // IOExceptionが発生した場合例外格納
            ioException = e;
        } catch (Exception e) {
            // その他エラーが発生した場合例外格納
            exception = e;
        }
    }

    /**
     * 例外が発生していた場合、throwsする
     *
     * @throws IOException ログ出力に失敗
     */
    public void exceptionDetection() throws IOException {
        // JSchExceptionが発生していた場合throws
        if (fileNotFoundException != null) throw fileNotFoundException;
        // IOExceptionが発生していた場合throws
        if (ioException != null) throw ioException;
        // その他Exceptionが発生していた場合throws
        if (exception != null) throw new RuntimeException(exception);
    }
}
