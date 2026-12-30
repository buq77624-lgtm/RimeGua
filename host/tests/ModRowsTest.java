package com.local.waylith.port;

import com.local.waylith.port.LauncherBackend.ModInspectItem;
import com.local.waylith.port.LauncherBackend.ModIssue;
import java.util.Arrays;
import java.util.Locale;

public final class ModRowsTest {
    private static void check(boolean value, String what) {
        if (!value) throw new AssertionError(what);
    }

    private static ModIssue issue(int severity, String text) {
        ModIssue issue = new ModIssue();
        issue.severity = severity;
        issue.message = text;
        return issue;
    }

    public static void main(String[] args) {
        for (int index = 0; index <= 2000; index++) {
            check(ModRows.slotLabel(index).equals(String.format(Locale.US, "#%03d", index + 1)), "slot " + index);
        }
        check(ModRows.mode(-1, 4, true) == ModRows.Mode.SELECT, "select");
        check(ModRows.mode(-1, 4, false) == ModRows.Mode.NORMAL, "normal");
        check(ModRows.mode(3, 4, true) == ModRows.Mode.TARGET, "place");
        check(ModRows.mode(4, 4, true) == ModRows.Mode.MOVING, "picked");
        ModRows.Summary row = new ModRows.Summary();
        row.active("missing", null, Arrays.asList(issue(0, "tip"), issue(1, "warn"),
            issue(2, "first"), issue(2, "second")));
        check(row.severity == 2 && "first (+2)".equals(row.text), "error priority");
        row.active("demo", null, null);
        check(row.severity == 0 && "demo".equals(row.text), "reset on reuse");
        ModInspectItem item = new ModInspectItem();
        item.packageId = null;
        item.folderName = "folder";
        row.inactive(item);
        check("folder".equals(row.text), "missing ID");
        item.supportedVersions = "1.6";
        item.active = true;
        item.dllCount = 1;
        row.inactive(item);
        check(row.severity == 1 && "folder · 旧版 · 待预编译".equals(row.text), "status");
        item.isOfficial = true;
        row.inactive(item);
        check(row.severity == 0 && "folder · 官方 DLC".equals(row.text), "DLC");
        row.active("core", item, Arrays.asList(issue(0, "tip")));
        check("core · 官方扩展".equals(row.text), "official");
        check("M".equals(ModRows.initial(null)) && "A".equals(ModRows.initial("abc")), "initial");
        check("🌐".equals(ModRows.initial("🌐地图")), "surrogate");
        item.absPath = null;
        check(!ModRows.hasPreviewPath(null) && !ModRows.hasPreviewPath(item), "null path");
        item.absPath = "";
        check(!ModRows.hasPreviewPath(item), "empty path");
        item.absPath = "/mods/demo";
        check(ModRows.hasPreviewPath(item), "path present");
        System.out.println("PASS mod row text, numbering, modes and recycled metadata");
    }
}
