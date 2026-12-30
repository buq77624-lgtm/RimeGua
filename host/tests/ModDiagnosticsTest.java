package com.local.waylith.port;

import java.util.ArrayList;
import java.util.List;

import com.local.waylith.port.LauncherBackend.LoadOrderDiag;
import com.local.waylith.port.LauncherBackend.ModIssue;

public final class ModDiagnosticsTest {
    private static void check(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    public static void main(String[] args) {
        check(ModDiagnostics.counts(7, -1, true).equals("已启用 7"), "no index");
        check(ModDiagnostics.counts(7, 0, false).equals("已启用 7 个 · 本地总计 0"), "empty index");
        check(ModDiagnostics.counts(7, 32, true).equals("已启用 7 / 32"), "compact header");
        check(ModDiagnostics.label(null, true, true).equals("正在索引依赖规则…"), "indexing");
        check(ModDiagnostics.label(null, false, false).equals("点击扫描依赖"), "no scan");
        LoadOrderDiag diag = new LoadOrderDiag();
        check(ModDiagnostics.label(diag, false, false).equals("排序健康 ✓"), "clean");
        diag.infoCount = 31;
        check(ModDiagnostics.label(diag, true, false).equals("健康 · 31 ›"), "info");
        diag.warnCount = 42;
        check(ModDiagnostics.label(diag, false, false).equals("42 条强排序提醒 ›"), "warnings first");
        diag.errorCount = 43;
        check(ModDiagnostics.label(diag, true, false).equals("43 错 · 42 警 ›"), "compact");
        check(ModDiagnostics.label(diag, false, true).equals("43 错误 · 42 强提醒 ›"), "refreshing");
        diag.suggestedMoveCount = 6;
        List<String> notes = new ArrayList<>();
        for (int i = 1; i <= 21; i++) notes.add("note:" + i);
        int[] counts = {31, 42, 43};
        for (int level = 0; level < counts.length; level++) {
            for (int i = 1; i <= counts[level]; i++) {
                ModIssue issue = new ModIssue();
                issue.severity = level;
                issue.currentPos = i == 1 ? -1 : i;
                issue.modName = "mod" + level + "-" + i;
                issue.message = "message";
                diag.allIssues.add(issue);
            }
        }
        String detail = ModDiagnostics.details(diag, notes);
        check(detail.contains("预计调整 6 项"), "move count");
        check(detail.contains("• mod2-1 — message") && detail.contains("• #002 mod2-2"), "original positions");
        check(detail.indexOf("mod2-1") < detail.indexOf("mod1-1")
            && detail.indexOf("mod1-1") < detail.indexOf("mod0-1"), "severity order");
        check(detail.contains("mod2-40") && !detail.contains("mod2-41") && detail.contains("…另有 3 条"), "errors");
        check(detail.contains("mod1-40") && !detail.contains("mod1-41") && detail.contains("…另有 2 条"), "warnings");
        check(detail.contains("mod0-30") && !detail.contains("mod0-31") && detail.contains("…另有 1 条"), "info");
        check(detail.endsWith("note:20") && !detail.contains("note:21"), "note cap");
        check(ModDiagnostics.details(null, notes).startsWith("【最近一次"), "notes only");
        check(!ModDiagnostics.details(diag, null).contains("【最近一次"), "issues only");
        System.out.println("PASS ModDiagnosticsTest");
    }
}
