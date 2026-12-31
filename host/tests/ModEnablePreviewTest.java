package com.local.waylith.port;

import java.util.*;
import com.local.waylith.port.LauncherBackend.ModInspectItem;

public final class ModEnablePreviewTest {
    static ModInspectItem item(String id) {
        ModInspectItem m = new ModInspectItem();
        m.packageId = id;
        return m;
    }

    static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) {
        ModInspectItem core = item(ModLists.CORE);
        core.isOfficial = true;
        ModInspectItem hidden = item("X_steam"), duplicate = item("x");
        ModSelection selection = new ModSelection();
        selection.toggle("x");
        selection.toggle(ModLists.CORE);
        check(ModEnablePreview.selected(null, selection).isEmpty());
        check(ModEnablePreview.selected(Arrays.asList(null,core,hidden,item("y"),duplicate), selection)
                .equals(Arrays.asList(hidden,duplicate)));
        for (boolean filter : new boolean[]{true,false}) for (int n=0;n<50;n++) {
            List<ModInspectItem> rows = new ArrayList<>(Arrays.asList(null,core,item(" "),item(null)));
            for (int i=0;i<n;i++) rows.add(item("id."+i));
            ModEnablePreview preview = new ModEnablePreview(rows,filter);
            List<ModInspectItem> expected = new ArrayList<>(rows.subList(4,rows.size()));
            rows.clear();
            check(preview.targets.equals(expected) && preview.message().contains("跳过 2 个"));
            check(preview.title().contains("筛选") == filter && preview.message().contains("智能排序") == (n>=25));
            check(preview.message().contains("草稿") && preview.completion().contains("筛选") == filter);
        }
        System.out.println("PASS snapshot, filtered and manual selection, 25-item boundary and missing IDs");
    }
}
