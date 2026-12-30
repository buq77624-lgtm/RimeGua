package com.local.waylith.port;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.CancellationException;

/** Application-scoped worker. No Activity, dialog or dashboard refresh in the file transaction. */
final class GameImport {
    private GameImport() {}

    private static final class SetupResult {
        final boolean success;
        final String detail;

        SetupResult(boolean success, String detail) {
            this.success = success;
            this.detail = detail;
        }
    }

    private static void checkCancelled(LauncherTaskManager.TaskItem item) {
        if (item.isCancelled()) throw new CancellationException("导入已取消");
    }

    private static void stopSetup(Context c) throws IOException {
        if (!LauncherBackend.stopIsolatedProcessAndWait(c, ":setup", SetupService.class, 6000L))
            throw new IOException("本体处理进程还在运行，请稍后重试");
    }

    static String run(Context c, Uri uri, boolean folder, boolean asNew, LauncherTaskManager.TaskItem item,
                      LauncherBackend.ProgressCallback progress) throws Exception {
        try (GameFiles lock = new GameFiles(c)) {
            if (LauncherBackend.isGameProcessRunning(c)) throw new IOException("请先保存并退出游戏");
            checkCancelled(item);
            progress.onProgress(2, "检查运行环境…");
            File ext = LauncherBackend.extDir(c);
            VersionMoves tx = new VersionMoves(ext, LauncherBackend.versionsDir(c));
            stopSetup(c);
            tx.recover();
            String error = Payload.ensure(c);
            if (error != null) throw new IOException(error);

            File source = new GameImportSource(c, item.cancelFlag, progress).unpack(uri, folder);
            checkCancelled(item);
            List<LauncherBackend.GameVersionInfo> list = LauncherBackend.readGameVersions(c);
            progress.onProgress(58, asNew ? "归档当前游戏版本…" : "保留当前本体以便恢复…");
            tx.begin();
            try {
                String archived = LauncherBackend.stageGameImport(c, list, asNew, tx, source);
                checkCancelled(item);
                SetupResult result = runSetup(c, ext, source.getPath(), item, progress);
                checkCancelled(item);
                if (!result.success) throw new IOException(result.detail.isEmpty() ? "本体处理失败" : result.detail);
                LauncherBackend.GameVersionInfo version = LauncherBackend.finalizeImportedVersion(c, list, archived);
                String message = version.name + " 已就绪。" + (result.detail.isEmpty() ? "" : "\n" + result.detail);
                checkCancelled(item);
                tx.finish();
                return message;
            } catch (Exception failure) {
                // Never release the file lock between failure and rollback, or restore under a live writer.
                try {
                    stopSetup(c);
                    tx.recover();
                } catch (Exception recovery) {
                    String msg = failure.getMessage() + "。自动恢复未完成，已保留恢复记录，请重开启动器。"
                            + recovery.getMessage();
                    Diagnostics.trail(c, "Game import: " + failure + ", recovery: " + recovery);
                    IOException combined = new IOException(msg, failure);
                    combined.addSuppressed(recovery);
                    throw combined;
                }
                if (failure instanceof CancellationException) throw failure;
                throw new IOException("导入已撤销 · " + failure.getMessage(), failure);
            }
        }
    }

    private static SetupResult runSetup(
        final Context appCtx,
        final File ext,
        final String root,
        final LauncherTaskManager.TaskItem item,
        final LauncherBackend.ProgressCallback progress) throws Exception
    {
        SetupResult first = runSetupOnce(appCtx, ext, root, false, item, progress);
        if (!first.success && first.detail.startsWith("处理程序没能启动（-2") && !item.isCancelled())
        {
            Diagnostics.trail(appCtx, "launcher setup runtime did not start (" + first.detail + "): retrying with safer settings");
            final String retryMsg = "运行时启动受限，正在清理残留进程并以安全模式重试…";
            progress.onProgress(60, retryMsg);
            stopSetup(appCtx);
            SetupResult second = runSetupOnce(appCtx, ext, root, true, item, progress);
            return second.success ? second : new SetupResult(false, second.detail + "（第一次：" + first.detail + "）");
        }
        return first;
    }

    private static SetupResult runSetupOnce(
        final Context appCtx,
        final File ext,
        final String root,
        final boolean safe,
        final LauncherTaskManager.TaskItem item,
        final LauncherBackend.ProgressCallback progress) throws Exception
    {
        checkCancelled(item);
        File setupDir = new File(ext, "setup");
        Files.createDirectories(setupDir.toPath());
        File resultFile = new File(setupDir, "result.txt");
        File progressFile = new File(setupDir, "progress.txt");
        File initErrorFile = new File(setupDir, "init-error.txt");
        Files.deleteIfExists(resultFile.toPath());
        Files.deleteIfExists(progressFile.toPath());
        Files.deleteIfExists(initErrorFile.toPath());

        final String startMsg = safe ? "正在以安全模式重启独立引擎改写程序集…" : "启动独立引擎改写游戏程序集…";
        progress.onProgress(60, startMsg);
        Diagnostics.trail(appCtx, "launcher setup starts on " + root + (safe ? ", safer runtime settings" : ""));

        // Bind with BIND_IMPORTANT (without BIND_AUTO_CREATE) so vivo/OEM schedulers run :setup on fast cores, matching MainActivity.
        android.content.ServiceConnection important = new android.content.ServiceConnection()
        {
            @Override public void onServiceConnected(android.content.ComponentName name, android.os.IBinder service) {}
            @Override public void onServiceDisconnected(android.content.ComponentName name) {}
        };
        boolean bound = false;
        try
        {
            bound = appCtx.bindService(new Intent(appCtx, SetupService.class), important, Context.BIND_IMPORTANT);
        }
        catch (RuntimeException problem)
        {
            Diagnostics.trail(appCtx, "launcher setup not bound: " + problem);
        }
        try
        {
            Intent svc = new Intent(appCtx, SetupService.class);
            svc.putExtra("root", root);
            svc.putExtra("safe", safe);
            if (Build.VERSION.SDK_INT >= 26) appCtx.startForegroundService(svc);
            else appCtx.startService(svc);

            long started = SystemClock.elapsedRealtime();
            int goneChecks = 0;
            int emptyResultChecks = 0;
            String lastStep = "";
            while (true)
            {
                if (resultFile.isFile())
                {
                    if (resultFile.length() > 0 || emptyResultChecks >= 5) break;
                    emptyResultChecks++;
                }
                Thread.sleep(400);
                checkCancelled(item);
                String step = LauncherBackend.readUtf8(progressFile).trim();
                if (!step.isEmpty() && !step.equals(lastStep))
                {
                    lastStep = step;
                    progress.onProgress(parseSetupProgressPercent(step), step);
                }
                if (SystemClock.elapsedRealtime() - started > 6000L)
                {
                    if (!LauncherBackend.isProcessRunningInApp(appCtx, ":setup"))
                    {
                        goneChecks++;
                        if (goneChecks >= 4 && !resultFile.exists()) throw new Exception("处理进程意外退出，请重试");
                    }
                    else goneChecks = 0;
                }
            }

            String resText = LauncherBackend.readUtf8(resultFile).trim();
            int nl = resText.indexOf('\n');
            String status = nl < 0 ? resText : resText.substring(0, nl).trim();
            String detail = nl < 0 ? "" : resText.substring(nl + 1).trim();
            Diagnostics.trail(appCtx, "launcher setup: " + status + (detail.isEmpty() ? "" : " - " + detail.replace('\n', ' ')));

            // Give :setup a moment to finish exiting cleanly so a follow-up import/retry never collides with a dying process.
            long exitDeadline = SystemClock.elapsedRealtime() + 3000L;
            while (LauncherBackend.isProcessRunningInApp(appCtx, ":setup") && SystemClock.elapsedRealtime() < exitDeadline)
            {
                try { Thread.sleep(150L); } catch (InterruptedException ignored) { break; }
            }
            if (LauncherBackend.isProcessRunningInApp(appCtx, ":setup")) stopSetup(appCtx);
            return new SetupResult("ok".equals(status), detail);
        }
        finally
        {
            if (bound)
            {
                try { appCtx.unbindService(important); } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    private static int parseSetupProgressPercent(String step)
    {
        if (step.contains("检查")) return 62;
        if (step.contains("移动")) return 66;
        if (step.contains("挑出")) return 70;
        if (step.contains("转发")) return 95;
        if (step.contains("完成")) return 99;
        int l = step.indexOf('（'), s = step.indexOf('/', l + 1), r = step.indexOf('）', s + 1);
        if (l >= 0 && s > l && r > s)
        {
            try
            {
                int cur = Integer.parseInt(step.substring(l + 1, s).trim());
                int tot = Math.max(1, Integer.parseInt(step.substring(s + 1, r).trim()));
                return 72 + (int)(Math.max(0, Math.min(cur, tot)) * 22L / tot);
            }
            catch (NumberFormatException ignored) {}
        }
        return 75;
    }
}
