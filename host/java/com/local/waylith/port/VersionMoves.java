package com.local.waylith.port;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;

/** Rename journal on the same volume. Replay is backwards and restartable. */
final class VersionMoves {
    private final File root, log;
    private int seq;
    VersionMoves(File root, File versions) throws IOException {
        this.root = root.getCanonicalFile();
        this.log = checked(new File(versions, ".switch-pending"));
    }
    private File checked(File f) throws IOException {
        File canon = f.getCanonicalFile();
        if (!canon.getPath().startsWith(root.getPath()+File.separator)) throw new IOException("版本路径越界");
        return canon;
    }
    private void record(File a, File b, boolean snapshot) throws IOException {
        File tmp = new File(log, "pending.tmp");
        try (FileOutputStream stream = new FileOutputStream(tmp);
             DataOutputStream out = new DataOutputStream(stream)) {
            out.writeBoolean(snapshot);
            out.writeUTF(checked(a).getPath());
            out.writeUTF(checked(b).getPath());
            // For old journals this field is absent. A missing *expected*
            // snapshot must never be treated as "file did not exist".
            if (snapshot) out.writeBoolean(b.isFile());
            out.flush();
            stream.getFD().sync();
        }
        rename(tmp, new File(log, String.format(Locale.ROOT, "%06d.undo", ++seq)));
    }
    private static void rename(File from, File to) throws IOException {
        File p=to.getParentFile();
        if (to.exists() || (!p.isDirectory() && !p.mkdirs()) || !from.renameTo(to))
            throw new IOException("移动失败或已有同名文件 " + to.getName());
    }
    void begin() throws IOException {
        if (!log.mkdirs()) throw new IOException("上次版本切换尚未恢复");
    }
    void move(File a, File b) throws IOException {
        if (!a.exists() || b.exists()) throw new IOException("缺失文件或目标已存在 " + b.getName());
        record(a,b,false);
        rename(a,b);
    }
    void snapshot(File file) throws IOException {
        file=checked(file);
        File copy=new File(log, "copy-" + seq);
        if (file.exists()) {
            try (FileInputStream in=new FileInputStream(file); FileOutputStream out=new FileOutputStream(copy)) {
                byte[] buf=new byte[16384];
                int count;
                while ((count=in.read(buf))!=-1) out.write(buf,0,count);
                out.getFD().sync();
            }
        }
        record(file,copy,true);
    }
    void importStarted() throws IOException {
        if(!new File(log,"import").createNewFile()) throw new IOException("无法登记导入");
    }
    // Keep the previous core on the same filesystem. Only a committed transaction
    // may discard it. No additional copy of Assets.zip or Data is needed.
    File temporarySlot() throws IOException {
        return checked(new File(log,"replaced"));
    }

    // Setup also creates files that were absent in the old version. A move-only
    // journal could leave a new DLL, Rendering or setup marker in a restored game.
    void prepareImport(File source) throws IOException {
        File game = new File(root,"game");
        Set<String> names = new LinkedHashSet<>(Arrays.asList("Data", "Rendering", "Assets.zip",
            "Version.txt", "RimWorld.runtimeconfig.json", "RimWorld.deps.json", "port-setup.txt", "UnityStubs.dll"));
        String[] dlls = source.list((dir,name) -> name.toLowerCase(Locale.ROOT).endsWith(".dll"));
        if (dlls == null) throw new IOException("无法读取导入的程序集");
        Collections.addAll(names, dlls);
        File tmp = new File(log,"incoming.tmp");
        try (FileOutputStream stream = new FileOutputStream(tmp);
             DataOutputStream out = new DataOutputStream(stream)) {
            for (String name : names) {
                if (!new File(game,name).exists()) out.writeUTF(name);
            }
            out.writeUTF("");
            out.flush();
            stream.getFD().sync();
        }
        if (new File(root,"setup/original").exists()) throw new IOException("原版程序集尚未归档");
        rename(tmp,new File(log,"incoming"));
        importStarted();
    }

    private void undoImport() throws IOException {
        File marker = new File(log,"incoming");
        if (!marker.isFile()) return; // Also supports older move-only journals.
        File game = checked(new File(root,"game"));
        File partial = new File(log,"partial");
        try (DataInputStream in = new DataInputStream(new FileInputStream(marker))) {
            for (String name; !(name = in.readUTF()).isEmpty();) {
                File entry = checked(new File(game,name));
                if (!game.equals(entry.getParentFile()) || !name.equals(entry.getName())
                        || (entry.isDirectory() && !name.equals("Data") && !name.equals("Rendering")))
                    throw new IOException("导入文件记录异常");
                if (entry.exists()) rename(entry,new File(partial,name));
            }
        }
        File original = checked(new File(root,"setup/original"));
        if (original.exists()) rename(original,new File(partial,"original"));
        // Remove before replaying moves so a second recovery cannot remove restored files.
        Files.delete(marker.toPath());
    }

    void finish() throws IOException {
        File done = new File(log.getParentFile(), ".switch-done-"+UUID.randomUUID());
        rename(log,done);
        // Commit is the rename. A cleanup failure must never trigger rollback.
        try {
            Files.walkFileTree(done.toPath(), new SimpleFileVisitor<Path>() {
                @Override public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) throws IOException {
                    Files.delete(path);
                    return FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult postVisitDirectory(Path dir, IOException failure) throws IOException {
                    if (failure != null) throw failure;
                    Files.delete(dir);
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException | SecurityException e) {
            System.err.println("Version cleanup pending: " + done.getName() + " " + e);
        }
    }
    void recover() throws IOException {
        if (!log.exists()) return;
        undoImport();
        File[] ops=log.listFiles((d,n)->n.endsWith(".undo"));
        if (ops==null) throw new IOException("无法读取切换记录");
        Arrays.sort(ops, Collections.reverseOrder());
        for (File op:ops) {
            File a,b;
            boolean copy;
            try (DataInputStream in=new DataInputStream(new FileInputStream(op))) {
                copy=in.readBoolean();
                a=checked(new File(in.readUTF()));
                b=checked(new File(in.readUTF()));
                if(copy && in.read()==1 && !b.isFile()) throw new IOException("恢复副本缺失，已保留当前文件");
            }
            if (copy) {
                if (b.isFile()) {
                    File tmp=new File(log, "restore.tmp");
                    java.nio.file.Files.copy(b.toPath(), tmp.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    java.nio.file.Files.move(tmp.toPath(),a.toPath(),java.nio.file.StandardCopyOption.ATOMIC_MOVE,
                        java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                } else if (a.exists() && !a.delete()) throw new IOException("无法撤销 " + a.getName());
            } else if (b.exists()) {
                if(a.exists() && new File(log,"import").isFile()) {
                    File interrupted = new File(log.getParentFile(),"interrupted-"+UUID.randomUUID());
                    rename(a,new File(interrupted,a.getName()));
                }
                rename(b,a);
            } else if (!a.exists()) throw new IOException("缺少恢复文件 " + a.getName());
            if (!op.delete()) throw new IOException("无法更新切换记录");
        }
        finish();
    }
}
