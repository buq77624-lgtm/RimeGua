package com.local.waylith.port;

public final class ModInspectorViewTest {
    public static void main(String[] args) {
        LauncherBackend.ModInspectItem mod = new LauncherBackend.ModInspectItem();
        mod.folderName = "Demo";
        String bare = "PackageId：未声明\n目录名称：Demo\n存放路径：…/Mods/Demo";
        if (!bare.equals(ModInspectorView.metadata(mod, null, "…/Mods/Demo"))) throw new AssertionError("empty");
        mod.packageId = "a.b";
        mod.author = "测试";
        mod.supportedVersions = "1.7";
        for (int mask = 0; mask < 32; mask++) {
            LauncherBackend.ModDetailInfo detail = new LauncherBackend.ModDetailInfo();
            if ((mask & 1) != 0) { detail.dependencies.add("A"); detail.dependencies.add("B"); }
            if ((mask & 2) != 0) { detail.loadAfter.add("C"); detail.loadAfter.add("D"); }
            if ((mask & 4) != 0) detail.loadBefore.add("E");
            if ((mask & 8) != 0) detail.incompatibleWith.add("F");
            if ((mask & 16) != 0) detail.description = "第一行\n第二行";
            String text = ModInspectorView.metadata(mod, detail, "path");
            if (!text.startsWith("PackageId：a.b\n目录名称：Demo\n作者：测试\n支持版本：1.7\n存放路径：path"))
                throw new AssertionError("header");
            String[] fields = {"• A\n• B", "C、D", "loadBefore】\nE", "incompatibleWith】\nF", "第一行\n第二行"};
            for (int i = 0; i < fields.length; i++)
                if (text.contains(fields[i]) != ((mask & (1 << i)) != 0)) throw new AssertionError("field " + i);
        }
        System.out.println("PASS 32 dependency, ordering, conflict and description combinations plus absent details");
    }
}
