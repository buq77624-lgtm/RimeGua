package com.local.waylith.port;

import java.io.File;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;

public final class SaveLibraryTest {
    private static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }

    public static void main(String[] args) throws Exception {
        for (String pane : new String[]{"saves", "versions", "launchers", "unknown", null}) {
            int[] calls = new int[3];
            String actual = VersionLibraryView.compactPane(pane,
                    () -> { calls[0]++; return "versions"; },
                    () -> { calls[1]++; return "saves"; },
                    () -> { calls[2]++; return "launchers"; });
            String expected = "versions".equals(pane) || "launchers".equals(pane) ? pane : "saves";
            require(expected.equals(actual) && calls[0] + calls[1] + calls[2] == 1, "hidden pane built");
        }

        require(VersionLibraryView.direction("saves", "versions") == 1, "forward");
        require(VersionLibraryView.direction("launchers", "saves") == -1, "back");
        require(VersionLibraryView.direction("versions", "versions") == 0, "refresh");
        require(VersionLibraryView.direction(null, "unknown") == 0, "default");
        SaveLibrary.Window window = new SaveLibrary.Window();
        require(window.visible(0) == 0 && window.next(0) == 0, "empty");
        require(window.visible(20) == 20 && window.next(20) == 0, "exact batch");
        require(window.visible(43) == 20 && window.next(43) == 20, "first batch");
        require(window.expand(43) == 40 && window.next(43) == 3, "second batch");
        require(window.expand(43) == 43 && window.next(43) == 0, "partial batch");
        require(window.visible(4) == 4 && window.visible(43) == 43, "refresh");
        require(!SaveLibrary.isSave("") && SaveLibrary.isSave("城.RwS"), "suffix");

        File dir = Files.createTempDirectory("save-index-").toFile();
        try {
            require(SaveLibrary.list(new File(dir, "absent")).isEmpty(), "missing directory");
            String[] names = {"北极.rws", "世界 (导入 120000).RWS", ".save-23.part", "rules.rml", "old.rws.bak"};
            for (int i = 0; i < names.length; i++) {
                File file = new File(dir, names[i]);
                Files.write(file.toPath(), new byte[i+1]);
                require(file.setLastModified(1600000000000L + i * 10000L), "set timestamp");
            }
            require(new File(dir, "folder.rws").mkdir(), "test directory");
            List<LauncherBackend.SaveFileInfo> saves = SaveLibrary.list(dir);
            require(saves.size() == 2 && saves.get(0).name.equals(names[1])
                    && saves.get(1).name.equals(names[0]), "filter and order");
            require(saves.get(0).sizeBytes == 2 && saves.get(1).sizeBytes == 1, "lengths");
            require(!SaveLibrary.isCopy(names[0]) && SaveLibrary.baseName(names[1]).equals("世界 (导入 120000)"), "base");
            for (String name : Arrays.asList(names[1], "X_备份_1.rws", "X_BackUp.rws", "x.orig.rws", "x.old"))
                require(SaveLibrary.isCopy(name), "backup classification");
        } finally {
            for (File f : dir.listFiles()) Files.delete(f.toPath());
            Files.delete(dir.toPath());
        }
        System.out.println("PASS lazy pane selection, save metadata, copy groups, temp filtering");
    }
}
