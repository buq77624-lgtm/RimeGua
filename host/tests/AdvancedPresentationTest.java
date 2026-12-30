package com.local.waylith.port;

import java.util.Arrays;
import static com.local.waylith.port.AdvancedOptions.*;

public class AdvancedPresentationTest {
    private static void check(boolean ok, String name) {
        if (!ok) throw new AssertionError(name);
    }

    private static void verify(AdvancedOptions option, String... expected) {
        check(Arrays.equals(expected, option.values()), option.title);
        check(expected.length == option.labels().length, option.title);
        for (String value : expected) check(value.equals(option.valueOr(value, "?")), option.title);
        check("?".equals(option.valueOr(null, "?")), option.title);
        check("?".equals(option.valueOr("unknown", "?")), option.title);
        option.values()[0] = "changed";
        check(expected[0].equals(option.values()[0]), option.title);
    }

    public static void main(String[] args) {
        verify(FRAME_RATE, "30", "60", "90", "120", "144", "165");
        verify(SCHEDULE, "0", "1", "2");
        verify(gcConserve(false, false), "0", "5", "7", "9");
        verify(gen0(true, false), "0x1800000", "0x2000000", "0x4000000");
        verify(PIPELINE_CACHE, "auto", "0", "1");
        verify(BARRIERS, "auto", "1", "0");
        verify(CPU_PRESET, "0", "1", "2");
        check(cpuPreset(false, true, 16).equals("0"), "no pin overrides hints");
        check(cpuPreset(true, false, 0).equals("1"), "pin only");
        check(cpuPreset(true, false, -1).equals("1"), "inactive hint");
        check(cpuPreset(true, true, -1).equals("2"), "automatic hint");
        check(cpuPreset(true, false, 16).equals("2"), "legacy fixed hint");
        verify(DEPTH, "auto", "1", "0");
        verify(ASTC_QUALITY, "0", "10", "60", "98");
        verify(VRAM, "auto", "4096", "6144", "8192", "0");
        check(!isRelaxedBudget("auto") && !isRelaxedBudget("4096"), "standard budget");
        check(vramWarningTitle("auto").equals(vramWarningTitle("4096")), "standard notice");
        check(vramWarningTitle("6144").contains("6 GB"), "6 GB notice");
        check(vramWarningTitle("8192").contains("8 GB"), "8 GB notice");
        check(isRelaxedBudget("0") && vramWarningTitle("0").contains("不限"), "unlimited notice");
        check(vramWarningTitle(VRAM.valueOr("bad", "auto")).equals(vramWarningTitle("auto")), "budget fallback");
        verify(gizmoRows(true), "1", "2", "3", "0");
        check(gizmoScale(true).subtitle.contains("暂不生效"), "compat on");
        check(!gizmoScale(false).subtitle.contains("暂不生效"), "compat off");
        check(heap("4G").subtitle.contains("4G"), "heap label");
        System.out.println("PASS advanced choices, guard order, compatibility messages and fallback");
    }
}
