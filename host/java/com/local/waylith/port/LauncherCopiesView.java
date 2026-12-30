package com.local.waylith.port;

import android.content.Context;
import android.widget.LinearLayout;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** Presentation for the local launcher, user-selected folders and scan results. */
final class LauncherCopiesView {
    private final Context context;
    private final LauncherUi.Palette pal;
    private final LinearLayout card;

    LauncherCopiesView(Context context, LauncherUi.Palette pal, LinearLayout card) {
        this.context = context;
        this.pal = pal;
        this.card = card;
    }

    static String title(String label, String version) {
        return label + (version == null || version.isEmpty() ? "" : "  v" + version);
    }

    static String description(LauncherScan.Copy copy) {
        StringBuilder text = new StringBuilder(copy.pkg);
        if (copy.isFile) text.append(" · ").append(LauncherBackend.formatBytes(copy.size));
        if (copy.where != null && !copy.where.isEmpty()) text.append(" · ").append(copy.where);
        return text.toString();
    }

    private LinearLayout paddedColumn(int top, int bottom) {
        LinearLayout col = new LinearLayout(context);
        col.setOrientation(LinearLayout.VERTICAL);
        int x = LauncherUi.dp(context, 16);
        col.setPadding(x, LauncherUi.dp(context, top), x, LauncherUi.dp(context, bottom));
        return col;
    }

    void addCurrent(String label, String version, String packageName) {
        LinearLayout tag = LauncherUi.row(context);
        tag.addView(LauncherUi.goldTag(context, pal, "本机"));
        card.addView(LauncherUi.settingRow(context, pal, title(label, version), packageName + " · 正在用的这个", tag));
        card.addView(LauncherUi.fullDivider(context, pal));
        LinearLayout pad = paddedColumn(10, 6);
        pad.addView(LauncherUi.text(context,
                "扫描手机上其它版本的启动器：已安装的直接启动，目录里的安装包可以安装后再启动。「添加目录」可以把任意文件夹加进来。",
                12.5f, pal.secondary, false));
        card.addView(pad);
    }

    void addFolders(List<String> folders, Consumer<String> remove) {
        if (folders.isEmpty()) return;
        LinearLayout col = paddedColumn(4, 6);
        col.addView(LauncherUi.groupLabel(context, pal, "扫描的文件夹"));
        for (int i = 0; i < folders.size(); i++) {
            String folder = folders.get(i);
            if (i > 0) col.addView(LauncherUi.insetDivider(context, pal));
            LinearLayout actions = LauncherUi.row(context);
            actions.addView(LauncherUi.destructiveButton(context, pal, "移除", v -> remove.accept(folder)));
            col.addView(LauncherUi.settingRow(context, pal, StorageViews.folderLabel(folder) + "  · 文件夹", folder, actions));
        }
        card.addView(col);
        card.addView(LauncherUi.fullDivider(context, pal));
    }

    void addCopies(List<LauncherScan.Copy> copies, boolean busy, boolean scanned, String note,
                   Predicate<LauncherScan.Copy> isCurrent, Consumer<LauncherScan.Copy> launch,
                   Consumer<LauncherScan.Copy> install) {
        boolean any = false;
        for (LauncherScan.Copy copy : copies) {
            // A same-package APK remains eligible for installation.
            if (copy == null || isCurrent.test(copy)) continue;
            if (any) card.addView(LauncherUi.insetDivider(context, pal));
            any = true;
            LinearLayout actions = LauncherUi.row(context);
            if (copy.installed && !copy.self) {
                actions.addView(LauncherUi.primaryButton(context, pal, "启动", v -> launch.accept(copy)));
            }
            if (copy.isFile) {
                if (actions.getChildCount() > 0) actions.addView(LauncherUi.hGap(context, 6));
                actions.addView(LauncherUi.tintedButton(context, pal, "安装", v -> install.accept(copy)));
            }
            String label = title(copy.label, copy.versionName) + "  · " + StorageViews.launcherSuffix(copy);
            card.addView(LauncherUi.settingRow(context, pal, label, description(copy), actions));
        }
        if (!any) {
            card.addView(LauncherUi.settingRow(context, pal,
                    busy ? "正在扫描…" : (!scanned ? "还没有扫描过" : "没有找到其它版本"),
                    busy || !scanned ? "点上面的「扫描」开始" : "可以「添加目录」把别的文件夹加进来", null));
        }
        if (note != null && !note.isEmpty()) {
            LinearLayout info = new LinearLayout(context);
            int x = LauncherUi.dp(context, 16);
            info.setPadding(x, LauncherUi.dp(context, 8), x, LauncherUi.dp(context, 12));
            info.addView(LauncherUi.text(context, note, 12f, pal.orange, false));
            card.addView(info);
        }
    }
}
