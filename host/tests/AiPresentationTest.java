package com.local.waylith.port;

public class AiPresentationTest {
    private static void expect(String expected, String actual) {
        if (!expected.equals(actual)) throw new AssertionError(actual);
    }

    public static void main(String[] args) {
        expect("检索失败：XML", AiModPicker.status("XML", true, "1/8", "", 0, 80, true, null));
        expect("正在检索… · 1/8", AiModPicker.status(null, true, "1/8", "", 0, 80, true, ""));
        expect("已找到 0 条 · 跨模组 · 仅 AI 补充",
            AiModPicker.status("", false, "", null, 0, 80, true, null));
        expect("已找到 80+ 条 · 当前模组 · 含内置中文 · 关键词：任务",
            AiModPicker.status("", false, "", "demo", 80, 80, false, "任务"));
        System.out.println("PASS AI search error, progress, scope and pagination");
    }
}
