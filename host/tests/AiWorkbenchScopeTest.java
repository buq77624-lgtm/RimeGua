package com.local.waylith.port;

import com.local.waylith.port.LauncherBackend.ModMeta;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class AiWorkbenchScopeTest {
    private static ModMeta mod(String id, String name) {
        ModMeta mod = new ModMeta();
        mod.packageId = id;
        mod.name = name;
        return mod;
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("unexpected workbench scope");
    }

    public static void main(String[] args) {
        List<ModMeta> mods = Arrays.asList(mod(null, "unset"), mod("Rim.A", "第一个"),
                mod("rim.a", "duplicate"), mod("Rim.B", "第二个"));
        for (boolean only : new boolean[]{true, false}) {
            AiWorkbenchScope scope = new AiWorkbenchScope(mods, "rIm.A", only);
            check(scope.selected && scope.label.equals("第一个") && scope.aiOnly == only);
            check(scope.sourceLabel().contains("模组自带") == !only);
            check(new AiWorkbenchScope(mods, "rim.b", only).label.equals("第二个"));
            for (String id : new String[]{"", "missing", " rim.A", null}) {
                scope = new AiWorkbenchScope(mods, id, only);
                check(!scope.selected && scope.label.contains("共 4 个"));
            }
        }
        check(new AiWorkbenchScope(Collections.emptyList(), "", true).label.contains("共 0 个"));
        check(AiWorkbenchScope.glossaryHint(0).contains("暂未设置"));
        check(AiWorkbenchScope.glossaryHint(7).contains("已启用 7 条"));
        check(mods.get(1).packageId.equals("Rim.A"));
        System.out.println("PASS missing and duplicate mod ids, case, source scope and glossary");
    }
}
