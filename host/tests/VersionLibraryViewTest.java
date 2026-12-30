package com.local.waylith.port;

import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

public final class VersionLibraryViewTest {
    public static void main(String[] args) {
        LauncherBackend.GameVersionInfo ver = new LauncherBackend.GameVersionInfo();
        ver.name = "1.7";
        ver.dlcs = "Core";
        for (String pack : new String[]{null, "", "模组方案"}) {
            ver.boundModpack = pack;
            String expected = pack == null || pack.isEmpty() ? "未绑定" : pack;
            if (!VersionLibraryView.versionSummary(ver).equals("方案：" + expected + " · DLC：Core"))
                throw new AssertionError("binding");
        }
        for (boolean isolated : new boolean[]{false, true}) {
            ver.isolatedMods = isolated;
            String message = VersionLibraryView.versionDeleteMessage(ver);
            if (message.contains("独立模组") != isolated || !message.endsWith("存档不受影响。"))
                throw new AssertionError("deletion warning");
        }
        LauncherBackend.SaveFileInfo save = new LauncherBackend.SaveFileInfo();
        save.sizeBytes = 1536;
        SimpleDateFormat date = new SimpleDateFormat("MM/dd HH:mm", Locale.US);
        date.setTimeZone(TimeZone.getTimeZone("UTC"));
        if (!"1.5 KB · 01/01 00:00 · 核对并读档 ›".equals(VersionLibraryView.saveSummary(save, date)))
            throw new AssertionError("save");
        if (!"游戏存档（2 份 · 4.00 GB）".equals(VersionLibraryView.savesTitle(2, 4294967296L)))
            throw new AssertionError("large library");
        System.out.println("PASS library labels, isolation warning, UTC timestamp and large save totals");
    }
}
