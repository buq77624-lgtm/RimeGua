package com.local.waylith.port;

import com.local.waylith.port.LauncherBackend.SaveFileInfo;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Metadata only. Never open or hash save contents while refreshing the dashboard. */
final class SaveLibrary {
    private SaveLibrary() {}

    // Keep the expanded range across a stats refresh, without retaining Views or files.
    static final class Window {
        private static final int BATCH = 20;
        private int limit = BATCH;

        int visible(int total) {
            return Math.min(total, limit);
        }

        int next(int total) {
            return Math.min(BATCH, total - visible(total));
        }

        int expand(int total) {
            limit += next(total);
            return visible(total);
        }
    }

    static boolean isSave(String name) {
        return name.regionMatches(true, name.length() - 4, ".rws", 0, 4);
    }

    static String baseName(String name) {
        return isSave(name) ? name.substring(0, name.length() - 4) : name;
    }

    // Existing backup-center display heuristic. Never use it to decide whether to replace a file.
    static boolean isCopy(String name) {
        String low = name.toLowerCase(Locale.US);
        return low.contains("备份") || low.contains("backup") || low.contains(".orig.")
                || low.endsWith(".old") || low.contains("导入");
    }

    static List<SaveFileInfo> list(File dir) {
        List<SaveFileInfo> result = scan(dir);
        return result == null ? new ArrayList<>() : result;
    }

    // A comparison needs to distinguish an unreadable directory from an empty library.
    static List<SaveFileInfo> scan(File dir) {
        File[] files = dir.listFiles();
        if (files == null) return null;
        List<SaveFileInfo> result = new ArrayList<>();
        for (File f : files) {
            if (!isSave(f.getName()) || !f.isFile()) continue;
            SaveFileInfo info = new SaveFileInfo();
            info.file = f;
            info.name = f.getName();
            info.sizeBytes = f.length();
            info.lastModified = f.lastModified();
            result.add(info);
        }
        result.sort((a, b) -> Long.compare(b.lastModified, a.lastModified));
        return result;
    }
}
