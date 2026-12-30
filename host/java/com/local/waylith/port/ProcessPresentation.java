package com.local.waylith.port;

import java.util.List;
import java.util.Locale;
import com.local.waylith.port.LauncherBackend.ProcessStatusInfo;

/** Formats an existing process sample. Never queries or controls a live process. */
final class ProcessPresentation {
    private ProcessPresentation() {}

    enum Controls { GAME, CACHE, STOP, IDLE }

    static String summary(List<ProcessStatusInfo> processes, long availableMb) {
        long totalKb = 0L;
        for (ProcessStatusInfo process : processes) {
            if (process.running) totalKb += process.pssKb;
        }
        return "进程总内存 " + (totalKb / 1024L) + " MB · 系统可用 "
                + String.format(Locale.US, "%.1f GB", availableMb / 1024.0);
    }

    static String subtitle(ProcessStatusInfo process) {
        return process.running
                ? "PID " + process.pid + " · 实占 " + Math.max(1L, process.pssKb / 1024L) + " MB"
                : "未运行（按需隔离拉起）";
    }

    static Controls controls(ProcessStatusInfo process) {
        if ("".equals(process.suffix) && process.running) return Controls.GAME;
        if (":launcher".equals(process.suffix)) return Controls.CACHE;
        if (process.running && process.killable) return Controls.STOP;
        return Controls.IDLE;
    }
}
