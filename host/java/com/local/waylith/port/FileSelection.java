package com.local.waylith.port;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import com.local.waylith.port.LauncherBackend.FileEntry;

/** Operations on the current directory snapshot. The activity owns the selection and gesture lifetime. */
final class FileSelection {
    private final Predicate<File> protectedPath;

    FileSelection(Predicate<File> protectedPath) {
        this.protectedPath = protectedPath;
    }

    static void filter(List<FileEntry> source, List<FileEntry> output, String query, Map<String, String> modNames) {
        output.clear();
        if (source == null) return;
        String key = query.trim().toLowerCase(Locale.US);
        if (key.isEmpty()) {
            output.addAll(source);
            return;
        }
        for (FileEntry entry : source) {
            String resolved = modNames == null ? null : modNames.get(entry.name);
            if (entry.name.toLowerCase(Locale.US).contains(key)
                    || (resolved != null && resolved.toLowerCase(Locale.US).contains(key))) output.add(entry);
        }
    }

    // Batch actions use the entire directory, including selections hidden by a search.
    List<FileEntry> collect(List<FileEntry> directory, Set<String> selected) {
        List<FileEntry> items = new ArrayList<>();
        if (directory == null || selected.isEmpty()) return items;
        for (FileEntry entry : directory) {
            if (!protectedPath.test(entry.file) && selected.contains(entry.file.getAbsolutePath())) items.add(entry);
        }
        return items;
    }

    static int position(List<FileEntry> entries, String key) {
        if (key == null || key.isEmpty()) return -1;
        for (int i = 0; i < entries.size(); i++)
            if (key.equals(entries.get(i).file.getAbsolutePath())) return i;
        return -1;
    }

    static void toggle(Set<String> selected, String path) {
        if (!selected.remove(path)) selected.add(path);
    }

    void range(List<FileEntry> visible, Set<String> selected, int anchor, int end, boolean check) {
        int lo = Math.max(0, Math.min(anchor, end));
        int hi = Math.min(visible.size() - 1, Math.max(anchor, end));
        for (int i = lo; i <= hi; i++) {
            File file = visible.get(i).file;
            if (protectedPath.test(file)) continue;
            if (check) selected.add(file.getAbsolutePath());
            else selected.remove(file.getAbsolutePath());
        }
    }

    // Reapply the current span over the initial selection so reversing a swipe restores previous rows.
    void swipe(List<FileEntry> visible, Set<String> selected, Set<String> original, int anchor, int end, boolean check) {
        selected.clear();
        selected.addAll(original);
        range(visible, selected, anchor, end, check);
    }

    void invert(List<FileEntry> visible, Set<String> selected) {
        for (FileEntry entry : visible)
            if (!protectedPath.test(entry.file)) toggle(selected, entry.file.getAbsolutePath());
    }

    enum Visible { NONE_SELECTABLE, PARTIAL_OR_EMPTY, ALL }

    Visible state(List<FileEntry> visible, Set<String> selected) {
        boolean selectable = false;
        for (FileEntry entry : visible) {
            if (protectedPath.test(entry.file)) continue;
            if (!selected.contains(entry.file.getAbsolutePath())) return Visible.PARTIAL_OR_EMPTY;
            selectable = true;
        }
        return selectable ? Visible.ALL : Visible.NONE_SELECTABLE;
    }

    void toggleAll(List<FileEntry> visible, Set<String> selected) {
        boolean check = state(visible, selected) != Visible.ALL;
        range(visible, selected, 0, visible.size() - 1, check);
    }
}
