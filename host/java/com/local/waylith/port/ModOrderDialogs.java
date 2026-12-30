package com.local.waylith.port;

import android.content.Context;
import android.widget.EditText;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import com.local.waylith.port.LauncherBackend.LoadOrderDiag;
import com.local.waylith.port.LauncherBackend.OrderSnapshotInfo;

/** Presents choices only. The activity retains the draft, persistence and Android result handling. */
final class ModOrderDialogs {
    private ModOrderDialogs() {}

    static void issues(Context c, int count, LoadOrderDiag diag, List<String> notes, Runnable sort) {
        String title = "RimArcho 依赖与排序诊断";
        if ((diag == null || diag.allIssues.isEmpty()) && (notes == null || notes.isEmpty())) {
            LauncherUi.showAppleDialog(c, title, "当前已启用的 " + count + " 个模组已满足所有前置、冲突与社区排序约束。",
                    null, "好", false, null, null, null);
            return;
        }
        LauncherUi.showAppleScrollDialog(c, title, ModDiagnostics.details(diag, notes),
                "RimArcho 智能排序", sort, "关闭");
    }

    static List<String> snapshotLabels(List<OrderSnapshotInfo> snapshots) {
        List<String> labels = new ArrayList<>(snapshots.size());
        for (OrderSnapshotInfo s : snapshots) labels.add(s.title + "（" + s.modCount + " 模组）");
        return labels;
    }

    static void snapshots(Context c, List<OrderSnapshotInfo> snapshots, Runnable backup,
                          Consumer<OrderSnapshotInfo> restore) {
        if (snapshots.isEmpty()) {
            LauncherUi.showAppleDialog(c, "排序快照回滚",
                    "暂无自动快照记录。\n每次「保存应用」或启用方案前都会自动留存一份可恢复快照。",
                    null, "立即备份当前", false, backup, "关闭", null);
            return;
        }
        LauncherUi.showAppleChoiceListDialog(c, "选择要恢复的排序快照",
                "回滚前会自动保存一份当前排序作为兜底（共 " + snapshots.size() + " 份）",
                snapshotLabels(snapshots), -1, index -> {
                    if (index < 0 || index >= snapshots.size()) return;
                    OrderSnapshotInfo picked = snapshots.get(index);
                    LauncherUi.showAppleDialog(c, "确认回滚排序",
                            "将恢复至：\n" + picked.title + "\n共 " + picked.modCount + " 个模组？",
                            null, "确认恢复", false, () -> restore.accept(picked), "取消", null);
                });
    }

    static void savePack(Context c, LauncherUi.Palette pal, int count, Consumer<String> xml, Consumer<String> rml) {
        EditText input = LauncherUi.input(c, pal, "例如：525多种族主力包", "", false);
        LauncherUi.showAppleDialog(c, "保存模组方案",
                "保存当前 " + count + " 个模组排序（支持启动器方案或通用 .rml）：",
                input, "保存为方案 (.xml)", false, () -> xml.accept(input.getText().toString().trim()),
                "保存为 .rml", () -> rml.accept(input.getText().toString().trim()));
    }

    enum Destination {
        GAME("保存到游戏 ModLists 目录（可在方案列表中直接启用）"),
        DOWNLOADS("导出到系统 下载/Port17/ 目录（方便分享或传回电脑）"),
        DOCUMENT("通过系统文件选择器另存为 .rml …");

        final String label;
        Destination(String label) { this.label = label; }
    }

    static String defaultName(String suggested, Date now) {
        if (suggested != null && !suggested.trim().isEmpty()) return suggested.trim();
        return "Port17_" + new SimpleDateFormat("MMdd_HHmm", Locale.US).format(now);
    }

    static String exportName(String text, String fallback) {
        String raw = text.trim();
        return LauncherBackend.sanitizeName(raw.isEmpty() ? fallback : raw);
    }

    static void export(Context c, LauncherUi.Palette pal, String suggested, int count,
                       BiConsumer<Destination, String> save) {
        String fallback = defaultName(suggested, new Date());
        EditText input = LauncherUi.input(c, pal, "输入文件名（不含扩展名）", fallback, false);
        LauncherUi.showAppleDialog(c, "导出 / 保存为 .rml 排序文件",
                "生成与游戏本体、RimSort 及 RimArcho 完全兼容的 .rml 清单（含 " + count + " 个模组、Steam ID 与名称）：",
                input, "下一步选择位置", false, () -> {
                    String name = exportName(input.getText().toString(), fallback);
                    Destination[] options = Destination.values();
                    List<String> labels = new ArrayList<>(options.length);
                    for (Destination option : options) labels.add(option.label);
                    LauncherUi.showAppleChoiceListDialog(c, "选择保存位置 · " + name + ".rml", "共 " + count + " 个模组",
                            labels, 0, index -> {
                                if (index >= 0 && index < options.length) save.accept(options[index], name);
                            });
                }, "取消", null);
    }
}
