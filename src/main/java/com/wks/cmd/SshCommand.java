package com.wks.cmd;

import com.jcraft.jsch.JSchException;
import com.wks.papermc.PaperUrlGen;
import com.wks.parts.WksConstants;
import com.wks.util.*;

import java.io.IOException;
import java.io.PrintStream;

/**
 * SSHコマンドの実行を行うラッパークラス
 */
public class SshCommand {
    /**
     * updateコマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void update(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // updateコマンドの実行
        runCommand(ci, WksConstants.CMD_UPDATE, true);
    }

    /**
     * upgradeコマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void upgrade(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // upgradeコマンドの実行
        runCommand(ci, WksConstants.CMD_UPGRADE, true);
    }

    /**
     * rebootコマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void reboot(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // rebootコマンドの実行
        runCommand(ci, WksConstants.CMD_REBOOT);
    }

    /**
     * シャットダウンコマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void shutdown(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // シャットダウンコマンドの実行
        runCommand(ci, WksConstants.CMD_SHUTDOWN);
    }

    /**
     * PaperMCクライアントのダウンロード実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void wgetPaperMc(ConnectionInformation ci) throws IOException, InterruptedException, JSchException {
        // ユーザエージェントの設定
        String userAgent = WksConstants.OTHER_USER_AGENT;

        // 最新バージョンのJsonの取得
        String versionJson = Curl.exec(userAgent, WksConstants.URL_PAPERMC_VERSION);
        // 最新バージョンの値取得
        String version = PaperUrlGen.getPaperMcVersion(versionJson);

        // 最新バージョンのサーバクライアントのダウンロードJson取得
        String urlJson = Curl.exec(userAgent, String.format(WksConstants.URL_PAPERMC_DL_URL, version));
        // 最新バージョンのサーバクライアントのダウンロードURL取得
        String url = PaperUrlGen.getPaperMcUrl(urlJson);

        // wgetコマンド構成
        String cmd = String.format(WksConstants.CMD_WGET_PAPERMC, userAgent, url);

        // コマンド実行
        runCommand(ci, cmd);

        // Pl3xMapのダウンロードJson取得
        String pl3xMapUrlJson = Curl.exec(userAgent, WksConstants.URL_PL3XMAP_DL_URL);
        // Pl3xMapのダウンロードURL取得
        String pl3xMapUrl = PaperUrlGen.getPl3xMapUrl(pl3xMapUrlJson, version);

        // Pl3xMapの最新バージョンがPaperMCの最新バージョンが一致している場合以下を実行
        if (pl3xMapUrl != null) {
            // wgetコマンド構成
            String pl3xCmd = String.format(WksConstants.CMD_WGET_PL3XMAP, userAgent, pl3xMapUrl);

            // コマンド実行
            runCommand(ci, pl3xCmd);
        }

        // PaperMCのバージョンファイル出力
        PrintStream ps = new PrintStream(WksConstants.PATH_PAPERMC_VERSION);
        // バージョン情報書き込み
        ps.print(version);
        // ファイルクローズ
        ps.close();
    }

    /**
     * PaperMCクライアントの検証と移動
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void movePaperMc(ConnectionInformation ci) throws IOException, InterruptedException, JSchException {
        // ユーザエージェントの設定
        String userAgent = WksConstants.OTHER_USER_AGENT;

        // 最新バージョンのJson取得
        String versionJson = Curl.exec(userAgent, WksConstants.URL_PAPERMC_VERSION);
        // 最新バージョンの値取得
        String version = PaperUrlGen.getPaperMcVersion(versionJson);

        // 最新バージョンのサーバクライアントのSHA256のJson取得
        String sha256Json = Curl.exec(userAgent, String.format(WksConstants.URL_PAPERMC_DL_URL, version));
        // 最新バージョンのサーバクライアントのSHA256の値取得
        String expectedSHA256 = PaperUrlGen.getPaperMcSha256(sha256Json);

        // 最新バージョンのPl3xMapのSHA512のJson取得
        String sha512Json = Curl.exec(userAgent, WksConstants.URL_PL3XMAP_DL_URL);
        // 最新バージョンのPl3xMapのSHA512の値取得
        String expectedSHA512 = PaperUrlGen.getPl3xMapSha512(sha512Json, version);

        // Active待機
        waitForBecomeActive(ci);

        // コマンド記述
        String cmd = WksConstants.CMD_PAPERMC_HASH;
        // SSH実行インスタンスにコマンド設定
        SshExec sshExec = new SshExec(ci, cmd);

        // 実行コマンドをlogに出力
        AplLog.getInstance().outCommandLog(ci.host(), cmd);

        // コマンド実行
        String[] ret = sshExec.execute();

        // SHA256検証(正常ファイルならファイル移動実行)
        if (ret[0].substring(0, 64).equals(expectedSHA256)) {
            // Active待機
            waitForBecomeActive(ci);

            // コマンド記述
            cmd = WksConstants.CMD_PAPERMC_RM;
            // SSH実行インスタンスにコマンド設定
            sshExec = new SshExec(ci, cmd);

            // 実行コマンドをlogに出力
            AplLog.getInstance().outCommandLog(ci.host(), cmd);

            // コマンド実行
            sshExec.execute();

            // Active待機
            waitForBecomeActive(ci);

            // コマンド記述
            cmd = WksConstants.CMD_PAPERMC_MV;
            // SSH実行インスタンスにコマンド設定
            sshExec = new SshExec(ci, cmd);

            // 実行コマンドをlogに出力
            AplLog.getInstance().outCommandLog(ci.host(), cmd);

            // コマンド実行
            sshExec.execute();
        }

        // Active待機
        waitForBecomeActive(ci);

        // コマンド記述
        cmd = WksConstants.CMD_PL3XMAP_RM;
        // SSH実行インスタンスにコマンド設定
        sshExec = new SshExec(ci, cmd);

        // 実行コマンドをlogに出力
        AplLog.getInstance().outCommandLog(ci.host(), cmd);

        // コマンド実行
        sshExec.execute();

        // Pl3xMapの最新バージョンが一致時実行
        if (expectedSHA512 != null) {
            // Active待機
            waitForBecomeActive(ci);

            // コマンド記述
            cmd = WksConstants.CMD_PL3XMAP_HASH;
            // SSH実行インスタンスにコマンド設定
            sshExec = new SshExec(ci, cmd);

            // 実行コマンドをlogに出力
            AplLog.getInstance().outCommandLog(ci.host(), cmd);

            // コマンド実行
            ret = sshExec.execute();

            // SHA512検証(正常ファイルならファイル移動実行)
            if (ret[0].substring(0, 128).equals(expectedSHA512)) {
                // Active待機
                waitForBecomeActive(ci);

                // コマンド記述
                cmd = WksConstants.CMD_PL3XMAP_MV;
                // SSH実行インスタンスにコマンド設定
                sshExec = new SshExec(ci, cmd);

                // 実行コマンドをlogに出力
                AplLog.getInstance().outCommandLog(ci.host(), cmd);

                // コマンド実行
                sshExec.execute();
            }
        }

    }

    /**
     * PaperMC起動コマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void startPaperMC(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // PaperMCを起動するコマンドを実行
        runCommand(ci, WksConstants.CMD_PAPERMC_START);
    }

    /**
     * PaperMC停止コマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void stopPaperMC(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // PaperMC停止コマンドの実行
        runCommand(ci, WksConstants.CMD_PAPERMC_END);
    }

    /**
     * Schubert起動コマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void startSchubert(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // Schubertを起動するコマンドを実行
        runCommand(ci, WksConstants.CMD_SCHUBERT_START);
    }

    /**
     * Schubert停止コマンドの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void stopSchubert(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // Schubert停止コマンドの実行
        runCommand(ci, WksConstants.CMD_SCHUBERT_END);
    }

    /**
     * PaperMCバックアップシェルの実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void backupPaperMC(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // PaperMCバックアップシェルの実行
        runCommand(ci, WksConstants.CMD_PAPERMC_BACKUP);
    }

    /**
     * 任意のコマンド実行
     *
     * @param ci            サーバ情報
     * @param cmd           実行コマンド
     * @param checkExitCode 返り値監視フラグ
     * @return 応答
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    private static String[] runCommand(ConnectionInformation ci, String cmd, boolean checkExitCode) throws JSchException, InterruptedException, IOException {
        // Active待機
        waitForBecomeActive(ci);

        // コマンド記述
        SshExec sshExec = new SshExec(ci, cmd, checkExitCode);

        // 実行コマンドをlogに出力
        AplLog.getInstance().outCommandLog(ci.host(), cmd);

        // コマンド実行し、返り値を返却
        return sshExec.execute();
    }

    /**
     * 任意のコマンド実行
     *
     * @param ci  サーバ情報
     * @param cmd 実行コマンド
     * @return 応答
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    private static String[] runCommand(ConnectionInformation ci, String cmd) throws JSchException, InterruptedException, IOException {
        return runCommand(ci, cmd, false);
    }

    /**
     * ci情報に接続可能になるまで待機
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          Bashコマンド実行に失敗
     */
    public static void waitForBecomeActive(ConnectionInformation ci, int limit) throws JSchException, InterruptedException, IOException {
        // 現在のUNIX時間を取得
        long startUnixTime = BashExec.getNowTime();

        // 何もしないコマンドを実行するsshExecを作成
        SshExec sshExec = new SshExec(ci, WksConstants.CMD_DO_NOTHING);

        // Activeになるまでループ
        while (!sshExec.isAlive()) {
            // 待機時間が設定上限をオーバした場合
            if (startUnixTime + limit < BashExec.getNowTime()) {
                throw new RuntimeException(String.format(WksConstants.OTHER_REBOOT_EXCEPTION, ci.toString()));
            }
            // Activeでなければ1秒待機
            Thread.sleep(1000);
        }
    }

    /**
     * ci情報に接続可能になるまで待機
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド実行に失敗
     */
    public static void waitForBecomeActive(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        waitForBecomeActive(ci, Integer.MAX_VALUE);
    }

    /**
     * ci情報に接続可能か判定
     *
     * @param ci サーバ情報
     * @throws JSchException SSHコマンド実行に失敗
     */
    public static boolean isAlive(ConnectionInformation ci) throws JSchException {
        // 何もしないコマンドを実行するsshExecを作成
        SshExec sshExec = new SshExec(ci, WksConstants.CMD_DO_NOTHING);

        return sshExec.isAlive();
    }

    /**
     * nasとshareマウント実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void mount(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // nasのマウントコマンドの実行
        runCommand(ci, WksConstants.CMD_MOUNT_NAS);
        // shareのマウントコマンドの実行
        runCommand(ci, WksConstants.CMD_MOUNT_SHARE);

        // nasのマウント状態確認
        if (runCommand(ci, WksConstants.CMD_MOUNT_STATUS_NAS).length == 0) {
            // マウント状態になっていなければ例外を出力
            throw new RuntimeException(WksConstants.OTHER_MOUNT_STATUS_EXCEPTION);
        }
        // shareのマウント状態確認
        if (runCommand(ci, WksConstants.CMD_MOUNT_STATUS_SHARE).length == 0) {
            // マウント状態になっていなければ例外を出力
            throw new RuntimeException(WksConstants.OTHER_MOUNT_STATUS_EXCEPTION);
        }
    }

    /**
     * nasとshareアンマウント実行
     *
     * @param ci サーバ情報
     * @throws JSchException        SSHコマンド実行に失敗
     * @throws InterruptedException SSHコマンド実行に失敗
     * @throws IOException          SSHコマンド標準出力取得に失敗
     */
    public static void umount(ConnectionInformation ci) throws JSchException, InterruptedException, IOException {
        // nasのアンマウントコマンドの実行
        runCommand(ci, WksConstants.CMD_UMOUNT_NAS);
        // shareのアンマウントコマンドの実行
        runCommand(ci, WksConstants.CMD_UMOUNT_SHARE);

        // nasのマウント状態確認
        if (runCommand(ci, WksConstants.CMD_MOUNT_STATUS_NAS).length != 0) {
            // マウント状態が解除されていなければ例外を出力
            throw new RuntimeException(WksConstants.OTHER_MOUNT_STATUS_EXCEPTION);
        }
        // shareのマウント状態確認
        if (runCommand(ci, WksConstants.CMD_MOUNT_STATUS_SHARE).length != 0) {
            // マウント状態が解除されていなければ例外を出力
            throw new RuntimeException(WksConstants.OTHER_MOUNT_STATUS_EXCEPTION);
        }
    }

}
