package com.local.waylith.port;

import com.local.waylith.port.LauncherBackend.WorkshopItemInfo;
import com.local.waylith.port.LauncherBackend.WorkshopPublicMeta;
import com.local.waylith.port.LauncherBackend.WorkshopStateSnapshot;
import com.local.waylith.port.WorkshopQueuePresentation.Filter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WorkshopQueueTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    public static void main(String[] args) {
        WorkshopStateSnapshot snap = new WorkshopStateSnapshot();
        WorkshopQueuePresentation model = new WorkshopQueuePresentation(snap, true);
        check(!model.running && model.status.isEmpty() && model.title.equals("工坊队列（0）"), "empty");
        snap.busy = true;
        model = new WorkshopQueuePresentation(snap, true);
        check(model.running && model.busyLabel.equals("处理中…") && model.progress == 6
                && model.status.equals("后台下载队列运行中…"), "pending");
        check(new WorkshopQueuePresentation(snap, false).status.isEmpty(), "stale busy state");
        String[] states = {"Unknown", "Outdated", "Failed", "Installed", "Done", "Downloading",
                           "Installing", "Queued", "", null, "Other"};
        for (int i = 0; i < states.length; i++) {
            WorkshopItemInfo item = new WorkshopItemInfo();
            item.id = "ID" + i;
            item.state = states[i];
            item.selected = i % 2 == 0;
            item.title = item.id;
            snap.items.add(item);
        }
        snap.activeItemId = "ID5";
        snap.queueDone = 2;
        snap.queueTotal = 4;
        snap.items.get(5).progress = .5f;
        snap.items.get(5).speedBytesPerSec = 2048;
        model = new WorkshopQueuePresentation(snap, true);
        check(model.download.equals("下载已选 (6)") && model.busyLabel.equals("2 KB/s")
                && model.progress == 63 && model.status.equals("后台下载队列运行中… · 2/4 · 2 KB/s"), "busy");
        snap.status = "已暂停";
        model = new WorkshopQueuePresentation(snap, false);
        check(!model.running && model.status.equals("已暂停 · 2/4 · 2 KB/s"), "stopped with status");
        Map<String, WorkshopPublicMeta> meta = new HashMap<>();
        WorkshopPublicMeta extra = new WorkshopPublicMeta();
        extra.title = "Widget";
        extra.tags = "建筑";
        meta.put("ID4", extra);
        snap.items.get(1).title = "Widget";
        snap.items.get(5).tags = "建筑";
        WorkshopPresentation display = new WorkshopPresentation(meta);
        List<WorkshopItemInfo> rows = new ArrayList<>();
        String[] keys = {"all","updatable","installed","active","selected"};
        String[] phone = {"全部(11)","待更(3)","已装(2)","下载(3)","已选(6)"};
        String[] wide = {"全部 (11)","待装/更新 (3)","已安装 (2)","下载中 (3)","已选 (6)"};
        for (Filter f : Filter.values()) {
            int i = f.ordinal();
            check(keys[i].equals(f.key) && model.counts.label(f,true).equals(phone[i])
                    && model.counts.label(f,false).equals(wide[i]), "labels " + f);
        }
        String[] modes = {"all","updatable","installed","active","selected",null,"future"};
        String[] queries = {null," ", " WiDgET ", "建筑", "id1", "none"};
        for (String mode : modes) for (String query : queries) {
            WorkshopQueuePresentation.filterInto(rows, snap, mode, query, display);
            int count = 0;
            for (int i = 0; i < states.length; i++) {
                if ("updatable".equals(mode) && i > 2 || "installed".equals(mode) && (i < 3 || i > 4)
                        || "active".equals(mode) && (i < 5 || i > 7) || "selected".equals(mode) && i % 2 != 0) continue;
                if (" WiDgET ".equals(query) && i != 1 && i != 4 || "建筑".equals(query) && i != 4 && i != 5
                        || "id1".equals(query) && i != 1 && i != 10 || "none".equals(query)) continue;
                check(rows.get(count++) == snap.items.get(i), "identity/order " + mode + query);
            }
            check(count == rows.size(), "length " + mode + query);
        }
        for (int i = 0; i < states.length; i++) {
            WorkshopItemInfo item = snap.items.get(i);
            check(item.state == states[i] && item.selected == (i % 2 == 0) && item.id.equals("ID"+i), "input changed");
        }
        System.out.println("PASS workshop header, 10 labels, 42 filter/search combinations, input identity");
    }
}
