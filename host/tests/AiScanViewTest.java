package com.local.waylith.port;

public final class AiScanViewTest {
    public static void main(String[] args) {
        for (int size = 0; size <= 1024; size++) {
            if (AiScanView.visibleRows(size, false) != (size > 30 ? 30 : size)
                    || AiScanView.visibleRows(size, true) != size) throw new AssertionError(size);
        }
        LauncherBackend.ModTranslationStatus item = new LauncherBackend.ModTranslationStatus();
        item.missingEntriesCount = 107;
        item.totalSourceEntries = 319;
        if (!"英文 319 · 待补 107".equals(AiScanView.summary(item))) throw new AssertionError();
        System.out.println("PASS 2050 collapsed/expanded row counts and scan summary");
    }
}
