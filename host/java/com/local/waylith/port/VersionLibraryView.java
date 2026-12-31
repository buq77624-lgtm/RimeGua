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

    static void render(Context c, LauncherUi.Palette p, LinearLayout container, boolean compact,
                       String pane, Consumer<String> select, Supplier<View> versions,
                       Supplier<View> saves, Supplier<View> launchers) {
        if (compact) {
            container.addView(LauncherUi.segmentedControl(c, p,
                    new String[]{"游戏存档", "游戏版本", "启动器"},
                    new String[]{"saves", "versions", "launchers"}, pane, true, select::accept));
            container.addView(LauncherUi.vGap(c, 9));
            container.addView(compactPane(pane, versions, saves, launchers));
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

    static View cloudEntry(Context c, LauncherUi.Palette p, Runnable open) {
        LinearLayout row = LauncherUi.row(c);
        int h = LauncherUi.dp(c, 14), v = LauncherUi.dp(c, 12);
        row.setPadding(h, v, h, v);
        row.setBackground(LauncherUi.tapBg(c, p.accentTint, p.rowPressed, 0, p.ba ? 10 : 16));
        TextView label = LauncherUi.text(c, "Steam 云存档", 14.5f, p.label, true);
        label.setCompoundDrawables(new PanelIcon(PanelIcon.CLOUD, p.accent, LauncherUi.dp(c, 24)), null, null, null);
        label.setCompoundDrawablePadding(LauncherUi.dp(c, 10));
        row.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(LauncherUi.text(c, "官方网页  ›", 13, p.dark ? p.accent : p.label, true));
        row.setOnClickListener(view -> open.run());
        row.setFocusable(true);
        LauncherUi.attachPressMotion(row);
        return row;
    }

    static void addSaves(Context c, LauncherUi.Palette p, LinearLayout card, List<SaveFileInfo> saves,
                         boolean loaded, Consumer<SaveFileInfo> backup, Consumer<SaveFileInfo> requestDelete,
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
        for (int i = 0; i < saves.size(); i++) {
            SaveFileInfo save = saves.get(i);
            if (i > 0) card.addView(LauncherUi.insetDivider(c, p));
            LinearLayout actions = LauncherUi.row(c);
            actions.addView(LauncherUi.neutralButton(c, p, "备份", v -> backup.accept(save)));
            actions.addView(LauncherUi.hGap(c, 6));
            actions.addView(LauncherUi.destructiveButton(c, p, "删除", v -> requestDelete.accept(save)));
            View row = LauncherUi.settingRow(c, p, save.name, saveSummary(save, date), actions);
            row.setOnClickListener(v -> compare.accept(save));
            card.addView(row);
        }
    }
}
