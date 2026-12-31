package com.local.waylith.port;

import android.content.Context;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.local.waylith.port.LauncherBackend.BackupOverview;
import com.local.waylith.port.LauncherBackend.ExportedZipInfo;
import com.local.waylith.port.LauncherBackend.ModpackInfo;
import com.local.waylith.port.LauncherBackend.OrderSnapshotInfo;
import com.local.waylith.port.LauncherBackend.SaveFileInfo;

import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static com.local.waylith.port.LauncherBackend.formatBytes;
import static com.local.waylith.port.LauncherUi.dp;

/** A single rendering of the backup center. The activity supplies the original action targets. */
final class BackupInspectorView {
    private static final int ZIP_LIMIT = 16;
    private static final int SAVE_LIMIT = 12;

    // Totals include rows outside the preview. Keep the original file/URI, never look up by name.
    static final class Archives {
        final boolean backup;
        final int count;
        final long bytes;
        final List<ExportedZipInfo> rows;

        private Archives(boolean backup, int count, long bytes, List<ExportedZipInfo> rows) {
            this.backup = backup;
            this.count = count;
            this.bytes = bytes;
            this.rows = rows;
        }

        static Archives backups(List<File> files) {
            List<ExportedZipInfo> rows = new ArrayList<>(Math.min(ZIP_LIMIT, files.size()));
            long bytes = 0;
            for (File file : files) {
                long length = file.length();
                bytes += Math.max(0L, length);
                if (rows.size() >= ZIP_LIMIT) continue;
                ExportedZipInfo row = new ExportedZipInfo();
                row.localFile = file;
                row.name = file.getName();
                row.sizeBytes = length;
                row.lastModified = file.lastModified();
                row.locationLabel = "应用目录/backups/files";
                rows.add(row);
            }
            return new Archives(true, files.size(), bytes, rows);
        }

        static Archives exports(List<ExportedZipInfo> items) {
            long bytes = 0;
            for (ExportedZipInfo item : items) bytes += Math.max(0L, item.sizeBytes);
            return new Archives(false, items.size(), bytes,
                    new ArrayList<>(items.subList(0, Math.min(ZIP_LIMIT, items.size()))));
        }

        String metadata(ExportedZipInfo item, DateFormat dates) {
            String text = formatBytes(item.sizeBytes);
            if (backup || item.lastModified > 0) text += " · " + dates.format(new Date(item.lastModified));
            return backup ? text : text + " · " + item.locationLabel;
        }
    }

    private final Context c;
    private final LauncherUi.Palette pal;
    private final LinearLayout parent;
    private LinearLayout group;
    private final boolean compact;
    private final DateFormat dates;

    BackupInspectorView(Context c, LauncherUi.Palette pal, LinearLayout parent, boolean compact, DateFormat dates) {
        this.c = c;
        this.pal = pal;
        this.parent = parent;
        this.compact = compact;
        this.dates = dates;
    }

    private void metric(LinearLayout row, String title, int count, String detail, boolean accent, Runnable open) {
        if (row.getChildCount() > 0) row.addView(LauncherUi.hGap(c, 8));
        row.addView(StorageViews.backupMetricCard(c, pal, title, String.valueOf(count), detail, accent, v -> open.run()),
                new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
    }

    void heading(BackupOverview data, Archives backups, Archives exports,
                 Runnable openBackups, Runnable openExports, Runnable openSaves, Runnable openPacks) {
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(c, 16), dp(c, 12), dp(c, 16), dp(c, 12));
        head.addView(LauncherUi.text(c, "备份总览", 16.5f, pal.label, true));
        TextView hint = LauncherUi.text(c, "点按卡片打开对应目录",
                12f, pal.secondary, false);
        hint.setPadding(0, dp(c, 4), 0, 0);
        head.addView(hint);
        head.addView(LauncherUi.vGap(c, 10));
        LinearLayout row = LauncherUi.row(c);
        metric(row, "备份模组", backups.count, formatBytes(backups.bytes), true, openBackups);
        metric(row, "导出 ZIP", exports.count, formatBytes(exports.bytes), true, openExports);
        if (LauncherUi.screenWidthDp(c) < 520f * Math.max(1f, c.getResources().getConfiguration().fontScale)) {
            head.addView(row);
            head.addView(LauncherUi.vGap(c, 8));
            row = LauncherUi.row(c);
        }
        metric(row, "存档", data.saveBackups.size() + data.activeSaves.size(), data.saveBackups.size() + " 份副本", false, openSaves);
        metric(row, "排序方案", data.modpacks.size(), "点按定位", false, openPacks);
        head.addView(row);
        startGroup();
        group.addView(head);
    }

    private void startGroup() {
        group = LauncherUi.groupCard(c, pal);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, WRAP_CONTENT);
        if (parent.getChildCount() > 0) lp.topMargin = dp(c, 12);
        parent.addView(group, lp);
    }

    private void section(String title, Runnable open) {
        startGroup();
        StorageViews.addBackupSectionHeader(c, pal, group, title,
                LauncherUi.primaryButton(c, pal, "打开", v -> open.run()));
    }

    private void row(String title, String detail, View actions) {
        group.addView(LauncherUi.settingRow(c, pal, title, detail, actions));
    }

    void archives(Archives list, Runnable open, Consumer<ExportedZipInfo> restore,
                  BiConsumer<ExportedZipInfo, Boolean> manage) {
        section((list.backup ? "备份模组" : "模组 ZIP 导出") + "（" + list.count + " 份 · " + formatBytes(list.bytes) + "）", open);
        if (list.rows.isEmpty()) {
            if (list.backup) row("暂无备份模组 ZIP", "在「文件」中多选模组，点「备份」", null);
            else row("暂无已导出的模组 ZIP", "在「文件」中多选模组，点「导出 ZIP」", null);
        }
        for (ExportedZipInfo item : list.rows) {
            group.addView(LauncherUi.vGap(c, 4));
            LinearLayout actions = LauncherUi.row(c);
            View.OnClickListener manager = v -> manage.accept(item, list.backup);
            if (compact) {
                actions.addView(LauncherUi.tintedButton(c, pal, "管理", manager));
            } else {
                actions.addView(LauncherUi.tintedButton(c, pal, list.backup ? "还原" : "导入Mods", v -> restore.accept(item)));
                actions.addView(LauncherUi.hGap(c, 6));
                actions.addView(LauncherUi.neutralButton(c, pal, "管理", manager));
            }
            row(item.name, list.metadata(item, dates), actions);
        }
    }

    void saves(BackupOverview data, Runnable open, Consumer<File> backup, Consumer<SaveFileInfo> confirmDelete) {
        int backups = data.saveBackups.size();
        int active = data.activeSaves.size();
        section("存档与副本（" + backups + " 份备份 · " + active + " 份存档）", open);
        if (backups + active == 0) row("暂无存档", "可在「版本与存档」导入 .rws 存档", null);
        for (int i = 0; i < Math.min(SAVE_LIMIT, backups + active); i++) {
            boolean isBackup = i < backups;
            SaveFileInfo save = isBackup ? data.saveBackups.get(i) : data.activeSaves.get(i - backups);
            group.addView(LauncherUi.vGap(c, 4));
            LinearLayout actions = LauncherUi.row(c);
            actions.addView(isBackup ? LauncherUi.goldTag(c, pal, "备份")
                    : LauncherUi.neutralButton(c, pal, "备份一份", v -> backup.accept(save.file)));
            actions.addView(LauncherUi.hGap(c, 6));
            actions.addView(LauncherUi.destructiveButton(c, pal, "删", v -> confirmDelete.accept(save)));
            row(save.name, formatBytes(save.sizeBytes) + " · " + dates.format(new Date(save.lastModified)), actions);
        }
    }

    void packs(List<ModpackInfo> packs, Runnable open, Consumer<ModpackInfo> preview) {
        section("模组包排序备份（" + packs.size() + " 套）", open);
        if (packs.isEmpty()) row("暂无已保存模组包", "可在「模组管理」中保存当前排序快照", null);
        for (ModpackInfo pack : packs) {
            group.addView(LauncherUi.vGap(c, 4));
            LinearLayout actions = LauncherUi.row(c);
            actions.addView(LauncherUi.neutralButton(c, pal, "预览清单", v -> preview.accept(pack)));
            row(pack.name, pack.modCount + " 个模组 · " + dates.format(new Date(pack.lastModified)), actions);
        }
    }

    void resources(BackupOverview data, Consumer<File> open, Runnable restore, Runnable versions, Runnable mods) {
        startGroup();
        LinearLayout actions = LauncherUi.row(c);
        actions.addView(LauncherUi.neutralButton(c, pal, "查看目录", v -> open.accept(data.texBackupDir)));
        if (data.texBackupCount > 0) {
            actions.addView(LauncherUi.hGap(c, 6));
            actions.addView(LauncherUi.tintedButton(c, pal, "还原原图", v -> restore.run()));
        }
        row("贴图瘦身原图备份", data.texBackupCount > 0
                ? "已备份 " + data.texBackupCount + " 张原图（" + formatBytes(data.texBackupBytes) + "）"
                : "暂无已备份原图（未执行过超大贴图压缩）", actions);
        group.addView(LauncherUi.vGap(c, 4));
        int count = data.archivedVersions.size();
        row("历史游戏版本归档（" + count + "）", count == 0 ? "当前仅保留一个活动版本"
                : "包含 " + data.archivedVersions.get(0).name + (count > 1 ? " 等" : ""),
                LauncherUi.neutralButton(c, pal, "查看目录", v -> versions.run()));
        group.addView(LauncherUi.vGap(c, 4));
        row("启动器 AI 补充汉化文件", data.aiXmlFileCount > 0
                ? "覆盖 " + data.aiTranslatedModCount + " 个模组 · 共 " + data.aiXmlFileCount + " 个 Port17_AI_*.xml 文件"
                : "暂未生成 AI 汉化文件（可在「AI 工具」一键生成）",
                LauncherUi.tintedButton(c, pal, "前往模组管理", v -> mods.run()));
    }

    void snapshots(List<OrderSnapshotInfo> snapshots, Runnable manage) {
        group.addView(LauncherUi.vGap(c, 4));
        row("模组排序自动快照（" + snapshots.size() + " 份）", snapshots.isEmpty()
                ? "每次在「模组管理」保存或智能排序前自动生成快照" : "最新：" + snapshots.get(0).title,
                LauncherUi.tintedButton(c, pal, "回滚管理", v -> manage.run()));
    }
}
