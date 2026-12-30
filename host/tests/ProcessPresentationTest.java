package com.local.waylith.port;

import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import com.local.waylith.port.LauncherBackend.ProcessStatusInfo;
import com.local.waylith.port.ProcessPresentation.Controls;

public final class ProcessPresentationTest {
    private static ProcessStatusInfo process(String suffix, boolean running, boolean killable, long pss) {
        ProcessStatusInfo p = new ProcessStatusInfo();
        p.suffix = suffix;
        p.running = running;
        p.killable = killable;
        p.pid = 244;
        p.pssKb = pss;
        return p;
    }

    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("unexpected process presentation");
    }

    public static void main(String[] args) {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.GERMANY);
            check(ProcessPresentation.summary(Collections.emptyList(), 0).equals("进程总内存 0 MB · 系统可用 0.0 GB"));
            ProcessStatusInfo a = process("", true, false, 1023);
            ProcessStatusInfo b = process(":launcher", true, false, 1025);
            ProcessStatusInfo c = process(":workshop", false, true, 8000000);
            check(ProcessPresentation.summary(Arrays.asList(a,b,c), 1536).equals("进程总内存 2 MB · 系统可用 1.5 GB"));
            check(ProcessPresentation.subtitle(a).equals("PID 244 · 实占 1 MB"));
            check(ProcessPresentation.subtitle(c).equals("未运行（按需隔离拉起）"));
            a.pssKb = 4294967296L;
            check(ProcessPresentation.summary(Arrays.asList(a,b,c), 3072).equals("进程总内存 4194305 MB · 系统可用 3.0 GB"));
            String[] names = {"", ":launcher", ":workshop", ":other", null};
            Controls idle = Controls.IDLE, cache = Controls.CACHE, stop = Controls.STOP;
            Controls[][] expected = {
                {idle, idle, Controls.GAME, Controls.GAME},
                {cache, cache, cache, cache},
                {idle, idle, idle, stop}, {idle, idle, idle, stop}, {idle, idle, idle, stop}
            };
            for (int i = 0; i < names.length; i++) for (int flags = 0; flags < 4; flags++) {
                ProcessStatusInfo p = process(names[i], flags >= 2, flags % 2 == 1, 0);
                check(ProcessPresentation.controls(p) == expected[i][flags]);
                check(p.suffix == names[i] && p.pssKb == 0 && p.running == (flags >= 2) && p.killable == (flags % 2 == 1));
            }
        } finally {
            Locale.setDefault(original);
        }
        System.out.println("PASS process PSS units, locale and 20 control combinations");
    }
}
