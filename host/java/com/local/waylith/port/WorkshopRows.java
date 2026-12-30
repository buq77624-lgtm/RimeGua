package com.local.waylith.port;

import java.util.*;
import java.util.function.Predicate;
import com.local.waylith.port.WorkshopCatalog.Entry;

/** UI-thread model. The catalog owns ordering, while the queue owns live transfer state. */
final class WorkshopRows {
    private final Predicate<String> installed;
    final Map<String, String> queue = new HashMap<>();
    final Set<String> selected = new LinkedHashSet<>();
    final List<Entry> visible = new ArrayList<>();

    WorkshopRows(Predicate<String> installed) {
        this.installed = installed;
    }

    static boolean privatePage(String mode) {
        return "subscriptions".equals(mode) || "updates".equals(mode);
    }

    String state(Entry entry) {
        String live = queue.get(entry.id);
        if ("Queued".equals(live) || "Downloading".equals(live) || "Installing".equals(live)
                || "Done".equals(live) || "Failed".equals(live)) return live;
        if ("Outdated".equals(entry.state) || "Outdated".equals(live)) return "Outdated";
        if (!entry.state.isEmpty()) return entry.state;
        if (installed.test(entry.id)) return "Installed";
        return live == null ? "" : live;
    }

    static boolean canAdd(String state) {
        return state.isEmpty() || "Failed".equals(state) || "Outdated".equals(state) || "Unknown".equals(state);
    }

    void filter(Collection<Entry> entries, String mode, String query, int filter) {
        visible.clear();
        boolean subscriptions = "subscriptions".equals(mode);
        boolean updates = "updates".equals(mode);
        String term = privatePage(mode) ? query.toLowerCase(Locale.ROOT) : "";
        // Intersect by ID in one pass, even with thousands of subscriptions selected.
        Set<String> kept = selected.isEmpty() ? null : new HashSet<>();
        for (Entry e : entries) {
            String state = state(e);
            boolean current = "Done".equals(state) || "Installed".equals(state);
            if (updates && current) continue;
            if (!term.isEmpty() && !(e.title + " " + e.id + " " + e.tags).toLowerCase(Locale.ROOT).contains(term))
                continue;
            if (subscriptions) {
                boolean installed = current || "Untracked".equals(state) || "Outdated".equals(state);
                if ((filter == 1 && installed) || (filter == 2 && !installed)
                        || (filter == 3 && !"Outdated".equals(state))) continue;
            }
            visible.add(e);
            if (kept != null && selected.contains(e.id) && canAdd(state)) kept.add(e.id);
        }
        if (kept != null) selected.retainAll(kept);
    }

    void selectVisible() {
        if (selected.isEmpty()) {
            for (Entry e : visible) if (canAdd(state(e))) selected.add(e.id);
        } else {
            selected.clear();
        }
    }

    List<String> batchIds() {
        List<String> ids = new ArrayList<>();
        for (Entry e : visible)
            if ((selected.isEmpty() || selected.contains(e.id)) && canAdd(state(e))) ids.add(e.id);
        return ids;
    }
}
