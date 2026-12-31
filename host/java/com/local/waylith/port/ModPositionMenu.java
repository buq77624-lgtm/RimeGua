package com.local.waylith.port;

import android.content.Context;
import android.widget.EditText;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import com.local.waylith.port.LauncherBackend.ModIssue;

/** Builds a slot menu without modifying the load order or dispatching a sort. */
final class ModPositionMenu {
    private final List<String> labels = new ArrayList<>();
    private final List<Runnable> actions = new ArrayList<>();

    ModPositionMenu(int slot, boolean core, List<ModIssue> issues, IntSupplier size,
            IntSupplier dlcGap, IntConsumer move, Runnable custom, Runnable disable) {
        int best = -1, pos = -1;
        if (issues != null) for (ModIssue issue : issues) {
            if (issue.suggestedPos > 0 && issue.suggestedPos != slot + 1 && issue.severity >= best) {
                best = issue.severity;
                pos = issue.suggestedPos;
            }
        }
        final int suggested = pos;
        if (suggested > 0) add("移到建议位置 (第 " + suggested + " 位)", () -> move.accept(suggested - 1));
        add("移到最顶部 (#1)", () -> move.accept(0));
        add("移到官方 DLC 之后", () -> {
            int gap = dlcGap.getAsInt();
            move.accept(gap > slot ? gap - 1 : gap);
        });
        add("移到最底部 (#" + size.getAsInt() + ")", () -> move.accept(size.getAsInt() - 1));
        add("向上移动 10 位", () -> move.accept(slot - 10));
        add("向下移动 10 位", () -> move.accept(slot + 10));
        add("跳至指定序号 #…", custom);
        if (!core) add("禁用此模组", disable);
    }

    private void add(String title, Runnable action) {
        labels.add(title);
        actions.add(action);
    }

    void pick(int i) {
        if (i >= 0 && i < actions.size()) actions.get(i).run();
    }

    void show(Context c, int slot, String displayName, String rawId) {
        LauncherUi.showAppleChoiceListDialog(c, "#" + (slot + 1) + " · " + displayName, rawId, labels, -1, this::pick);
    }

    static void prompt(Context c, LauncherUi.Palette pal, String title, int slot, int count,
                       IntConsumer move, Consumer<String> toast) {
        EditText entry = LauncherUi.input(c, pal, "输入 1 ~ " + count, String.valueOf(slot + 1), false);
        LauncherUi.showAppleDialog(c, title, "当前位于 #" + (slot + 1) + "，目标范围 1~" + count + "：",
                entry, "移动", false, () -> {
                    try { move.accept(Integer.parseInt(entry.getText().toString().trim()) - 1); }
                    catch (NumberFormatException ex) { toast.accept("请输入有效数字"); }
                }, "取消", null);
    }
}
