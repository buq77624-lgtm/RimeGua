package com.local.waylith.port;

public final class LauncherCopiesViewTest {
    public static void main(String[] args) {
        for (String version : new String[]{null, "", "1.0.20"}) {
            String label = LauncherCopiesView.title("RimeGua", version);
            String expected = version == null || version.isEmpty() ? "RimeGua" : "RimeGua  v1.0.20";
            if (!expected.equals(label)) throw new AssertionError("version");
        }
        LauncherScan.Copy item = new LauncherScan.Copy();
        item.pkg = "example";
        item.size = 2097152L;
        for (int flags = 0; flags < 16; flags++) {
            item.self = (flags & 1) != 0;
            item.installed = (flags & 2) != 0;
            item.isFile = (flags & 4) != 0;
            item.where = (flags & 8) != 0 ? "目录" : null;
            String expected = "example" + (item.isFile ? " · 2.0 MB" : "")
                    + (item.where != null ? " · 目录" : "");
            if (!expected.equals(LauncherCopiesView.description(item))) throw new AssertionError(flags);
        }
        System.out.println("PASS version title, package identity, size and optional source");
    }
}
