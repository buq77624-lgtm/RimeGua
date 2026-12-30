package com.local.waylith.port;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.OpenableColumns;

import java.io.*;
import java.nio.file.Files;
import java.util.concurrent.CancellationException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Both pickers stream to the same disposable directory. Never copy directly over a live game. */
final class GameImportSource {
    private final Context context;
    private final ContentResolver resolver;
    private final AtomicBoolean cancel;
    private final LauncherBackend.ProgressCallback progress;
    private final byte[] buffer = new byte[65536];
    private long totalZipBytes, compressedBytes, writtenBytes, lastReport;
    private int fileCount;

    GameImportSource(Context context, AtomicBoolean cancel, LauncherBackend.ProgressCallback progress) {
        this.context = context;
        resolver = context.getContentResolver();
        this.cancel = cancel;
        this.progress = progress;
    }

    private void checkCancelled() {
        if (cancel.get()) throw new CancellationException("已取消导入");
    }

    File unpack(Uri uri, boolean folder) throws IOException {
        File ext = LauncherBackend.extDir(context);
        File stage = new File(ext, "import");
        // Discard residue before measuring space, especially after a cancelled large import.
        LauncherBackend.deleteRecursive(stage);
        if (stage.exists() || !stage.mkdirs()) throw new IOException("无法准备临时导入目录");
        try {
            if (ext.getUsableSpace() < (2500L << 20)) throw new IOException("可用存储不足（需至少 2.5 GB）");
            checkCancelled();
            progress.onProgress(4, folder ? "正在读取游戏文件夹…" : "正在读取游戏压缩包…");
            if (folder) copyTree(uri, DocumentsContract.getTreeDocumentId(uri), stage, 0);
            else copyZip(uri, stage);
            checkCancelled();
            progress.onProgress(55, "校验游戏本体结构…");
            File found = LauncherBackend.findRimWorldRoot(stage, 4);
            if (found == null || new File(found,"Assets.zip").length() == 0
                    || new File(found,"Assembly-CSharp.dll").length() == 0 || new File(found,"RimWorld.dll").length() == 0)
                throw new IOException("本体不完整，请检查 Version.txt、Assembly-CSharp.dll、RimWorld.dll、Assets.zip 和 Data/Core");
            String version = LauncherBackend.readShortGameVersion(new File(found, "Version.txt"));
            if (!version.startsWith("1.7.")) throw new IOException("仅支持 RimWorld 1.7，当前所选版本为 " + version);
            return found;
        } catch (IOException | RuntimeException e) {
            LauncherBackend.deleteRecursive(stage);
            throw e;
        }
    }

    private void copy(InputStream in, File dest) throws IOException {
        if (in == null) throw new IOException("无法打开文件 " + dest.getName());
        try (OutputStream out = new FileOutputStream(dest)) {
            for (int n; (n = in.read(buffer)) != -1;) {
                checkCancelled();
                out.write(buffer, 0, n);
                writtenBytes += n;
                long now = System.nanoTime();
                if (now - lastReport < 250_000_000L && lastReport != 0) continue;
                lastReport = now;
                // The picker reports the archive's compressed size. Folder sizes can be unknown.
                int pct = totalZipBytes > 0 ? 5 + (int)Math.min(48, 48.0 * compressedBytes / totalZipBytes) : -1;
                progress.onProgress(pct, "已读取 " + LauncherBackend.formatBytes(writtenBytes)
                        + " · 第 " + (fileCount + 1) + " 个文件");
            }
        }
        fileCount++;
    }

    private void copyZip(Uri uri, File stage) throws IOException {
        try (Cursor cur = resolver.query(uri, new String[] { OpenableColumns.SIZE }, null, null, null)) {
            if (cur != null && cur.moveToFirst() && !cur.isNull(0)) totalZipBytes = cur.getLong(0);
        } catch (RuntimeException ignored) { /* Some providers only support streaming. */ }
        String base = stage.getCanonicalPath() + File.separator;
        InputStream stream = resolver.openInputStream(uri);
        if (stream == null) throw new IOException("无法打开所选压缩包");
        try (InputStream counted = new FilterInputStream(stream) {
                @Override public int read(byte[] b, int off, int len) throws IOException {
                    int read = super.read(b, off, len);
                    if (read > 0) compressedBytes += read;
                    return read;
                }
            };
            ZipInputStream zip = new ZipInputStream(new BufferedInputStream(counted, buffer.length), ZipNames.RAW)) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null;) {
                checkCancelled();
                String name = ZipNames.decode(entry.getName()).replace('\\', '/');
                if (name.equals("./") && entry.isDirectory()) continue;
                File dest = new File(stage, name);
                if (name.startsWith("/") || !dest.getCanonicalPath().startsWith(base))
                    throw new IOException("压缩包包含无效路径");
                boolean dir = entry.isDirectory() || name.endsWith("/");
                if (dir) Files.createDirectories(dest.toPath());
                else {
                    if (!dest.getParentFile().isDirectory()) Files.createDirectories(dest.getParentFile().toPath());
                    copy(zip, dest);
                }
            }
        }
    }

    private void copyTree(Uri tree, String parent, File dir, int depth) throws IOException {
        checkCancelled();
        if (depth > 128) throw new IOException("游戏文件夹层级异常");
        Files.createDirectories(dir.toPath());
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, parent);
        String[] columns = { Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE };
        try (Cursor cur = resolver.query(children, columns, null, null, null)) {
            if (cur == null) throw new IOException("无法读取文件夹 " + dir.getName());
            while (cur.moveToNext()) {
                checkCancelled();
                String id = cur.getString(0);
                String name = cur.getString(1);
                if (name == null || name.isEmpty() || name.equals(".") || name.equals("..")
                        || name.contains("/") || name.contains("\\"))
                    throw new IOException("文件夹中存在无效文件名");
                File dest = new File(dir, name);
                if (Document.MIME_TYPE_DIR.equals(cur.getString(2))) {
                    copyTree(tree, id, dest, depth + 1);
                } else {
                    try (InputStream in = resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id))) {
                        copy(in, dest);
                    }
                }
            }
        }
    }
}
