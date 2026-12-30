package com.local.waylith.port;

public final class LogReportViewTest {
    public static void main(String[] args) {
        LauncherBackend.LogErrorDigest digest = new LauncherBackend.LogErrorDigest();
        LauncherBackend.LogErrorGroup group = new LauncherBackend.LogErrorGroup();
        group.sourceFile = "example";
        group.count = 3;
        group.sampleTrace = "message\nframe";
        String first = "来源日志：example\n触发次数：3 次\n";
        String last = "\n【异常详情与堆栈】\nmessage\nframe";
        if (!(first + last).equals(LogReportView.trace(group))) throw new AssertionError("plain");
        group.suspectedMod = "Sample";
        group.suspectedPkgId = "sample.id";
        if (!(first+"本地疑似模组：Sample (sample.id)\n"+last).equals(LogReportView.trace(group)))
            throw new AssertionError("mod");
        for (int i = 0; i <= 64; i++) {
            if (LogReportView.visibleRows(digest) != (i <= 24 ? i : 24)) throw new AssertionError(i);
            digest.groups.add(group);
        }
        System.out.println("PASS report stack text with and without mod, 65 list sizes");
    }
}
