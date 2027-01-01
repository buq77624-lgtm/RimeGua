package com.local.waylith.port;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.Toast;
import java.io.File;
import java.util.UUID;
import org.json.JSONObject;

/** Only explicit UI actions send cloud commands. Game launch releases the idle service. */
final class CloudLifecycle {
    private static final java.util.concurrent.atomic.AtomicBoolean preparing = new java.util.concurrent.atomic.AtomicBoolean();
    static final String RETURN = "return_to_launcher";
    static final String AFTER = "after_game";
    static boolean returns(Context c) {
        return "1".equals(LauncherBackend.getKv(LauncherBackend.uiConfigFile(c),RETURN,"0"));
    }

    static void prepare(LauncherActivity a, Runnable ready) {
        if (CloudSavesDialog.busy(LauncherBackend.readWorkshopState(a))) {
            Toast.makeText(a,"请等待手动存档操作完成",Toast.LENGTH_LONG).show();
            return;
        }
        if (preparing.get()) {
            Toast.makeText(a,"上次启动检查尚未结束",Toast.LENGTH_SHORT).show();
            return;
        }
        if (!a.isProcessRunning(":workshop")) { ready.run(); return; }
        preparing.set(true);
        Dialog waiting = LauncherUi.showAppleDialog(a,"正在准备游戏","正在释放空闲的 Steam 服务…",
                null,"取消启动",false,null,null,null);
        waiting.setCancelable(false);
        Context c = a.getApplicationContext();
        new Thread(() -> {
            String warning = "";
            boolean blocked = false;
            try {
                LauncherBackend.WorkshopStateSnapshot state = LauncherBackend.readWorkshopState(c);
                if (LauncherBackend.isProcessRunningInApp(c,":workshop")) {
                    if (state.cloudBusy) {
                        // The reply can arrive one host tick before state.json is updated.
                        Thread.sleep(450);
                        state = LauncherBackend.readWorkshopState(c);
                    }
                    if (state.cloudBusy) {
                        blocked = true;
                        warning = "云存档任务仍在运行，请稍后再启动";
                    } else if (state.busy) {
                        // Never cancel a user's active mod download to free memory.
                        String id = UUID.randomUUID().toString().replace("-", "");
                        if (!LauncherBackend.sendWorkshopCommand(c, new JSONObject()
                                .put("cmd", "cloud_release").put("req", id)))
                            throw new java.io.IOException("release request");
                        long until = SystemClock.elapsedRealtime() + 4500;
                        do {
                            Thread.sleep(150);
                            state = LauncherBackend.readWorkshopState(c);
                            if (id.equals(state.releaseAck) && !state.personal && !state.cloudBusy) break;
                        } while (SystemClock.elapsedRealtime() < until);
                        blocked = !id.equals(state.releaseAck) || state.personal || state.cloudBusy;
                        warning = blocked ? "工坊尚未确认断开个人会话，请稍后重试。"
                                : "已断开 Steam 个人会话，模组下载将在后台继续。";
                    } else {
                        c.startService(new Intent(c,WorkshopService.class).setAction(WorkshopService.ACTION_STOP));
                        long until = SystemClock.elapsedRealtime()+4500;
                        while (LauncherBackend.isProcessRunningInApp(c,":workshop") && SystemClock.elapsedRealtime()<until)
                            Thread.sleep(100);
                        if (LauncherBackend.isProcessRunningInApp(c,":workshop")) {
                            blocked=true;
                            warning = "工坊仍在退出，请稍后再次启动。";
                        }
                    }
                }
            } catch (Exception e) { blocked = true; warning = "无法确认 Steam 服务状态，请稍后重试。"; }
            preparing.set(false);
            final String note = warning.trim();
            final boolean stop = blocked;
            a.runOnUiThread(() -> {
                if (a.isFinishing() || a.isDestroyed() || !waiting.isShowing()) return;
                waiting.dismiss();
                if (!a.cloudLaunchResumed()) return;
                if (stop) Toast.makeText(a,note,Toast.LENGTH_LONG).show();
                else if (!note.isEmpty()) LauncherUi.showAppleDialog(a,"启动前检查",note,
                    null,"继续游戏",false,ready,"暂不启动",null);
                else ready.run();
            });
        },"ReleaseWorkshop").start();
    }
    static JSONObject exchange(Context activity, String cmd, String ticket, int index) throws Exception {
        LauncherBackend.WorkshopStateSnapshot state = LauncherBackend.readWorkshopState(activity);
        long age = System.currentTimeMillis() - state.updatedAt;
        if (!state.valid || !state.personal || !"Online".equals(state.sessionState)
                || state.shuttingDown || age < 0 || age > 8000) {
            return new JSONObject().put("login", true).put("error",
                    "请在工坊账号页连接 Steam 个人账号，再返回这里。");
        }
        if (LauncherBackend.isGameProcessRunning(activity) || LauncherTaskManager.hasExclusiveGameCoreTask())
            return new JSONObject().put("error", "请先退出游戏，等待游戏文件任务结束。");
        String id = UUID.randomUUID().toString().replace("-", "");
        File file = new File(LauncherBackend.workshopPrivateDir(activity), "cloud_" + id + ".json");
        JSONObject request = new JSONObject().put("cmd", cmd).put("req", id)
                .put("expires", Long.toString(System.currentTimeMillis() + 12000))
                .put("ticket", ticket).put("index", index);
        if (!LauncherBackend.sendWorkshopCommand(activity, request))
            return new JSONObject().put("error", "无法提交请求，请检查存储空间");
        long until = SystemClock.elapsedRealtime() + ("cloud_list".equals(cmd) ? 180000L : 720000L);
        long check = SystemClock.elapsedRealtime() + 5000;
        while (SystemClock.elapsedRealtime() < until) {
            if (file.isFile()) {
                try { return new JSONObject(LauncherBackend.readUtf8(file)); }
                finally { file.delete(); }
            }
            if (SystemClock.elapsedRealtime() >= check) {
                state = LauncherBackend.readWorkshopState(activity);
                if (state.shuttingDown || System.currentTimeMillis() - state.updatedAt > 12000) break;
                check = SystemClock.elapsedRealtime() + 5000;
            }
            Thread.sleep(250);
        }
        return new JSONObject().put("error", "服务中断或超时，请刷新并核对存档后再操作");
    }

}
