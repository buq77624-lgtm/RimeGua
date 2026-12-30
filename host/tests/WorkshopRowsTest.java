package com.local.waylith.port;

import java.util.*;
import com.local.waylith.port.WorkshopCatalog.Entry;

public final class WorkshopRowsTest {
    private static Entry entry(String id, String state) {
        Entry e = new Entry();
        e.id = id;
        e.title = "Item " + id;
        e.tags = "Mod";
        e.state = state;
        return e;
    }

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        WorkshopRows rows = new WorkshopRows("local"::equals);
        Entry local = entry("local", "");
        Entry newer = entry("newer", "Outdated");
        Entry plain = entry("plain", "");
        Entry external = entry("external", "Untracked");
        Entry retry = entry("retry", "Installed");
        rows.queue.put("retry", "Failed");
        List<Entry> all = Arrays.asList(local, newer, plain, external, retry);
        rows.filter(all, "subscriptions", "", 0);
        rows.selectVisible();
        check(rows.batchIds().equals(Arrays.asList("newer", "plain", "retry")), "catalog order and retry");
        rows.filter(all, "subscriptions", "", 2);
        check(rows.visible.equals(Arrays.asList(local, newer, external)), "installed filter");
        check(rows.selected.equals(Collections.singleton("newer")), "drop hidden selections");
        rows.filter(all, "subscriptions", "MoD", 3);
        check(rows.visible.equals(Collections.singletonList(newer)), "case-insensitive tag search");
        rows.queue.put("newer", "Downloading");
        rows.filter(all, "subscriptions", "", 1);
        check(rows.selected.isEmpty() && rows.batchIds().equals(Arrays.asList("plain", "retry")), "live download");
        rows.queue.put("newer", "Done");
        rows.filter(all, "updates", "", 0);
        check(rows.visible.equals(Arrays.asList(plain, external, retry)), "exclude completed updates");
        rows.filter(all, "discover", "server-side search", 3);
        check(rows.visible.equals(all), "no local discovery filter");
        rows.selected.add("gone");
        rows.filter(all, "subscriptions", "pLAin", 0);
        check(rows.selected.isEmpty() && rows.visible.equals(Collections.singletonList(plain)), "stale selection");

        int[] calls = {0};
        WorkshopRows many = new WorkshopRows(id -> { calls[0]++; return false; });
        List<Entry> items = new ArrayList<>();
        for (int i = 0; i < 10000; i++) items.add(entry(Integer.toString(i), ""));
        many.filter(items, "subscriptions", "", 0);
        many.selectVisible();
        check(many.selected.size() == 10000, "select all");
        calls[0] = 0;
        many.filter(items, "subscriptions", "item 9", 0);
        check(calls[0] == items.size(), "one status lookup per entry");
        check(many.selected.size() == 1111 && many.batchIds().size() == 1111, "filter after select all");
        many.selectVisible();
        check(many.selected.isEmpty(), "clear");
        System.out.println("PASS workshop state, filters, batch order, 10000 selected rows");
    }
}
