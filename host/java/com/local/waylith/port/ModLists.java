package com.local.waylith.port;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.local.waylith.port.LauncherBackend.LoadOrderDiag;
import com.local.waylith.port.LauncherBackend.ModInspectItem;
import com.local.waylith.port.LauncherBackend.ModIssue;

import static com.local.waylith.port.LauncherBackend.normalizePkgId;

/** UI-thread projection of the installed index and the unsaved load order. Never edits either input. */
final class ModLists {
    static final String CORE = "ludeon.rimworld";
    final List<ModInspectItem> inactiveRows = new ArrayList<>();
    // Positions in the draft, including missing packages. A search must never renumber the slots.
    final List<Integer> activeSlots = new ArrayList<>();
    Map<String, ModInspectItem> byId = Collections.emptyMap();
    int inactiveTotal;
    final ModSelection active = new ModSelection();
    final ModSelection inactive = new ModSelection();
    final Set<String> inactiveIds = new HashSet<>();
    final Set<String> activeIds = new HashSet<>();

    // The index publishes new items. Keep only references, never a second copy of mod metadata.
    private final List<ModInspectItem> allInactive = new ArrayList<>();
    private final List<String> draftIds = new ArrayList<>();
    private final List<String> activeKeys = new ArrayList<>();
    private List<ModInspectItem> indexed;
    private LoadOrderDiag diagnosis;
    private boolean hasDraft;

    void rebuild(List<ModInspectItem> installed, List<String> draft, LoadOrderDiag diag,
                 String inactiveQuery, String activeQuery, String filter) {
        allInactive.clear();
        activeKeys.clear();
        draftIds.clear();
        inactiveIds.clear();
        activeIds.clear();
        byId = LauncherBackend.buildModLookupMap(installed);
        indexed = installed == null ? null : new ArrayList<>(installed);
        diagnosis = diag;
        hasDraft = draft != null;
        if (hasDraft) {
            for (String raw : draft) {
                String id = normalizePkgId(raw);
                draftIds.add(raw);
                activeKeys.add(id);
                if (!id.isEmpty()) activeIds.add(id);
            }
            if (installed != null) {
                for (ModInspectItem item : installed) {
                    String id = normalizePkgId(item.packageId);
                    if (isCore(item, id) || activeIds.contains(id)) continue;
                    allInactive.add(item);
                    if (!id.isEmpty()) inactiveIds.add(id);
                }
                Collections.sort(allInactive, INACTIVE_ORDER);
            }
            // Core participates in membership above, but cannot be batch-disabled.
            activeIds.remove(CORE);
        } else {
            active.clear();
            inactive.clear();
        }
        inactiveTotal = allInactive.size();
        filterActive(activeQuery, filter);
        filterInactive(inactiveQuery);
    }

    /** Reject stale projections even when a caller edited a list in place. */
    boolean canRefilter(List<ModInspectItem> installed, List<String> draft, LoadOrderDiag diag) {
        return hasDraft && draft != null && diagnosis == diag && draftIds.equals(draft)
            && (indexed == null ? installed == null : indexed.equals(installed));
    }

    void filterActive(String activeQuery, String filter) {
        activeSlots.clear();
        active.beginRows();
        String query = activeQuery.toLowerCase(Locale.US);
        String number = query.startsWith("#") ? query.substring(1) : query;
        for (int slot = 0; slot < draftIds.size(); slot++) {
            String id = activeKeys.get(slot);
            if ("issues".equals(filter) && !hasIssue(diagnosis, id)) continue;
            ModInspectItem item = byId.get(id);
            if ("dll".equals(filter) && (item == null || item.dllCount <= 0)) continue;
            if (!query.isEmpty() && !contains(draftIds.get(slot), query)
                    && !String.valueOf(slot + 1).equals(number) && !matches(item, query)) continue;
            activeSlots.add(slot);
            active.addRow(CORE.equals(id) ? "" : id);
        }
        active.retainEligible(activeIds, false);
    }

    void filterInactive(String inactiveQuery) {
        inactiveRows.clear();
        inactive.beginRows();
        String search = inactiveQuery.toLowerCase(Locale.US);
        for (ModInspectItem item : allInactive) {
            if (search.isEmpty() || matches(item, search) || contains(item.packageId, search)) {
                inactiveRows.add(item);
                inactive.addRow(normalizePkgId(item.packageId));
            }
        }
        inactive.retainEligible(inactiveIds, !inactiveQuery.isEmpty());
    }

    static boolean isCore(ModInspectItem item) {
        return item != null && isCore(item, normalizePkgId(item.packageId));
    }

    private static boolean isCore(ModInspectItem item, String id) {
        return item.isOfficial && (CORE.equals(id) || (id.isEmpty() && "core".equalsIgnoreCase(item.folderName)));
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.US).contains(query);
    }

    private static boolean matches(ModInspectItem item, String query) {
        return item != null && (contains(item.name, query) || contains(item.author, query)
                || contains(item.folderName, query));
    }

    private static boolean hasIssue(LoadOrderDiag diag, String id) {
        List<ModIssue> issues = diag == null ? null : diag.byPkg.get(id);
        if (issues != null) for (ModIssue issue : issues) if (issue.severity >= 1) return true;
        return false;
    }

    private static final Comparator<ModInspectItem> INACTIVE_ORDER = (a, b) -> {
        int rank = officialDlcRank(a) - officialDlcRank(b);
        if (rank != 0) return rank;
        String left = a.name == null ? "" : a.name;
        return left.compareToIgnoreCase(b.name == null ? "" : b.name);
    };

    private static int officialDlcRank(ModInspectItem item) {
        if (!item.isOfficial) return 99;
        switch (normalizePkgId(item.packageId)) {
            case "ludeon.rimworld.royalty": return 1;
            case "ludeon.rimworld.ideology": return 2;
            case "ludeon.rimworld.biotech": return 3;
            case "ludeon.rimworld.anomaly": return 4;
            case "ludeon.rimworld.odyssey": return 5;
            default: return 10;
        }
    }
}
