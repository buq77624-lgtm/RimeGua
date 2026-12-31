package com.local.waylith.port;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** One background import batch. Each completed save is published independently, never over an older one. */
final class SaveImporter {
    interface Source {
        InputStream open() throws IOException;
    }

    static final class Result {
        int importedCount;
        long totalBytes;
        int failedCount;
        String firstError;
        final List<String> names = new ArrayList<>();

        String message() {
            if (importedCount == 0)
                return failedCount == 0 ? "未找到有效的 .rws 存档文件" : "导入失败 · " + firstError;
            return "已导入 " + importedCount + " 份存档（" + LauncherBackend.formatBytes(totalBytes) + "）"
                    + (failedCount == 0 ? "" : " · " + failedCount + " 项失败");
        }

        void fail(String reason) {
            if (failedCount++ == 0) firstError = reason;
        }

        void failed(Exception error) {
            if (error instanceof SecurityException) fail("读取权限已失效，请重新选择文件");
            else if (error instanceof java.util.zip.ZipException) fail("压缩包损坏或格式不受支持");
            else if (error instanceof FileAlreadyExistsException) fail("同名存档过多，请改名后重试");
            else fail("请检查文件是否完整、可读，以及剩余空间");
        }
    }

    final Result result = new Result();
    private final File directory;
    private final File cache;
    private final String stamp;
    private final byte[] buffer = new byte[32768];

    SaveImporter(File directory, File cache, String stamp) {
        this.directory = directory;
        this.cache = cache;
        this.stamp = stamp;
    }

    void add(String name, Source source) {
        try {
            if (!directory.isDirectory() && !directory.mkdirs() && !directory.isDirectory())
                throw new IOException("无法创建存档目录");
            String leaf = LauncherBackend.sanitizeName(name);
            if (leaf.toLowerCase(Locale.US).endsWith(".zip")) {
                addArchive(source);
            } else if (SaveLibrary.isSave(leaf)) {
                addSave(leaf, source, null);
            } else if (!leaf.isEmpty() && leaf.indexOf('.') < 0) {
                // Some document providers omit the extension. Never relabel a .rml or another known file type.
                addSave(leaf + ".rws", source, null);
            } else {
                result.fail("请选择 .rws 存档或 .zip 存档包");
            }
        } catch (IOException | RuntimeException e) {
            result.failed(e);
        }
    }

    private void addArchive(Source source) throws IOException {
        File temp = File.createTempFile("import_save_", ".zip", cache);
        try {
            try (InputStream in = source.open(); FileOutputStream out = new FileOutputStream(temp)) {
                copy(in, out, null);
            }
            try (ZipFile archive = new ZipFile(temp, ZipNames.RAW)) {
                Enumeration<? extends ZipEntry> entries = archive.entries();
                while (entries.hasMoreElements()) {
                    ZipEntry entry = entries.nextElement();
                    if (entry.isDirectory()) continue;
                    String path = ZipNames.decode(entry.getName()).replace('\\', '/');
                    if (!SaveLibrary.isSave(path)) continue;
                    String leaf = LauncherBackend.sanitizeName(path.substring(path.lastIndexOf('/') + 1));
                    try {
                        addSave(leaf, () -> archive.getInputStream(entry), entry);
                    } catch (IOException | RuntimeException e) {
                        result.failed(e);
                    }
                }
            }
        } finally {
            temp.delete();
        }
    }

    private void addSave(String leaf, Source source, ZipEntry entry) throws IOException {
        File pending = File.createTempFile(".import-", ".part", directory);
        try {
            long bytes;
            try (InputStream in = source.open(); FileOutputStream out = new FileOutputStream(pending)) {
                bytes = copy(in, out, entry);
                out.getFD().sync();
            }
            if (bytes == 0 || pending.length() != bytes) throw new IOException("存档为空或写入不完整");
            File file = publish(pending, leaf, stamp);
            result.totalBytes += bytes;
            result.importedCount++;
            result.names.add(file.getName());
        } finally {
            if (pending.exists()) pending.delete();
        }
    }

    private long copy(InputStream in, FileOutputStream out, ZipEntry entry) throws IOException {
        if (in == null) throw new IOException("无法打开文件");
        CRC32 crc = entry == null ? null : new CRC32();
        long bytes = 0;
        int n;
        while ((n = in.read(buffer)) != -1) {
            if (n == 0) throw new IOException("读取中断");
            if (entry != null && bytes + n > entry.getSize())
                throw new java.util.zip.ZipException("长度不符");
            out.write(buffer, 0, n);
            if (crc != null) crc.update(buffer, 0, n);
            bytes += n;
        }
        if (entry != null && (bytes != entry.getSize() || crc.getValue() != entry.getCrc()))
            throw new java.util.zip.ZipException("存档校验失败");
        return bytes;
    }

    // Serialize only the final move within this process. Never request REPLACE_EXISTING.
    private static synchronized File publish(File pending, String leaf, String stamp) throws IOException {
        String prefix = SaveLibrary.baseName(leaf) + " (导入 " + stamp + ")";
        for (int i = 0; i < 1000; i++) {
            String name = i == 0 ? leaf : prefix + (i == 1 ? "" : "_" + i) + ".rws";
            File target = new File(pending.getParentFile(), name);
            try {
                Files.move(pending.toPath(), target.toPath());
                return target;
            } catch (FileAlreadyExistsException occupied) {
                // The timestamp is shared by all entries in the batch, so keep looking.
            }
        }
        throw new FileAlreadyExistsException(leaf);
    }
}
