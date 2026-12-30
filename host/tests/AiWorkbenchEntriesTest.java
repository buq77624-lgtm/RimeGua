package com.local.waylith.port;

import java.util.ArrayList;
import java.util.List;
import com.local.waylith.port.LauncherBackend.EditableTranslationItem;
import com.local.waylith.port.AiWorkbenchEntries.State;

public class AiWorkbenchEntriesTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("unexpected workbench result");
    }

    public static void main(String[] args) {
        int checks = 0;
        for (int size : new int[]{0, 1, 79, 80, 81, 159, 160, 161}) {
            List<EditableTranslationItem> items = new ArrayList<>();
            for (int i = 0; i < size; i++) items.add(new EditableTranslationItem());
            List<EditableTranslationItem> original = new ArrayList<>(items);
            for (int limit : new int[]{80, 160}) for (int flags = 0; flags < 32; flags++) {
                boolean loading = (flags & 1) != 0, failed = (flags & 2) != 0;
                boolean unfiltered = (flags & 4) != 0, include = (flags & 8) != 0;
                String progress = (flags & 16) != 0 ? "第 4 项" : null;
                AiWorkbenchEntries page = new AiWorkbenchEntries(items, limit, loading, progress,
                        failed ? "读取错误" : "", unfiltered, include);
                check(page.title.equals(loading ? "正在检索…" : "匹配词条（"+size+(size >= limit ? "+" : "")+"）"));
                if (loading) {
                    check(page.state == State.LOADING);
                    check(progress == null ? page.detail.startsWith("首次扫描") : page.detail.equals(progress));
                } else if (failed) {
                    check(page.state == State.ERROR && page.detail.equals("读取错误"));
                } else if (size == 0) {
                    check(page.state == State.EMPTY && page.message.startsWith(unfiltered ? "暂未检测" : "当前条件"));
                    check(page.detail.contains("该模组") == include);
                } else {
                    check(page.state == State.RESULTS);
                    if (size > limit) check(page.message.equals("已显示 "+limit+" / "+size+" 条"));
                }
                check(page.offerBuiltIn == (!loading && !failed && size == 0 && include));
                check(page.visible == (loading || failed ? 0 : Math.min(size, limit)));
                check(page.hasMore() == (!loading && !failed && size > limit));
                for (int i = 0; i < page.visible; i++) check(page.itemAt(i) == original.get(i));
                check(original.equals(items));
                checks++;
            }
        }
        System.out.println("PASS " + checks + " workbench result, error, retry, scope and page boundary cases");
    }
}
