package com.local.waylith.port;

import java.util.HashMap;
import java.util.Map;
import com.local.waylith.port.LauncherBackend.WorkshopItemInfo;
import com.local.waylith.port.LauncherBackend.WorkshopPublicMeta;
import com.local.waylith.port.LauncherBackend.WorkshopStateSnapshot;

public class WorkshopPresentationTest {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    public static void main(String[] args) {
        WorkshopStateSnapshot queue = new WorkshopStateSnapshot();
        check(WorkshopPresentation.overallPercent(queue) == -1, "no work");
        WorkshopItemInfo item = new WorkshopItemInfo();
        item.id = "A";
        item.state = "Queued";
        queue.items.add(item);
        check(WorkshopPresentation.overallPercent(queue) == 1, "queued");
        item.state = "Downloading";
        item.speedBytesPerSec = 8192;
        item.progress = .25f;
        check(WorkshopPresentation.overallPercent(queue) == 25, "unknown total");
        check(WorkshopPresentation.activeSpeed(queue) == 8192, "active speed");
        queue.activeItemId = item.id;
        queue.queueTotal = 5;
        queue.queueDone = 2;
        check(WorkshopPresentation.overallPercent(queue) == 45, "weighted progress");
        check("25%".equals(WorkshopPresentation.stateLabel(item)), "row");
        String before = WorkshopPresentation.fingerprint(true, queue);
        queue.valid = true;
        check(!before.equals(WorkshopPresentation.fingerprint(true, queue)), "snapshot validity");
        String guest = WorkshopPresentation.fingerprint(true, queue);
        queue.personal = true;
        check(!guest.equals(WorkshopPresentation.fingerprint(true, queue)), "personal mode refresh");
        String qr = WorkshopPresentation.fingerprint(true, queue);
        queue.guestOnline = true;
        check(!qr.equals(WorkshopPresentation.fingerprint(true, queue)), "guest download state");
        String active = WorkshopPresentation.fingerprint(true, queue);
        queue.cooldown = true;
        check(!active.equals(WorkshopPresentation.fingerprint(true, queue)), "login cooldown");
        queue.personal = queue.guestOnline = queue.cooldown = false;
        item.state = "Paused";
        item.speedBytesPerSec = 0;
        check(WorkshopPresentation.activeSpeed(queue) == 0, "pause");
        item.state = "Downloading";
        item.progress = .5f;
        check(WorkshopPresentation.overallPercent(queue) == 50, "resume");
        item.state = "Done";
        queue.queueDone = 5;
        check(WorkshopPresentation.overallPercent(queue) == 99, "wait for service completion");
        check("1.7".equals(WorkshopPresentation.versionTag("1.5, 1.7,Tags")), "tag");
        check("old".equals(WorkshopPresentation.versionTag("1.6")), "old version");
        check("".equals(WorkshopPresentation.versionTag("1.7.3,other")), "non-version");
        Map<String, WorkshopPublicMeta> data = new HashMap<>();
        WorkshopPresentation display = new WorkshopPresentation(data);
        check("A".equals(display.title(item)), "placeholder");
        item.title = null;
        check("A".equals(display.title(item)), "null title before metadata arrives");
        WorkshopPublicMeta pub = new WorkshopPublicMeta();
        pub.title = "remote";
        pub.previewUrl = "remote-image";
        data.put(item.id, pub);
        check("remote".equals(display.title(item)) && "remote-image".equals(display.previewUrl(item)), "late metadata");
        item.title = "local";
        check("local".equals(display.title(item)), "local priority");
        System.out.println("PASS workshop progress, pause, resume, completion, tags and metadata");
    }
}
