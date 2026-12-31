package com.local.waylith.port;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public final class SaveImporterTest {
    private static void require(boolean ok, String text) {
        if (!ok) throw new AssertionError(text);
    }

    private static byte[] bytes(String s) { return s.getBytes(StandardCharsets.UTF_8); }
    private static InputStream stream(String s) { return new ByteArrayInputStream(bytes(s)); }

    private static byte[] archive(String... pairs) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(raw)) {
            for (int i = 0; i < pairs.length; i += 2) {
                byte[] data = bytes(pairs[i+1]);
                ZipEntry entry = new ZipEntry(pairs[i]);
                CRC32 crc = new CRC32();
                crc.update(data);
                entry.setMethod(ZipEntry.STORED);
                entry.setSize(data.length);
                entry.setCrc(crc.getValue());
                zip.putNextEntry(entry);
                zip.write(data);
                zip.closeEntry();
            }
        }
        return raw.toByteArray();
    }

    private static void file(File dir, String name, String data) throws IOException {
        require(Arrays.equals(bytes(data), Files.readAllBytes(new File(dir, name).toPath())), name);
    }

    public static void main(String[] args) throws Exception {
        File root = Files.createTempDirectory("save-import-").toFile();
        File dir = new File(root, "Saves");
        File cache = new File(root, "cache");
        require(cache.mkdir(), "cache");
        try {
            SaveImporter batch = new SaveImporter(dir, cache, "120000");
            batch.add("世界.rws", () -> stream("old"));
            byte[] zip = archive("nested/世界.rws", "first", "二\\世界.rws", "second",
                    "name.rml", "skip", "../outside.RWS", "inside");
            batch.add("files.ZIP", () -> new ByteArrayInputStream(zip));
            batch.add("世界.rws", () -> stream("third"));
            require(batch.result.importedCount == 5 && batch.result.failedCount == 0, "counts");
            require(batch.result.totalBytes == 25 && new HashSet<>(batch.result.names).size() == 5, "bytes");
            file(dir, "世界.rws", "old");
            file(dir, "世界 (导入 120000).rws", "first");
            file(dir, "世界 (导入 120000)_2.rws", "second");
            file(dir, "世界 (导入 120000)_3.rws", "third");
            file(dir, "outside.RWS", "inside");
            require(!new File(root, "outside.RWS").exists(), "path escape");

            SaveImporter failed = new SaveImporter(dir, cache, "120000");
            failed.add("denied.rws", () -> { throw new SecurityException(); });
            failed.add("empty.rws", () -> stream(""));
            failed.add("null.rws", () -> null);
            failed.add("bad.zip", () -> stream("broken"));
            failed.add("世界.rws", () -> new InputStream() {
                boolean once;
                public int read() throws IOException { throw new IOException(); }
                public int read(byte[] b, int off, int len) throws IOException {
                    if (once) throw new IOException("stream interrupted");
                    once = true;
                    b[off] = 42;
                    return 1;
                }
            });
            failed.add("close.rws", () -> new ByteArrayInputStream(bytes("done")) {
                public void close() throws IOException { throw new IOException("close failed"); }
            });
            require(failed.result.failedCount == 6 && failed.result.importedCount == 0
                    && failed.result.totalBytes == 0 && failed.result.message().contains("权限"), "failure summary");
            require(dir.list().length == 5, "partial file");
            file(dir, "世界.rws", "old");

            SaveImporter mixed = new SaveImporter(dir, cache, "120000");
            byte[] corrupt = archive("bad.rws", "crc-error", "good.rws", "ok");
            corrupt[30 + bytes("bad.rws").length] ^= 1;
            mixed.add("mixed.zip", () -> new ByteArrayInputStream(corrupt));
            require(mixed.result.failedCount == 1 && mixed.result.importedCount == 1
                    && mixed.result.totalBytes == 2 && mixed.result.message().contains("1 项失败"), "crc");
            file(dir, "good.rws", "ok");
            require(dir.list().length == 6 && cache.list().length == 0, "staging cleanup");
            SaveImporter empty = new SaveImporter(dir, cache, "120000");
            empty.add("empty.zip", () -> new ByteArrayInputStream(archive("only.rml", "skip")));
            require(empty.result.message().contains("未找到"), "no saves");
            SaveImporter formats = new SaveImporter(dir, cache, "120000");
            for (String name : new String[]{"order.RML", "scenario.rsc", "webpage.html", "save.rws.part", ""})
                formats.add(name, () -> { throw new AssertionError("unexpected read"); });
            require(formats.result.failedCount == 5 && formats.result.message().contains(".rws"), "wrong type");
            formats.add("extensionless", () -> stream("compat"));
            file(dir, "extensionless.rws", "compat");
            SaveImporter batch2 = new SaveImporter(dir, cache, "120000");
            batch2.add("世界.rws", () -> stream("fourth"));
            file(dir, "世界 (导入 120000)_4.rws", "fourth");
            file(dir, "世界 (导入 120000)_3.rws", "third");
            SaveImporter blocked = new SaveImporter(new File(dir, "good.rws"), cache, "120000");
            blocked.add("x.rws", () -> stream("x"));
            require(blocked.result.failedCount == 1, "blocked target");
            file(dir, "good.rws", "ok");
        } finally {
            for (File folder : new File[]{dir, cache}) {
                if (!folder.isDirectory()) continue;
                for (File f : folder.listFiles()) Files.delete(f.toPath());
                Files.delete(folder.toPath());
            }
            Files.delete(root.toPath());
        }
        System.out.println("PASS save formats, duplicates, ZIP names/CRC, stream interruption, denied access, cleanup, partial success");
    }
}
