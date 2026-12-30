package com.local.waylith.port;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Transient selection in one mod pane. Selection follows IDs; gestures follow visible positions. */
final class ModSelection {
    private final List<String> rows = new ArrayList<>();
    private final Set<String> selected = new LinkedHashSet<>();
    private final Set<String> beforeSwipe = new LinkedHashSet<>();
    private int selectable;
    private boolean swiping;
    private String anchor;
    private boolean range;
    private boolean enabled;

    void beginRows() {
        // A filter or index refresh can change which mod a finger is pointing at.
        endSwipe();
        rows.clear();
        selectable = 0;
    }

    void addRow(String id) {
        // Keep an empty placeholder for locked/unidentified rows so indices stay aligned.
        rows.add(id);
        if (!id.isEmpty()) selectable++;
    }

    void retainEligible(Set<String> eligible, boolean keepEmptyMode) {
        selected.retainAll(eligible);
        if (anchor != null && !eligible.contains(anchor)) anchor = null;
        if (enabled && eligible.isEmpty() && !keepEmptyMode) clear();
    }

    void enable() { enabled = true; }

    void clear() {
        enabled = false;
        range = false;
        anchor = null;
        selected.clear();
        endSwipe();
    }

    boolean enabled() { return enabled; }
    boolean rangeEnabled() { return range; }
    int count() { return selected.size(); }
    int visibleCount() { return selectable; }
    boolean contains(String id) { return selected.contains(id); }
    boolean hasAnchor() { return anchor != null; }
    boolean anchorVisible() { return anchor != null && rows.contains(anchor); }
    boolean isAnchor(String id) { return range && anchor != null && anchor.equals(id); }

    boolean canSelect(int pos) {
        return pos >= 0 && pos < rows.size() && !rows.get(pos).isEmpty();
    }

    boolean selectedAt(int pos) {
        return canSelect(pos) && selected.contains(rows.get(pos));
    }

    void toggleRange() {
        range = !range;
        if (!range) anchor = null;
    }

    void selectAnchor(String id) {
        selected.add(id);
        anchor = id;
    }

    void toggle(String id) {
        if (!selected.remove(id)) selected.add(id);
        anchor = id;
    }

    boolean allVisibleSelected() {
        if (selectable == 0 || selected.isEmpty()) return false;
        for (String id : rows) {
            if (!id.isEmpty() && !selected.contains(id)) return false;
        }
        return true;
    }

    boolean toggleAllVisible() {
        if (selectable == 0) return false;
        setInterval(0, rows.size() - 1, !allVisibleSelected());
        return true;
    }

    /** A range inherits the anchor's checked state, including when it was unchecked. */
    int applyRange(int position, String target) {
        if (anchor == null || !canSelect(position) || !rows.get(position).equals(target)) return 0;
        int from = rows.indexOf(anchor);
        if (from < 0 || from == position) return 0;
        int touched = setInterval(from, position, selected.contains(anchor));
        anchor = target;
        return touched;
    }

    void beginSwipe() {
        beforeSwipe.clear();
        beforeSwipe.addAll(selected);
        swiping = true;
    }

    boolean swipe(int from, int to, boolean check) {
        if (!swiping || rows.isEmpty()) return false;
        // Always start at the original selection so reversing the gesture restores previous rows.
        selected.clear();
        selected.addAll(beforeSwipe);
        setInterval(from, to, check);
        if (canSelect(to)) anchor = rows.get(to);
        return true;
    }

    void endSwipe() {
        swiping = false;
        beforeSwipe.clear();
    }

    private int setInterval(int from, int to, boolean check) {
        int lo = Math.max(0, Math.min(from, to));
        int hi = Math.min(rows.size() - 1, Math.max(from, to));
        int touched = 0;
        for (int i = lo; i <= hi; i++) {
            String id = rows.get(i);
            if (id.isEmpty()) continue;
            if (check) selected.add(id);
            else selected.remove(id);
            touched++;
        }
        return touched;
    }
}
