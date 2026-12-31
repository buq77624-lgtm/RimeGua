package com.local.waylith.port;

import java.util.List;
import java.util.Locale;
import com.local.waylith.port.LauncherBackend.WorkshopItemInfo;
import com.local.waylith.port.LauncherBackend.WorkshopStateSnapshot;

/** Presentation for a single refresh. Does not retain items or change the download queue. */
final class WorkshopQueuePresentation {
    enum Filter {
        ALL("all", "全部", "全部"),
        UPDATABLE("updatable", "待更", "待装/更新"),
        INSTALLED("installed", "已装", "已安装"),
        ACTIVE("active", "下载", "下载中"),
        SELECTED("selected", "已选", "已选");

        final String key;
        private final String compact, full;

        Filter(String key, String compact, String full) {
            this.key = key;
            this.compact = compact;
            this.full = full;
        }

        private static Filter category(String state) {
            if ("Unknown".equals(state) || "Outdated".equals(state) || "Failed".equals(state)) return UPDATABLE;
            if ("Installed".equals(state) || "Done".equals(state)) return INSTALLED;
            if ("Downloading".equals(state) || "Installing".equals(state) || "Queued".equals(state)) return ACTIVE;
            return null;
        }

        private static Filter fromKey(String key) {
            for (Filter filter : values()) if (filter.key.equals(key)) return filter;
            return ALL;
        }

        private boolean accepts(WorkshopItemInfo item) {
            if (this == ALL) return true;
            return this == SELECTED ? item.selected : this == category(item.state);
        }
    }

    static final class Counts {
        private final int[] counts = new int[Filter.values().length];

        // Only real updates belong on the tab. The queue filter also includes missing and failed items.
        final int outdated;

        Counts(WorkshopStateSnapshot snap) {
            int updates = 0;
            counts[Filter.ALL.ordinal()] = snap.items.size();
            for (WorkshopItemInfo item : snap.items) {
                if ("Outdated".equals(item.state)) updates++;
                Filter bucket = Filter.category(item.state);
                if (bucket != null) counts[bucket.ordinal()]++;
                if (item.selected) counts[Filter.SELECTED.ordinal()]++;
            }
            outdated = updates;
        }

        int get(Filter filter) { return counts[filter.ordinal()]; }

        String label(Filter filter, boolean phone) {
            return (phone ? filter.compact : filter.full + " ") + "(" + get(filter) + ")";
        }
    }

    final Counts counts;
    final boolean running;
    final String title, download, busyLabel, status;
    final int progress;

    WorkshopQueuePresentation(WorkshopStateSnapshot snap, boolean serviceRunning) {
        this(snap, serviceRunning, new Counts(snap));
    }

    WorkshopQueuePresentation(WorkshopStateSnapshot snap, boolean serviceRunning, Counts counts) {
        this.counts = counts;
        title = "工坊队列（" + counts.get(Filter.ALL) + "）";
        download = "下载已选 (" + counts.get(Filter.SELECTED) + ")";
        running = serviceRunning && snap.busy;
        boolean visible = running || !snap.status.isEmpty();
        String speed = visible ? LauncherBackend.formatSpeed(WorkshopPresentation.activeSpeed(snap)) : "";
        busyLabel = speed.isEmpty() ? "处理中…" : speed;
        if (visible) {
            StringBuilder line = new StringBuilder(snap.status.isEmpty() ? "后台下载队列运行中…" : snap.status);
            if (snap.queueTotal > 0) line.append(" · ").append(snap.queueDone).append('/').append(snap.queueTotal);
            if (!speed.isEmpty()) line.append(" · ").append(speed);
            status = line.toString();
        } else {
            status = "";
        }
        int percent = running ? WorkshopPresentation.overallPercent(snap) : -1;
        progress = percent < 0 ? 6 : percent;
    }

    static void filterInto(List<WorkshopItemInfo> destination, WorkshopStateSnapshot snap,
                           String mode, String query, WorkshopPresentation display) {
        destination.clear();
        Filter filter = Filter.fromKey(mode);
        String q = query == null ? "" : query.trim().toLowerCase(Locale.US);
        for (WorkshopItemInfo item : snap.items) {
            if (!filter.accepts(item)) continue;
            if (!q.isEmpty()) {
                String title = display.title(item).toLowerCase(Locale.US);
                String id = item.id != null ? item.id.toLowerCase(Locale.US) : "";
                String tags = display.tags(item).toLowerCase(Locale.US);
                if (!title.contains(q) && !id.contains(q) && !tags.contains(q)) continue;
            }
            destination.add(item);
        }
    }
}
