package com.local.waylith.port;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Formats GPU and texture summaries without reading device settings or changing files. */
final class TexturePresentation {
    private TexturePresentation() {}

    static final String UNKNOWN_GPU = "首次进游戏后自动识别 GPU（Adreno 用原生 BC7，Mali 用 ASTC）";

    static String pipeline(LauncherBackend.DeviceHardwareProfile hw, boolean dimMode, boolean guardOn) {
        String guardTxt = guardOn ? "防误触已开启" : "已临时解锁";
        String gpu = hw.gpuName != null ? hw.gpuName.trim() : "";
        String chipName = (!gpu.isEmpty() && !"?".equals(gpu)) ? gpu : hw.socName;
        if (dimMode)
        {
            return chipName + " · 天玑模式（ASTC 4×4 · " + guardTxt + "）";
        }
        if (hw.isAdreno || hw.isSnapdragonOrAdreno || (!gpu.isEmpty() && gpu.toLowerCase(Locale.US).contains("adreno")))
        {
            String extra = hw.isLegacyAdreno ? " · Adreno <800 CPU图集护航" : " · 原生 BC7";
            return chipName + " · 骁龙模式（" + guardTxt + extra + "）";
        }
        if (chipName != null && !chipName.isEmpty() && !"Unknown SoC".equals(chipName))
        {
            return chipName + " · 骁龙模式（" + guardTxt + "）";
        }
        return UNKNOWN_GPU;
    }

    static String audit(LauncherBackend.TextureBackupAudit audit) {
        List<String> parts = new ArrayList<String>();
        if (audit.maskMismatchCount > 0) parts.add("遮罩错位 " + audit.maskMismatchCount);
        if (audit.nonMod4Count > 0) parts.add("非4倍对齐 " + audit.nonMod4Count);
        if (audit.ddsConflictCount > 0) parts.add("DDS冲突 " + audit.ddsConflictCount);
        if (audit.unsafePathOrAspectCount > 0) parts.add("非贴图/UI误压 " + audit.unsafePathOrAspectCount);
        if (audit.unchangedBackupCount > 0) parts.add("冗余备份 " + audit.unchangedBackupCount);
        StringBuilder sb = new StringBuilder("检出旧版遗留问题（备份共 " + audit.totalBackedUp + " 张）：");
        for (int pi = 0; pi < parts.size(); pi++)
        {
            if (pi > 0) sb.append(" · ");
            sb.append(parts.get(pi));
        }
        return sb.toString();
    }

    static String scan(LauncherBackend.TextureScanResult scan) {
        return scan == null
            ? "点击扫描安全排查超限贴图"
            : ("可安全压缩 " + scan.oversizedCount + " 张（同步遮罩 " + scan.pairedMaskCount
                + " · 预计省显存 " + LauncherBackend.formatBytes(scan.estimatedVramSavedBytes)
                + " · 跳过DDS " + scan.skippedDdsCount + "/不安全 " + scan.skippedUnsafeCount + "）");
    }
}
