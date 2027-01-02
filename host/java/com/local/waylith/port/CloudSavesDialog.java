package com.local.waylith.port;

import android.app.Dialog;
import android.widget.LinearLayout;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.DateFormat;
import java.util.Date;
import java.util.concurrent.atomic.AtomicInteger;

/** Explicit, single-save actions. Only short-lived row references cross the process boundary. */
final class CloudSavesDialog {
    private static final AtomicInteger transfers = new AtomicInteger();

    static boolean busy(LauncherBackend.WorkshopStateSnapshot state) {
        return transfers.get() != 0 || (state != null && state.cloudBusy && System.currentTimeMillis() - state.updatedAt < 8000L);
    }

    private final LauncherActivity activity;
    private final LauncherUi.Palette palette;
    private final LinearLayout body;
    private final Runnable web, refreshSaves;
    private final DateFormat date = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT);
    private Dialog dialog;

    CloudSavesDialog(LauncherActivity activity, LauncherUi.Palette palette, Runnable web, Runnable refreshSaves) {
        this.activity = activity;
        this.palette = palette;
        this.web = web;
        this.refreshSaves = refreshSaves;
        body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
    }

    private int direction;
    void show(int direction) {
        this.direction = direction;
        dialog = LauncherUi.showAppleDialog(activity, "Steam 云存档", null, body,
                null, false, null, "关闭", null);
        request("cloud_list", "", -1, "");
    }

    private void line(String text, int color, boolean bold) {
        body.addView(LauncherUi.text(activity, text, bold ? 14f : 12.5f, color, bold));
        body.addView(LauncherUi.vGap(activity, 6));
    }

    private void button(LinearLayout row, String text, Runnable action) {
        if (row.getChildCount() > 0) row.addView(LauncherUi.hGap(activity, 8));
        row.addView(LauncherUi.tintedButton(activity, palette, text, v -> action.run()),
                new LinearLayout.LayoutParams(0, -2, 1f));
    }

    private void controls(boolean login) {
        LinearLayout row = LauncherUi.row(activity);
        if (login) button(row, "前往工坊账号", () -> { dialog.dismiss(); activity.showWsPane("account"); });
        else button(row, "刷新清单", () -> request("cloud_list", "", -1, ""));
        body.addView(row);
        body.addView(LauncherUi.vGap(activity, 12));
    }

    private void request(String cmd, String ticket, int index, String notice) {
        if (!dialog.isShowing() || activity.isFinishing() || activity.isDestroyed()) return;
        boolean listing = "cloud_list".equals(cmd);
        body.removeAllViews();
        if (!notice.isEmpty()) line(notice, palette.green, true);
        line(listing ? "正在验证游戏所有权并核对存档…" : "正在传输并校验存档，请勿启动游戏或停止工坊服务。关闭窗口后任务仍会继续。",
                palette.secondary, false);
        transfers.incrementAndGet();
        new Thread(() -> {
            JSONObject result;
            try {
                result = CloudLifecycle.exchange(activity, cmd, ticket, index);
            } catch (Exception failure) {
                result = new JSONObject();
            } finally {
                transfers.decrementAndGet();
            }
            final JSONObject reply = result;
            activity.runOnUiThread(() -> {
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (!listing) refreshSaves.run();
                if (!dialog.isShowing()) return;
                if (!listing && reply.has("message")) {
                    request("cloud_list", "", -1, reply.optString("message"));
                    return;
                }
                body.removeAllViews();
                if (!notice.isEmpty()) line(notice, palette.green, true);
                if (reply.has("error") || reply.optJSONArray("rows") == null) {
                    line(reply.optString("error", "未收到有效结果，请刷新并核对存档"), palette.orange, false);
                    controls(reply.optBoolean("login") || reply.optBoolean("denied"));
                    return;
                }
                JSONArray rows = reply.optJSONArray("rows");
                line(reply.optString("account", "Steam") + " · " + rows.length() + " 个存档", palette.label, true);
                line("请先退出其他设备上的游戏，等待 Steam 完成同步。", palette.secondary, false);
                LinearLayout options = LauncherUi.row(activity);
                button(options, "刷新", () -> request("cloud_list", "", -1, ""));
                button(options, "历史", () -> {
                    JSONArray entries = reply.optJSONArray("history");
                    StringBuilder lines = new StringBuilder();
                    if (entries != null) for (int k = 0; k < entries.length(); k++)
                        lines.append(entries.optString(k)).append("\n\n");
                    LauncherUi.showAppleDialog(activity, "最近 30 条同步记录",
                        lines.length() == 0 ? "暂无记录" : lines.toString().trim(), null, "完成", false, null, null, null);
                });
                button(options, "网页版", () -> { dialog.dismiss(); web.run(); });
                body.addView(options);
                body.addView(LauncherUi.vGap(activity, 12));
                LinearLayout list = new LinearLayout(activity);
                list.setOrientation(LinearLayout.VERTICAL);
                body.addView(list);
                render(list, reply, rows);
            });
        }, "RimeGuaCloud").start();
    }

    private void render(LinearLayout list, JSONObject reply, JSONArray rows) {
        list.removeAllViews();
        list.addView(LauncherUi.segmentedControl(activity, palette,
            new String[]{"全部", "可下载", "可上传"}, new String[]{"0", "-1", "1"},
            String.valueOf(direction), true, value -> {
                int next = Integer.parseInt(value);
                if (direction == next) return;
                direction = next;
                render(list, reply, rows);
            }));
        list.addView(LauncherUi.vGap(activity, 12));
        JSONArray visible = new JSONArray();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row != null && (direction == 0 || (!row.optBoolean("same") &&
                    row.optString("restore").isEmpty() && row.optLong(direction > 0 ? "local" : "remote") > 0)))
                visible.put(row);
        }
        if (visible.length() == 0) {
            String empty = direction == 0 ? "本地和云端均未发现存档" :
                direction > 0 ? "没有待上传的存档" : "没有待下载的存档";
            list.addView(LauncherUi.text(activity, empty, 13f, palette.secondary, false));
        } else append(list, reply, visible, 0);
    }

    private String describe(JSONObject row, String side) {
        long bytes = row.optLong(side), time = row.optLong(side + "Time");
        return bytes == 0 ? "无" : LauncherBackend.formatBytes(bytes)
                + (time > 0 ? " · " + date.format(new Date(time * 1000L)) : "");
    }

    private void append(LinearLayout list, JSONObject manifest, JSONArray rows, int start) {
        int end = Math.min(start + 16, rows.length());
        for (int i = start; i < end; i++) {
            JSONObject row = rows.optJSONObject(i);
            if (row == null) continue;
            boolean local = row.optLong("local") > 0, remote = row.optLong("remote") > 0;
            boolean same = row.optBoolean("same");
            String status = same ? "内容一致" : local && remote ? "内容不同" : local ? "仅本地" : "仅云端";
            LinearLayout card = LauncherUi.glassCard(activity, palette, 12, 10);
            list.addView(card);
            card.addView(LauncherUi.text(activity, row.optString("name"), 14f, palette.label, true));
            card.addView(LauncherUi.vGap(activity, 6));
            int color = same ? palette.green : local && remote ? palette.orange : palette.accent;
            card.addView(LauncherUi.tag(activity, status, (color & 0xffffff) | 0x18000000, color),
                new LinearLayout.LayoutParams(-2, -2));
            card.addView(LauncherUi.vGap(activity, 6));
            String details = "本地  " + describe(row, "local") + "\n云端  " + describe(row, "remote");
            card.addView(LauncherUi.text(activity, details, 12.5f, palette.secondary, false));
            String restore = row.optString("restore");
            if (!restore.isEmpty()) {
                card.addView(LauncherUi.vGap(activity, 8));
                card.addView(LauncherUi.neutralButton(activity, palette, "恢复原存档", v ->
                    LauncherUi.showAppleDialog(activity, "恢复到手机", "将此备份恢复为「" + restore + "」。现有本地版本会先备份，云端不变。",
                        null, "恢复", false, () -> request("cloud_restore",manifest.optString("ticket"),row.optInt("index",-1),""), "取消", null)));
            } else if (!same) {
                LinearLayout actions = LauncherUi.row(activity);
                if (remote && direction <= 0) button(actions, "下载到本地", () -> confirm(manifest, row, details, false, local));
                if (local && direction >= 0) button(actions, "上传到云端", () -> confirm(manifest, row, details, true, remote));
                card.addView(LauncherUi.vGap(activity, 8));
                card.addView(actions);
            }
            list.addView(LauncherUi.vGap(activity, 16));
        }
        if (end < rows.length()) {
            list.addView(LauncherUi.neutralButton(activity, palette, "显示更多", v -> {
                list.removeView(v);
                append(list, manifest, rows, end);
            }));
        }
    }

    private void confirm(JSONObject manifest, JSONObject row, String details, boolean upload, boolean conflict) {
        String target = upload ? "云端" : "本地";
        String message = manifest.optString("account") + "\n" + row.optString("name") + "\n\n" + details + "\n\n"
                + (conflict ? "将替换" + target + "版本。旧版本会先备份到手机的存档列表，名称以 Backup- 开头。"
                : upload ? "将在此账号的 RimWorld 云空间创建存档。首次上传后请在电脑端核对。" : "将在手机上新建这个存档。");
        LauncherUi.showAppleDialog(activity, upload ? "上传到 Steam" : "下载到手机", message, null,
                conflict ? "替换" + target : upload ? "上传" : "下载", conflict,
                () -> request(upload ? "cloud_upload" : "cloud_download", manifest.optString("ticket"),
                        row.optInt("index", -1), ""), "取消", null);
    }
}
