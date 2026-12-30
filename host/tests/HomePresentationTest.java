package com.local.waylith.port;

public class HomePresentationTest {
    private static void check(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(actual);
    }

    public static void main(String[] args) {
        check("未导入", HomeViews.shortVersion(null));
        check("1.7.5041", HomeViews.shortVersion("1.7.5041 rev893"));
        check("省内存防杀：GC7 · Gen0 32M · 堆顶4G · 冷贴图10分",
            HomeViews.profileNote("lowmem", "7", "0x2000000", "4G", "10"));
        check("均衡（推荐）：开 PGO · GC5 · Gen0 24M · 堆不限 · 冷贴图关",
            HomeViews.profileNote("balanced", "5", "0X1800000", "不限", "0"));
        check("极速开局：关 PGO · GC0 · Gen0 64M · 堆4G · 冷贴图4分",
            HomeViews.profileNote("fast", "0", "0x4000000", "4G", "4"));
        check("默认极简", ThemeLabels.styleLabel("other", false));
        check("夏莱 · 普拉娜", ThemeLabels.styleLabel("ba", true));
        check("夏莱 · 阿罗娜", ThemeLabels.styleLabel("ba", false));
        check("双子星", ThemeLabels.styleLabel("gemini", false));
        System.out.println("PASS home labels, profiles, version and theme");
    }
}
