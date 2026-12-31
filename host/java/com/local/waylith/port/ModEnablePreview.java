package com.local.waylith.port;

import java.util.ArrayList;
import java.util.List;
import com.local.waylith.port.LauncherBackend.ModInspectItem;

/** A confirmation acts on the same rows that were counted when it was opened. */
final class ModEnablePreview {
    final List<ModInspectItem> targets = new ArrayList<>();
    private final boolean filtered;
    private int missing;

    ModEnablePreview(List<ModInspectItem> visible, boolean filtered) {
        this.filtered = filtered;
        for (ModInspectItem item : visible) {
            if (item == null || ModLists.isCore(item)) continue;
            if (item.packageId == null || item.packageId.trim().isEmpty()) missing++;
            else targets.add(item);
        }
    }

    // Manual selections survive a changed filter. Preserve index order, including duplicate copies.
    static List<ModInspectItem> selected(List<ModInspectItem> installed, ModSelection selection) {
        List<ModInspectItem> result = new ArrayList<>();
        if (installed != null) for (ModInspectItem item : installed) {
            if (item == null || ModLists.isCore(item)) continue;
            String id = LauncherBackend.normalizePkgId(item.packageId);
            if (!id.isEmpty() && selection.contains(id)) result.add(item);
        }
        return result;
    }

    String emptyMessage() {
        return missing > 0 ? "当前模组均缺少 packageId，无法加入排序" : "当前列表没有可启用的模组";
    }

    String title() {
        return (filtered ? "一键启用筛选结果" : "一键启用全部模组") + "（" + targets.size() + " 个）";
    }

    String message() {
        String count = "将把当前" + (filtered ? "筛选出的 " : "全部未启用的 ") + targets.size()
                + " 个模组追加到已启用列表末尾，并检查依赖。";
        String skip = missing == 0 ? "" : "\n跳过 " + missing + " 个缺少 packageId 的模组。";
        String hint = targets.size() >= 25 ? "建议先用「智能排序」检查顺序。" : "";
        return count + skip + "\n\n" + hint + "修改仅保存在草稿中，点击「保存应用」后生效。";
    }

    String completion() { return filtered ? "已启用筛选模组" : "已一键启用"; }
}
