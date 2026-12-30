package com.local.waylith.port;

public class TexturePresentationTest {
    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    public static void main(String[] args) {
        LauncherBackend.DeviceHardwareProfile hw = new LauncherBackend.DeviceHardwareProfile();
        hw.socName = "Unknown SoC";
        hw.gpuName = "?";
        check(TexturePresentation.pipeline(hw, false, true).equals(TexturePresentation.UNKNOWN_GPU), "unknown");
        hw.gpuName = " Adreno 830 ";
        check(TexturePresentation.pipeline(hw, false, true).equals("Adreno 830 · 骁龙模式（防误触已开启 · 原生 BC7）"), "BC7");
        hw.isLegacyAdreno = true;
        check(TexturePresentation.pipeline(hw, false, false).contains("CPU图集"), "old Adreno");
        check(TexturePresentation.pipeline(hw, true, false).contains("ASTC 4×4 · 已临时解锁"), "Dimensity");
        check(AdvancedOptions.astcQualityValue("85").equals("98"), "legacy quality");
        check(AdvancedOptions.astcQualityValue(null).equals("10"), "default quality");
        check(TexturePresentation.scan(null).contains("扫描"), "no scan");
        LauncherBackend.TextureBackupAudit audit = new LauncherBackend.TextureBackupAudit();
        audit.maskMismatchCount = 2;
        audit.ddsConflictCount = 1;
        check(TexturePresentation.audit(audit).endsWith("遮罩错位 2 · DDS冲突 1"), "audit");
        System.out.println("PASS GPU hints, ASTC quality migration and texture warnings");
    }
}
