package com.local.waylith.port;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import com.local.waylith.port.LauncherBackend.ModInspectItem;

public final class ModSelectionTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final List<String> ORDER = Arrays.asList("a", "Ludeon.RimWorld", "B_steam", "c", "d");
    private static final List<ModInspectItem> INDEX = Arrays.asList(
        ModListsTest.item("X", "Delta", false), ModListsTest.item("Y", "Alpha", false),
        ModListsTest.item("", "Beta", false), ModListsTest.item("Z", "Gamma", false));

    public static void main(String[] args) {
        ModLists lists = new ModLists();
        lists.rebuild(INDEX, ORDER, null, "", "", "all");
        ModSelection a = lists.active, b = lists.inactive;
        a.enable();
        b.enable();
        check(!a.canSelect(1) && !b.canSelect(1), "core and unknown IDs");
        check(a.visibleCount() == 4 && b.visibleCount() == 3, "selectable counts");
        check(!a.canSelect(-1) && !b.canSelect(12), "out of bounds");
        a.selectAnchor("c");
        check(a.applyRange(0, "a") == 3 && a.count() == 3, "reverse range across core");
        check(!a.contains(ModLists.CORE) && a.contains("b"), "skip Core and normalize Steam IDs");
        a.toggle("b");
        check(a.applyRange(4, "d") == 3 && a.count() == 1 && a.contains("a"), "unchecked anchor clears");
        check(a.applyRange(1, ModLists.CORE) == 0, "cannot end at Core");
        b.selectAnchor("y");
        check(b.applyRange(2, "x") == 2 && b.count() == 2, "sorted positions, skip invalid ID");

        lists.rebuild(INDEX, ORDER, null, "gamma", "#4", "all");
        check(a.count() == 1 && b.count() == 2 && !a.anchorVisible(), "hidden selections retained");
        check(b.toggleAllVisible() && b.allVisibleSelected() && b.count() == 3, "select filtered side");
        check(b.toggleAllVisible() && b.count() == 2 && !b.contains("z"), "clear only results");
        check(a.toggleAllVisible() && a.count() == 2 && a.contains("c"), "slot to ID mapping");
        lists.rebuild(INDEX, ORDER, null, "none", "", "dll");
        check(!a.toggleAllVisible() && !b.toggleAllVisible() && b.enabled(), "empty filter");
        lists.rebuild(INDEX, ORDER, null, "", "", "all");
        a.beginSwipe();
        a.swipe(4, 0, true);
        check(a.count() == 4 && a.allVisibleSelected(), "drag across all");
        a.swipe(4, 3, true);
        check(a.count() == 3 && !a.contains("b") && a.contains("a"), "reverse drag restores snapshot");
        a.endSwipe();
        a.beginSwipe();
        a.swipe(0, 4, false);
        check(a.count() == 0, "swipe clear");
        a.swipe(0, 1, false);
        check(a.count() == 2 && a.contains("d"), "reverse clear over protected row");
        lists.rebuild(INDEX, ORDER, null, "", "#4", "all");
        check(!a.swipe(0, 0, false) && a.contains("c"), "ignore stale gesture after reindex");

        List<String> changed = new ArrayList<>(Arrays.asList("ludeon.rimworld", "X", "X_steam"));
        lists.rebuild(INDEX, changed, null, "", "", "all");
        check(a.count() == 0 && b.count() == 1 && !b.contains("x"), "prune changed membership");
        check(a.toggleAllVisible() && a.count() == 1 && a.allVisibleSelected(), "duplicate normalized ID");
        check(a.toggleAllVisible() && a.count() == 0, "clear duplicate once");
        lists.rebuild(INDEX, Arrays.asList("ludeon.rimworld"), null, "", "", "all");
        check(!a.enabled() && !a.toggleAllVisible(), "core only");
        b.toggleRange();
        b.clear();
        check(!b.enabled() && !b.rangeEnabled() && !b.hasAnchor() && b.count() == 0, "clear state");
        check(ModBatchBar.hintText(true, 2, true, true).contains("已选 2"), "range count");
        check(ModBatchBar.hintText(true, 0, true, false).contains("核心本体已锁定"), "protected hint");
        check(ModBatchBar.hintText(false, 0, true, false).contains("先点第 1 个起点"), "anchor hint");
        check(!ModBatchBar.hintText(false, 0, false, false).contains("核心"), "inactive hint");
        System.out.println("PASS mod selection, filtered toggles, drag reversal, reindex and banner text");
    }
}
