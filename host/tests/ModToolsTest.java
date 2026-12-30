package com.local.waylith.port;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import com.local.waylith.port.LauncherBackend.DashboardStats;
import com.local.waylith.port.LauncherBackend.DuplicateCopy;
import com.local.waylith.port.LauncherBackend.DuplicateGroup;
import com.local.waylith.port.LauncherBackend.ModpackInfo;
import com.local.waylith.port.LauncherBackend.OrderSnapshotInfo;
import com.local.waylith.port.ModOrderDialogs.Destination;
import com.local.waylith.port.ModToolsPresentation.DuplicateSummary;

public final class ModToolsTest {
    private static int assertions;

    private static void expect(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("expected " + expected + " but got " + actual);
        assertions++;
    }

    private static void status() {
        expect("已启用 5 个", ModToolsPresentation.counts(5, -1));
        expect("已启用 0 个 · 本地 0", ModToolsPresentation.counts(0, 0));
        DashboardStats stats = new DashboardStats();
        stats.activeModCount = 52;
        stats.installedModCount = 349;
        stats.shaderCacheBytes = 1024;
        stats.vkPipelineBytes = 512;
        expect("本地 349 个 · 已启用 52 · 着色器 1.5 KB", ModToolsPresentation.prepStatus("", stats));
        expect("预检完成", ModToolsPresentation.prepStatus("预检完成", stats));
        expect("安装", ModToolsPresentation.tpsAction("2.0", "未安装"));
        expect("安装", ModToolsPresentation.tpsAction("2.0", "未识别"));
        expect("重装", ModToolsPresentation.tpsAction("2.0", "2.0"));
        expect("更新", ModToolsPresentation.tpsAction("2.0", "1.9"));
        RimArchoRules.RulesBundle rules = new RimArchoRules.RulesBundle();
        rules.communityPkgCount = 200;
        rules.observedHarmlessCount = 2;
        rules.observedHarmfulCount = 3;
        expect("社区规则 200 项 · 日志语料库 5 条（内置最新）", ModToolsPresentation.rulesInfo(rules));
        rules.communityFromUserCache = true;
        expect("社区规则 200 项 · 日志语料库 5 条（已联网更新）", ModToolsPresentation.rulesInfo(rules));
    }

    private static void packsAndDuplicates() {
        SimpleDateFormat dates = new SimpleDateFormat("MM/dd HH:mm", Locale.US);
        dates.setTimeZone(TimeZone.getTimeZone("UTC"));
        ModpackInfo pack = new ModpackInfo();
        pack.modCount = 525;
        expect("525 个模组 · 01/01 00:00", ModToolsPresentation.packInfo(pack, dates));
        pack.isRml = true;
        expect("525 个模组 · 01/01 00:00 · 游戏 ModLists", ModToolsPresentation.packInfo(pack, dates));
        DuplicateCopy old = new DuplicateCopy();
        old.sizeBytes = 1024;
        expect("1.0 KB · 01/01 00:00 · 旧版", ModToolsPresentation.copyInfo(old, dates));
        old.has17 = true;
        expect("1.0 KB · 01/01 00:00 · 1.7", ModToolsPresentation.copyInfo(old, dates));

        List<DuplicateGroup> groups = new ArrayList<>();
        expect(0, new DuplicateSummary(groups).visibleGroups);
        for (int i = 0; i < 26; i++) {
            DuplicateGroup group = new DuplicateGroup();
            DuplicateCopy keep = new DuplicateCopy();
            keep.keepRecommended = true;
            keep.sizeBytes = 500;
            DuplicateCopy extra = new DuplicateCopy();
            extra.sizeBytes = 1L << 30;
            group.copies.add(keep);
            group.copies.add(extra);
            groups.add(group);
        }
        groups.get(25).copies.add(old);
        DuplicateSummary summary = new DuplicateSummary(groups);
        expect(25, summary.visibleGroups);
        expect(27, summary.redundantCount);
        expect((26L << 30) + 1024L, summary.redundantBytes);
        expect(26, groups.size());
        expect(true, groups.get(0).copies.get(0).keepRecommended);
        expect(old, groups.get(25).copies.get(2));
    }

    private static void orderDialogs() {
        expect(Collections.emptyList(), ModOrderDialogs.snapshotLabels(Collections.emptyList()));
        OrderSnapshotInfo first = new OrderSnapshotInfo();
        first.title = "开局";
        first.modCount = 525;
        OrderSnapshotInfo second = new OrderSnapshotInfo();
        second.title = "开局";
        expect(Arrays.asList("开局（525 模组）", "开局（0 模组）"),
                ModOrderDialogs.snapshotLabels(Arrays.asList(first, second)));
        expect("观察站", ModOrderDialogs.defaultName("  观察站 ", new Date(0)));
        expect(true, ModOrderDialogs.defaultName(null, new Date(0)).matches("Port17_[0-9]{4}_[0-9]{4}"));
        expect("观察站", ModOrderDialogs.exportName("   ", "观察站"));
        expect("测试_一_二", ModOrderDialogs.exportName(" 测试/一:二 ", "观察站"));
        expect(Arrays.asList(Destination.GAME, Destination.DOWNLOADS, Destination.DOCUMENT),
                Arrays.asList(Destination.values()));
        expect(true, Destination.GAME.label.contains("ModLists"));
        expect(true, Destination.DOWNLOADS.label.contains("下载/Port17/"));
        expect(true, Destination.DOCUMENT.label.contains("系统文件选择器"));
    }

    public static void main(String[] args) {
        status();
        packsAndDuplicates();
        orderDialogs();
        System.out.println("PASS mod tools and dialogs, " + assertions + " checks");
    }
}
