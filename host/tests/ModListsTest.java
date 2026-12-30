package com.local.waylith.port;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.local.waylith.port.LauncherBackend.LoadOrderDiag;
import com.local.waylith.port.LauncherBackend.ModInspectItem;
import com.local.waylith.port.LauncherBackend.ModIssue;

public final class ModListsTest {
    static void check(boolean value, String why) {
        if (!value) throw new AssertionError(why);
    }

    static ModInspectItem item(String id, String title, boolean official) {
        ModInspectItem item = new ModInspectItem();
        item.packageId = id;
        item.name = title;
        item.isOfficial = official;
        return item;
    }

    public static void main(String[] args) {
        ModLists lists = new ModLists();
        ModInspectItem core = item("", "本体", true);
        core.folderName = "Core";
        ModInspectItem a = item("Demo.A", "Text", false);
        a.author = "Alice";
        ModInspectItem b = item("DEMO.B", "Alpha", false);
        b.dllCount = 1;
        ModInspectItem previous = item("demo.b_steam", "Old", false);
        previous.supportedVersions = "1.6";
        ModInspectItem orphan = item(null, "zzz", false);
        orphan.folderName = "ABCDEF";
        ModInspectItem royalty = item("Ludeon.RimWorld.Royalty", "Z", true);
        ModInspectItem bio = item("ludeon.rimworld.biotech", "A", true);
        List<ModInspectItem> installed = Collections.unmodifiableList(
                Arrays.asList(bio, core, a, previous, b, royalty, orphan));
        List<String> draft = Collections.unmodifiableList(
                Arrays.asList("ludeon.rimworld", "Missing", " Demo.B_steam "));
        LoadOrderDiag diag = new LoadOrderDiag();
        ModIssue warn = new ModIssue();
        warn.severity = 1;
        diag.byPkg.put("missing", Arrays.asList(new ModIssue(), warn));
        diag.byPkg.put("demo.b", Collections.singletonList(new ModIssue()));

        lists.rebuild(installed, draft, diag, "", "", "all");
        check(lists.activeSlots.equals(Arrays.asList(0, 1, 2)), "keep missing IDs");
        check(lists.byId.get("demo.b") == b, "prefer version 1.7");
        check(lists.inactiveRows.equals(Arrays.asList(royalty, bio, a, orphan)), "DLC first, hide core");
        check(lists.inactiveTotal == 4 && lists.inactiveIds.size() == 3, "unselectable still counted");
        check(lists.activeIds.size() == 2 && !lists.activeIds.contains(ModLists.CORE), "core protected");

        lists.rebuild(installed, draft, diag, "ALICE", "#3", "dll");
        check(lists.activeSlots.equals(Collections.singletonList(2)), "original slot, not filtered position");
        check(lists.inactiveRows.equals(Collections.singletonList(a)), "author match");
        check(lists.inactiveTotal == 4 && lists.inactiveIds.contains(royalty.packageId.toLowerCase(java.util.Locale.US)),
                "header and eligibility ignore search");
        lists.rebuild(installed, draft, diag, "BcD", "", "issues");
        check(lists.inactiveRows.equals(Collections.singletonList(orphan)), "folder search");
        check(lists.activeSlots.equals(Collections.singletonList(1)), "warning but no info");
        List<String> changed = new ArrayList<>(draft);
        List<ModInspectItem> pool = new ArrayList<>(installed);
        lists.rebuild(pool, changed, diag, "", "", "all");
        check(lists.canRefilter(pool, changed, diag), "unchanged model");
        Object lookup = lists.byId;
        lists.inactive.enable();
        lists.inactive.toggle("demo.a");
        lists.filterActive("#3", "dll");
        check(lists.activeSlots.equals(Collections.singletonList(2)), "active-only search");
        check(lists.inactiveRows.size() == 4 && lists.inactive.contains("demo.a"), "left pane untouched");
        lists.filterInactive("BcD");
        check(lists.inactiveRows.equals(Collections.singletonList(orphan)), "folder-only search");
        check(lists.activeSlots.equals(Collections.singletonList(2)), "right pane untouched");
        lists.filterInactive("");
        check(lists.inactiveRows.equals(Arrays.asList(royalty, bio, a, orphan)), "clear restores sorted rows");
        check(lists.inactive.contains("demo.a") && lists.byId == lookup, "hidden checks and lookup retained");
        check(!lists.canRefilter(pool, changed, new LoadOrderDiag()), "replaced diagnosis");
        Collections.swap(changed, 1, 2);
        check(!lists.canRefilter(pool, changed, diag), "same size, reordered draft");
        Collections.swap(changed, 1, 2);
        pool.set(0, item("new", "New", false));
        check(!lists.canRefilter(pool, changed, diag), "same size, replaced mod");
        check(!lists.canRefilter(null, changed, diag), "index invalidated");
        lists.rebuild(null, draft, null, "", "2", "all");
        check(lists.activeSlots.equals(Collections.singletonList(1)), "number search while indexing");
        check(lists.byId.isEmpty() && lists.inactiveTotal == 0, "no stale index");
        lists.rebuild(installed, null, null, "", "", "all");
        check(lists.activeSlots.isEmpty() && lists.inactiveRows.isEmpty() && lists.activeIds.isEmpty(), "reset");
        System.out.println("PASS mod list projection, slot stability, DLC, filters, availability and reset");
    }
}
