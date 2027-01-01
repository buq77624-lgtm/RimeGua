package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;
import com.local.waylith.port.LauncherBackend.GameVersionInfo;
import com.local.waylith.port.LauncherBackend.SaveFileInfo;

/** Builds rows from the host's current snapshot. All changes and confirmations stay in the host. */
final class VersionLibraryView {
    private VersionLibraryView() {}

    // A hidden tab must not query version directories or inflate every save row.
    static <T> T compactPane(String pane, Supplier<T> versions, Supplier<T> saves, Supplier<T> launchers) {
        if ("versions".equals(pane)) return versions.get();
        if ("launchers".equals(pane)) return launchers.get();
        return saves.get();
    }

    private static int position(String pane) {
        return "launchers".equals(pane) ? 2 : "versions".equals(pane) ? 1 : 0;
    }

    static int direction(String from, String to) {
        return Integer.compare(position(to), position(from));
    }

    static void render(Context c, LauncherUi.Palette p, LinearLayout container, boolean compact,
                       String pane, int direction, Consumer<String> select, Supplier<View> versions,
                       Supplier<View> saves, Supplier<View> launchers) {
        if (compact) {
            container.addView(LauncherUi.segmentedControl(c, p,
                    new String[]{"游戏存档", "游戏版本", "启动器"},
                    new String[]{"saves", "versions", "launchers"}, pane, true, select::accept));
            container.addView(LauncherUi.vGap(c, 9));
            View visible = compactPane(pane, versions, saves, launchers);
            container.addView(visible);
            LauncherMotion.revealPane(visible, direction);
            return;
        }
        container.addView(LauncherLayout.columns(c, false, versions.get(), 0.96f,
                saves.get(), 1.04f, 14f, ViewGroup.LayoutParams.WRAP_CONTENT));
        container.addView(LauncherUi.vGap(c, 14));
        container.addView(launchers.get());
    }

    static String versionSummary(GameVersionInfo ver) {
        String pack = ver.boundModpack;
        return "方案：" + (pack == null || pack.isEmpty() ? "未绑定" : pack) + " · DLC：" + ver.dlcs;
    }

    static String versionDeleteMessage(GameVersionInfo ver) {
        return "确定删除「" + ver.name + "」？" + (ver.isolatedMods ? "该版本的独立模组也会移除。" : "") + "存档不受影响。";
    }

    static void addVersions(Context c, LauncherUi.Palette p, LinearLayout card, List<GameVersionInfo> versions,
                            Consumer<GameVersionInfo> bind, Consumer<GameVersionInfo> switchTo,
                            Consumer<GameVersionInfo> requestDelete) {
        card.addView(LauncherUi.fullDivider(c, p));
        if (versions.isEmpty()) {
            card.addView(LauncherUi.settingRow(c, p, "尚未导入本体", "选择 RimWorld 1.7 压缩包或文件夹", null));
            return;
        }
        for (int i = 0; i < versions.size(); i++) {
            GameVersionInfo ver = versions.get(i);
            if (i > 0) card.addView(LauncherUi.insetDivider(c, p));
            LinearLayout actions = LauncherUi.row(c);
            if (ver.active) {
                actions.addView(LauncherUi.goldTag(c, p, "当前"));
                actions.addView(LauncherUi.hGap(c, 6));
            }
            actions.addView(LauncherUi.tintedButton(c, p, "绑定模组", v -> bind.accept(ver)));
            if (!ver.active) {
                actions.addView(LauncherUi.hGap(c, 6));
                actions.addView(LauncherUi.primaryButton(c, p, "切换", v -> switchTo.accept(ver)));
                actions.addView(LauncherUi.hGap(c, 6));
                actions.addView(LauncherUi.destructiveButton(c, p, "删", v -> requestDelete.accept(ver)));
            }
            card.addView(LauncherUi.settingRow(c, p, ver.name, versionSummary(ver), actions));
        }
    }

    static String savesTitle(int count, long bytes) {
        return "游戏存档（" + count + " 份 · " + LauncherBackend.formatBytes(bytes) + "）";
    }

    static String saveSummary(SaveFileInfo save, SimpleDateFormat date) {
        return LauncherBackend.formatBytes(save.sizeBytes) + " · " + date.format(new Date(save.lastModified))
                + " · 核对并读档 ›";
    }

    static View importBar(Context c, LauncherUi.Palette p, Runnable cloud, Runnable local) {
        LinearLayout actions = LauncherUi.row(c);
        TextView web = LauncherUi.tintedButton(c, p, "Steam 云存档", v -> cloud.run());
        web.setCompoundDrawablesRelative(new PanelIcon(PanelIcon.CLOUD, p.accent,
                LauncherUi.dp(c, 18)), null, null, null);
        web.setCompoundDrawablePadding(LauncherUi.dp(c, 6));
        web.setContentDescription("Steam 云存档，对比存档、上传或下载");
        TextView pick = LauncherUi.primaryButton(c, p, "导入存档", v -> local.run());
        for (TextView button : new TextView[]{web, pick}) {
            button.setSingleLine(false);
            button.setGravity(android.view.Gravity.CENTER);
            button.setMinHeight(LauncherUi.dp(c, 48));
            button.setPaddingRelative(LauncherUi.dp(c, 8), LauncherUi.dp(c, 8),
                    LauncherUi.dp(c, 8), LauncherUi.dp(c, 8));
        }
        actions.addView(web, new LinearLayout.LayoutParams(0, -2, 1.25f));
        actions.addView(LauncherUi.hGap(c, 10));
        actions.addView(pick, new LinearLayout.LayoutParams(0, -2, 1f));
        return actions;
    }

    static void confirmCloudPage(Context c, LauncherUi.Palette p, Runnable open) {
        LinearLayout steps = new LinearLayout(c);
        steps.setOrientation(LinearLayout.VERTICAL);
        addStep(c, p, steps, "1", "从 Steam 下载", "在官方网页登录，选择要恢复的 .rws 存档。");
        steps.addView(LauncherUi.vGap(c, 16));
        addStep(c, p, steps, "2", "返回这里，点「导入存档」", "在下载目录选择文件。同名存档会另存为副本。");
        steps.addView(LauncherUi.vGap(c, 14));
        steps.addView(LauncherUi.text(c, "网页登录与工坊独立，不会自动上传或同步。", 12f, p.secondary, false));
        LauncherUi.showAppleDialog(c, "Steam 云存档", null, steps, "打开 Steam 网页", false,
                open, "取消", null);
    }

    private static void addStep(Context c, LauncherUi.Palette p, LinearLayout parent,
                                String number, String title, String detail) {
        LinearLayout row = LauncherUi.row(c);
        row.setGravity(android.view.Gravity.TOP);
        TextView index = LauncherUi.text(c, number, 14f, p.label, true);
        index.setGravity(android.view.Gravity.CENTER);
        index.setBackground(LauncherUi.roundRect(c, p.accentTint, 0, 18f));
        int size = LauncherUi.dp(c, 32);
        row.addView(index, new LinearLayout.LayoutParams(size, size));
        row.addView(LauncherUi.hGap(c, 12));
        LinearLayout text = new LinearLayout(c);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(LauncherUi.text(c, title, 15f, p.label, true));
        text.addView(LauncherUi.vGap(c, 4));
        text.addView(LauncherUi.text(c, detail, 13f, p.secondary, false));
        row.addView(text, new LinearLayout.LayoutParams(0, -2, 1f));
        parent.addView(row);
    }

    static void addSaves(Context c, LauncherUi.Palette p, LinearLayout card, List<SaveFileInfo> saves,
                         boolean loaded, SaveLibrary.Window window, Consumer<SaveFileInfo> backup, Consumer<SaveFileInfo> requestDelete,
                         Consumer<SaveFileInfo> compare) {
        card.addView(LauncherUi.fullDivider(c, p));
        if (!loaded) {
            card.addView(LauncherUi.settingRow(c, p, "正在读取存档…", null, null));
            return;
        }
        if (saves.isEmpty()) {
            card.addView(LauncherUi.settingRow(c, p, "暂无存档", "支持导入 .rws 文件或 .zip 存档包", null));
            return;
        }
        SimpleDateFormat date = new SimpleDateFormat("MM/dd HH:mm", Locale.US);
        int visible = window.visible(saves.size());
        appendRows(c, p, card, saves, date, 0, visible, backup, requestDelete, compare);
        if (visible == saves.size()) return;

        TextView more = LauncherUi.tintedButton(c, p, moreLabel(window, saves.size()), null);
        more.setMinHeight(LauncherUi.dp(c, 48));
        more.setOnClickListener(v -> {
            int start = window.visible(saves.size());
            int end = window.expand(saves.size());
            card.removeView(more);
            appendRows(c, p, card, saves, date, start, end, backup, requestDelete, compare);
            if (end < saves.size()) {
                more.setText(moreLabel(window, saves.size()));
                card.addView(more);
            }
        });
        card.addView(more, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static String moreLabel(SaveLibrary.Window window, int total) {
        return "再显示 " + window.next(total) + " 份  ·  还有 " + (total - window.visible(total)) + " 份";
    }

    private static void appendRows(Context c, LauncherUi.Palette p, LinearLayout card, List<SaveFileInfo> saves,
                                   SimpleDateFormat date, int start, int end, Consumer<SaveFileInfo> backup,
                                   Consumer<SaveFileInfo> requestDelete, Consumer<SaveFileInfo> compare) {
        for (int i = start; i < end; i++) {
            SaveFileInfo save = saves.get(i);
            if (i > 0) card.addView(LauncherUi.insetDivider(c, p));
            LinearLayout actions = LauncherUi.row(c);
            actions.addView(LauncherUi.neutralButton(c, p, "备份", v -> backup.accept(save)));
            actions.addView(LauncherUi.hGap(c, 6));
            actions.addView(LauncherUi.destructiveButton(c, p, "删除", v -> requestDelete.accept(save)));
            View row = LauncherUi.settingRow(c, p, save.name, saveSummary(save, date), actions);
            row.setOnClickListener(v -> compare.accept(save));
            row.setFocusable(true);
            LauncherUi.attachPressMotion(row);
            card.addView(row);
        }
    }
}
