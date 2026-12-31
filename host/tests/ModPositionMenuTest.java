package com.local.waylith.port;

import java.util.*;
import com.local.waylith.port.LauncherBackend.ModIssue;

public final class ModPositionMenuTest {
    private static ModIssue issue(int pos, int severity) {
        ModIssue i = new ModIssue();
        i.suggestedPos = pos;
        i.severity = severity;
        return i;
    }

    public static void main(String[] args) {
        int cases = 0;
        for (int slot = 0; slot < 20; slot++) for (int gap = 0; gap <= 20; gap++)
        for (boolean core : new boolean[]{true,false}) for (boolean suggest : new boolean[]{true,false}) {
            int[] size = {20};
            List<ModIssue> issues = suggest ? Arrays.asList(issue(21,1), issue(23,1),
                    issue(slot+1,2), issue(0,2), issue(4,0)) : null;
            List<Integer> actual = new ArrayList<>(), expected = new ArrayList<>();
            final int after = gap;
            ModPositionMenu m = new ModPositionMenu(slot, core, issues, () -> size[0], () -> after,
                    actual::add, () -> actual.add(101), () -> actual.add(102));
            if (!actual.isEmpty()) throw new AssertionError("early dispatch");
            size[0] = 25;
            for (int i=-1; i<=9; i++) m.pick(i);
            if (suggest) expected.add(22);
            Collections.addAll(expected, 0, gap > slot ? gap-1 : gap, 24, slot-10, slot+10, 101);
            if (!core) expected.add(102);
            if (!actual.equals(expected)) throw new AssertionError(actual.toString());
            cases++;
        }
        System.out.println("PASS slot menu, core guard, dynamic size, DLC gap and suggestions: " + cases);
    }
}
