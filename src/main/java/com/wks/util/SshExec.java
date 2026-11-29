package com.wks.util;

import com.jcraft.jsch.ChannelExec;
import com.jcraft.jsch.JSch;
import com.jcraft.jsch.JSchException;
import com.jcraft.jsch.Session;
import com.wks.parts.WksConstants;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

/**
 * SSH実行クラス
 */
public class SshExec {

    /**
     * サーバ情報
     */
    private final ConnectionInformation ci;
    /**
     * 実行コマンド
     */
    private final String cmd;
    /**
     * 返り値監視フラグ
     */
    private final boolean checkExitCode;
    /**
     * 実行フラグ
     */
    private boolean executed;

    /**
     * コンストラクタ
     *
     * @param ci            サーバ情報
     * @param cmd           実行コマンド
     * @param checkExitCode 返り値監視フラグ
     */
    public SshExec(ConnectionInformation ci, String cmd, boolean checkExitCode) {
        // サーバ情報格納
        this.ci = ci;
        // 実行コマンド情報格納
        this.cmd = cmd;
        // 返り値監視フラグ格納
        this.checkExitCode = checkExitCode;
        // 実行フラグをリセット
        executed = false;
    }

    /**
     * コンストラクタ
     *
     * @param ci  サーバ情報
     * @param cmd 実行コマンド
     */
    public SshExec(ConnectionInformation ci, String cmd) {
        this(ci, cmd, false);
    }

    /**
     * 接続対象サーバと疎通可能か判定
     *
     * @return サーバ応答結果
     * @throws JSchException SSH接続失敗時
     */
    public boolean isAlive() throws JSchException {
        // セッションインスタンス取得
        Session session = getSessionInstance();

        try {
            // 接続テスト(60秒上限)
            session.connect(60000);
        } catch (JSchException e) {
            // 接続失敗した場合、疎通不可と判断
            return false;
        }

        // セッションを閉じる
        session.disconnect();

        // 接続成功なので、疎通可能と判断
        return true;
    }

    /**
     * コマンド実行
     *
     * @return 実行時標準出力返却
     * @throws JSchException        SSHコマンド実行失敗時
     * @throws IOException          SSHコマンド実行失敗時
     * @throws InterruptedException SSHコマンド実行失敗時
     */
    public String[] execute() throws JSchException, IOException, InterruptedException {
        // すでに実行されていたら何もせずに呼び出し元に復帰
        if (executed) {
            // nullを返却
            return null;
        }
        // 実行フラグを立てる
        executed = true;

        // 応答格納用文字列リストを作成
        ArrayList<String> retList = new ArrayList<>();

        // 標準エラー出力をログ書き出しするThreadの作成
        ErrLog errLog = null;

        // セッションインスタンスを作成
        Session session = null;

        // チャンネル作成
        ChannelExec channelExec = null;

        try {
            // セッションインスタンスを取得
            session = getSessionInstance();

            // セッションに接続
            session.connect();

            // 1コマンド実行モードでチャンネル生成
            channelExec = (ChannelExec) session.openChannel(WksConstants.OTHER_CHANNEL_EXEC_OPTION);

            // 実行コマンドを設定
            channelExec.setCommand(cmd);

            // 出力待ち受け用streamを作成
            InputStream inputStream = channelExec.getInputStream();

            // 標準エラー出力をログ書き出しするThreadを標準エラー出力のStreamで初期化代入
            errLog = new ErrLog(ci.host(), channelExec.getErrStream());

            // チャンネル接続
            channelExec.connect();

            // 出力読み取り用BufferedReaderを作成
            BufferedReader bufferedReader =
                    new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));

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
                AplLog.getInstance().outOutputLog(ci.host(), line);
                // 出力リストに追加
                retList.add(line);
            }

            // チャンネルが閉じていない場合閉じるまで待機
            while (!channelExec.isClosed()) {
                // 1秒待機
                Thread.sleep(1000);
            }

            // 返り値監視フラグが有効かつ返り値が正常でない場合、例外出力
            if (checkExitCode && channelExec.getExitStatus() != 0)
                throw new RuntimeException(String.format(WksConstants.OTHER_CMD_RET_ABNORMAL, ci.host(), channelExec.getExitStatus(), cmd));
        } finally {
            // チャンネルを切断
            if (channelExec != null && channelExec.isConnected()) channelExec.disconnect();
            // セッションを切断
            if (session != null && session.isConnected()) session.disconnect();
            // 標準エラー出力用Threadの終了待機
            if (errLog != null && errLog.isAlive()) errLog.join();
        }
        // 標準エラー出力をログ書き出しするThreadの例外受け取り
        errLog.exceptionDetection();

        // 応答格納用文字列リストを配列に変換
        String[] response = new String[retList.size()];
        // 各応答文字列に対してループ
        for (int i = 0; i < retList.size(); i++) {
            // 返却用配列に格納
            response[i] = retList.get(i);
        }

        // 呼び出し元に復帰する
        return response;
    }

    /**
     * セッションインスタンス作成
     *
     * @return セッションインスタンスを返却
     * @throws JSchException セッションインスタンス生成失敗時
     */
    private Session getSessionInstance() throws JSchException {
        // JSchインスタンスを作成
        JSch jSch = new JSch();

        // 認証用の秘密鍵を設定
        jSch.addIdentity(ci.key());

        // SSHセッション作成
        Session session = jSch.getSession(
                // ユーザ名
                ci.user(),
                // ホスト名
                ci.host(),
                // ポート番号
                ci.port()
        );

        // known_hostsチェック無効化
        session.setConfig(WksConstants.OTHER_SSH_CONFIG, WksConstants.OTHER_SSH_CONFIG_VAL);

        // セッション返却
        return session;
    }
}
