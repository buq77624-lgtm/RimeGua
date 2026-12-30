package com.local.waylith.port;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public final class ModListPaneTest {
    private static void check(boolean ok, String description) {
        if (!ok) throw new AssertionError(description);
    }

    public static void main(String[] args) {
        check(ModListPane.activeMessage(false, true, "issues", "") == null, "hide when not empty");
        check(ModListPane.activeMessage(true, false, "issues", "").contains("索引"), "index pending");
        check(ModListPane.activeMessage(true, true, "issues", "x").contains("没有匹配"), "filtered issues");
        check(ModListPane.activeMessage(true, true, "issues", "").contains("未检测"), "no issues");
        check(ModListPane.inactiveMessage(true, true, "X").contains("清空"), "filtered inactive");
        check(ModListPane.inactiveMessage(true, false, "").contains("索引"), "indexing");
        check(ModPaneHeader.titleText(false, -1).equals("未启用模组"), "unknown count");
        check(ModPaneHeader.titleText(false, 0).equals("未启用模组（0）"), "empty count");
        check(ModPaneHeader.titleText(true, 526).equals("已启用排序（#526）"), "active count");
        ModLists lists = new ModLists();
        List<String> draft = Arrays.asList("one", "two", "three", "four");
        LauncherBackend.ModInspectItem two = new LauncherBackend.ModInspectItem();
        two.packageId = "two";
        two.name = "12345678901234🌐abc";
        lists.rebuild(Collections.singletonList(two), draft, null, "", "", "all");
        check(ModListPane.dragLabel(lists, draft, 0, 4).equals("#1 → #4 · 放到列表末尾"), "end");
        check(ModListPane.dragLabel(lists, draft, 0, 3).equals("#1 → #3 · 放到「four」上方"), "down");
        check(ModListPane.dragLabel(lists, draft, 2, 1).endsWith("「12345678901234🌐…」上方"), "supplementary");
        check(ModListPane.dragLabel(lists, draft, 3, 0).equals("#4 → #1 · 放到「one」上方"), "up");
        check(ModListPane.dragLabel(lists, draft, 1, 2).equals("#2 · 保持当前位置"), "stay");
        check(ModListPane.dragLabel(lists, draft, -1, 0).isEmpty(), "outside");
        check(ModListPane.dragLabel(lists, Collections.singletonList("one"), 0, 3).isEmpty(), "stale slot");
        check(draft.equals(Arrays.asList("one", "two", "three", "four")), "read only");
        System.out.println("PASS mod pane messages, position feedback and unicode");
    }
}
