package com.local.waylith.port;

import com.local.waylith.port.LauncherBackend.WorkshopItemInfo;
import com.local.waylith.port.LauncherBackend.WorkshopStateSnapshot;
import com.local.waylith.port.WorkshopNavigation.Pane;
import com.local.waylith.port.WorkshopQueuePresentation.Counts;
import com.local.waylith.port.WorkshopQueuePresentation.Filter;
import java.util.Arrays;
import java.util.List;

public final class WorkshopNavigationTest {
    private static void check(boolean ok, String where) {
        if (!ok) throw new AssertionError(where);
    }

    private static void add(WorkshopStateSnapshot snap, String state) {
        WorkshopItemInfo item = new WorkshopItemInfo();
        item.state = state;
        snap.items.add(item);
    }

    public static void main(String[] args) {
        List<String> keys = Arrays.asList("discover", "subscriptions", "queue", "updates", "account");
        check(Pane.values().length == keys.size(), "tabs");
        for (Pane pane : Pane.values()) check(pane.key.equals(keys.get(pane.ordinal())), pane.key);

        WorkshopStateSnapshot snap = new WorkshopStateSnapshot();
        Counts empty = new Counts(snap);
        check("下载".equals(Pane.QUEUE.label(empty, true, "Online")), "empty queue");
        check("更新".equals(Pane.UPDATES.label(empty, true, "Online")), "empty updates");
        for (String state : Arrays.asList("Queued", "Downloading", "Installing", "Unknown", "Failed",
                "Untracked", "Installed", "Done", "Outdated", "Outdated")) add(snap, state);
        Counts mixed = new Counts(snap);
        check(mixed.get(Filter.UPDATABLE) == 4 && mixed.outdated == 2, "queue vs updates");
        check("下载 3".equals(Pane.QUEUE.label(mixed, true, "Online")), "active only");
        check("更新 2".equals(Pane.UPDATES.label(mixed, true, "Online")), "outdated only");
        check(new WorkshopQueuePresentation(snap, true, mixed).counts == mixed, "reuse snapshot");
        check("账号 ●".equals(Pane.ACCOUNT.label(mixed, true, "Online")), "online");
        check("验证".equals(Pane.ACCOUNT.label(mixed, true, "NeedCode")), "code");
        check("账号".equals(Pane.ACCOUNT.label(mixed, true, "WaitingApproval")), "approval");
        for (int i = 0; i < 120; i++) {
            add(snap, "Queued");
            add(snap, "Outdated");
        }
        Counts many = new Counts(snap);
        check("下载 99".equals(Pane.QUEUE.label(many, true, "Online")), "queue cap");
        check("更新 99".equals(Pane.UPDATES.label(many, true, "Online")), "updates cap");
        check(many.outdated == LauncherBackend.countWorkshopOutdated(snap), "backend agreement");
        for (Pane pane : Pane.values()) check(pane.title.equals(pane.label(many, false, "Off")), "stopped");
        System.out.println("PASS workshop destinations, session labels, mixed states, shared counts and caps");
    }
}
