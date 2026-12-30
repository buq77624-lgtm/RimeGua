package com.local.waylith.port;

import java.util.Arrays;
import com.local.waylith.port.LauncherTaskManager.TaskItem;

public class TaskPresentationTest {
    public static void main(String[] args) {
        TaskItem one = new TaskItem(1, "one", "1", "", false, false, false, 0);
        TaskItem two = new TaskItem(2, "two", "2", "", false, false, false, 0);
        TaskItem three = new TaskItem(3, "three", "3", "", true, false, false, 0);
        one.unread = two.unread = three.unread = true;
        two.state = LauncherTaskManager.STATE_ERROR;
        TaskPresentation summary = new TaskPresentation(Arrays.asList(three, two, one));
        if (summary.firstRunning != three || summary.runningCount != 2 ||
            summary.newestUnread != two || summary.unreadCount != 1) throw new AssertionError("running");
        three.state = LauncherTaskManager.STATE_CANCELLED;
        one.state = LauncherTaskManager.STATE_ERROR;
        one.unread = false;
        summary = new TaskPresentation(Arrays.asList(three, two, one));
        if (summary.firstRunning != null || summary.runningCount != 0 ||
            summary.newestUnread != three || summary.unreadCount != 2) throw new AssertionError("unread");
        if (!"进行中".equals(TaskPresentation.progress(-1, "1 MB/s", 2)) ||
            !"1 MB/s".equals(TaskPresentation.progress(-1, "1 MB/s", 1)) ||
            !"23% · 1 MB/s".equals(TaskPresentation.progress(23, "1 MB/s", 1)) ||
            !"23%".equals(TaskPresentation.progress(23, "1 MB/s", 2))) throw new AssertionError("progress");
        System.out.println("PASS task priority, unread count and concurrent progress");
    }
}
