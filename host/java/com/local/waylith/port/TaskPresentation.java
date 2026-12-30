package com.local.waylith.port;

import java.util.List;

/** One pass over the newest-first snapshot. No duplicate list of running tasks. */
final class TaskPresentation {
    final LauncherTaskManager.TaskItem firstRunning;
    final LauncherTaskManager.TaskItem newestUnread;
    final int runningCount;
    final int unreadCount;

    TaskPresentation(List<LauncherTaskManager.TaskItem> snapshot) {
        LauncherTaskManager.TaskItem first = null;
        LauncherTaskManager.TaskItem unread = null;
        int active = 0;
        int finished = 0;
        for (LauncherTaskManager.TaskItem item : snapshot) {
            if (item.isRunning()) {
                if (first == null) first = item;
                active++;
            } else if (item.unread) {
                if (unread == null) unread = item;
                finished++;
            }
        }
        firstRunning = first;
        newestUnread = unread;
        runningCount = active;
        unreadCount = finished;
    }

    static String progress(int pct, String speed, int activeTotal) {
        if (activeTotal == 1 && !speed.isEmpty()) return pct >= 0 ? (pct + "% · " + speed) : speed;
        return pct >= 0 ? (pct + "%") : "进行中";
    }
}
