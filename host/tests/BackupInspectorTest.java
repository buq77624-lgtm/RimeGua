package com.local.waylith.port;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import com.local.waylith.port.BackupInspectorView.Archives;
import com.local.waylith.port.LauncherBackend.ExportedZipInfo;

public final class BackupInspectorTest {
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Sample extends File {
        int reads;
        Sample(int index) { super("folder" + index, "same.zip"); }
        @Override public long length() { reads++; return 1L << 30; }
        @Override public long lastModified() { return 0; }
    }

    public static void main(String[] args) {
        SimpleDateFormat dates = new SimpleDateFormat("MM/dd HH:mm", Locale.US);
        dates.setTimeZone(TimeZone.getTimeZone("UTC"));
        check(Archives.backups(Collections.emptyList()).rows.isEmpty(), "empty directory");
        check(Archives.exports(Collections.emptyList()).bytes == 0, "empty exports");
        List<File> backups = new ArrayList<>();
        List<ExportedZipInfo> exports = new ArrayList<>();
        for (int i = 0; i < 17; i++) {
            backups.add(new Sample(i));
            ExportedZipInfo info = new ExportedZipInfo();
            info.name = "same.zip";
            info.locationLabel = "source" + i;
            info.sizeBytes = i == 16 ? -1 : 1024;
            exports.add(info);
        }
        Archives local = Archives.backups(backups);
        Archives shared = Archives.exports(exports);
        check(local.backup && !shared.backup, "source type");
        check(local.rows.size() == 16 && shared.rows.size() == 16, "preview cap");
        check(local.count == 17 && local.bytes == (17L << 30), "include hidden files");
        check(shared.count == 17 && shared.bytes == 16384, "negative size excluded from total");
        for (int i = 0; i < 16; i++) {
            check(local.rows.get(i).localFile == backups.get(i), "same name different file");
            check(((Sample) backups.get(i)).reads == 1, "no duplicate size lookup");
            check(shared.rows.get(i) == exports.get(i), "retain export identity");
        }
        check(local.metadata(local.rows.get(0), dates).equals("1.00 GB · 01/01 00:00"), "backup time");
        check(shared.metadata(shared.rows.get(1), dates).equals("1.0 KB · source1"), "unknown export time");
        exports.get(1).lastModified = 60000;
        check(shared.metadata(shared.rows.get(1), dates).equals("1.0 KB · 01/01 00:01 · source1"), "export time");
        System.out.println("PASS backup totals, file identity, preview cap, metadata");
    }
}
