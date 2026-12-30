package com.local.waylith.port;

import java.util.Arrays;

public final class FileToolbarTest {
    public static void main(String[] args) {
        for (boolean phone : new boolean[]{true, false}) {
            String[] modes = FileToolbar.modes();
            String[] labels = FileToolbar.labels(phone);
            if (!Arrays.equals(modes, new String[]{"browse", "backups", "tex", "quick"}))
                throw new AssertionError("mode order");
            if (!String.join("/", labels).equals(phone ? "文件/备份/贴图/快捷" : "文件浏览/备份查看/贴图优化/快捷查看"))
                throw new AssertionError("labels");
            modes[1] = labels[1] = "edited";
            if (FileToolbar.labels(phone)[1].equals("edited") || !FileToolbar.modes()[1].equals("backups"))
                throw new AssertionError("shared array");
        }
        System.out.println("PASS file selector modes, layout labels and independent arrays");
    }
}
