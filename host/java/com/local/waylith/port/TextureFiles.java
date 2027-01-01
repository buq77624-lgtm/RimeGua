package com.local.waylith.port;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;

/** A resized PNG and its original must refer to the same mod revision. */
final class TextureFiles {
    private TextureFiles() {}
    static boolean inside(File dir,File f) {
        try {
            Path base=dir.getCanonicalFile().toPath();
            Path path=f.getCanonicalFile().toPath();
            return path.startsWith(base) && !base.equals(path) &&
                path.equals(base.resolve(dir.getAbsoluteFile().toPath().relativize(f.getAbsoluteFile().toPath())));
        } catch(Exception e) { return false; }
    }

    static boolean standalone(File png) {
        String file=png.getName().toLowerCase(Locale.ROOT);
        if(!file.endsWith(".png") || file.length()<=4) return false;
        String stem=file.substring(0,file.length()-4);
        if(stem.matches(".*_(m|n|s|e|a|mask|normal|glow|emission|specular|north|east|west|south|[0-9]+)$")) return false;
        String[] names=png.getParentFile().list();
        if(names==null) return false;
        for(String s:names) {
            String n=s.toLowerCase(Locale.ROOT);
            if(n.equals(file) && !s.equals(png.getName())) return false;
            if(n.equals(stem+".dds") || n.equals(stem+".dds.zstd") || n.equals(stem+".dds.zst") ||
                n.equals(stem+".png.dds") || n.equals(stem+".png.dds.zstd")) return false;
            if(stem.endsWith("m") && n.equals(stem.substring(0,stem.length()-1)+".png")) return false;
            if(!n.startsWith(stem)) continue;
            String tail=n.substring(stem.length());
            if(tail.matches("_?(m|n|s|mask|normal|glow|emission|specular|height|bump|alpha|north|south|east|west)\\.(png|dds|dds\\.zstd|dds\\.zst)")) return false;
        }
        return true;
    }

    private static String digest(File f) throws IOException {
        MessageDigest sha;
        try { sha=MessageDigest.getInstance("SHA-256"); }
        catch(NoSuchAlgorithmException e) { throw new IOException(e); }
        byte[] chunk=new byte[32768];
        try(InputStream in=new FileInputStream(f)) {
            int n;
            while((n=in.read(chunk))!=-1) sha.update(chunk,0,n);
        }
        return Base64.getEncoder().encodeToString(sha.digest());
    }
    static void publish(File tmp,File target) throws IOException {
        Files.move(tmp.toPath(),target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
    }
    private static File receipt(File root,File backup) {
        return new File(new File(root.getParentFile(),"tex_receipts"),root.toPath().relativize(backup.toPath()).toString()+".txt");
    }
    static void optimize(File root,File backup,File live,File resized,String before) throws IOException {
        File note=receipt(root,backup);
        if (!inside(root,backup) || backup.exists() || !standalone(live) || !before.equals(digest(live)))
            throw new IOException("Texture changed or already backed up");
        Files.createDirectories(backup.toPath().getParent());
        Files.createDirectories(note.toPath().getParent());
        Path tmp=Files.createTempFile(note.toPath().getParent(),"original",".tmp");
        try {
            Files.copy(live.toPath(),tmp,StandardCopyOption.REPLACE_EXISTING);
            if (!before.equals(digest(tmp.toFile()))) throw new IOException("Incomplete backup");
            Files.write(note.toPath(),(before+"\n"+digest(resized)).getBytes("US-ASCII"));
            publish(tmp.toFile(),backup);
            if (!before.equals(digest(live))) throw new IOException("Mod updated during resize");
            publish(resized,live);
        } finally { Files.deleteIfExists(tmp); }
    }
    static String snapshot(File file) throws IOException { return digest(file); }

    static boolean compatible(File root,File backup,File live) throws IOException {
        if(!inside(root,backup) || !backup.isFile() || !live.isFile()) return false;
        File note=receipt(root,backup);
        if (!note.exists()) return true; // Legacy backup, checked by the image audit.
        if (note.length()>120) return false;
        List<String> lines=Files.readAllLines(note.toPath());
        if(lines.size()!=2 || !lines.get(0).equals(digest(backup))) return false;
        String current=digest(live);
        return current.equals(lines.get(1)) || current.equals(lines.get(0));
    }
    static boolean restore(File root,File backup,File live) throws IOException {
        if(!compatible(root,backup,live)) return false;
        Path tmp=Files.createTempFile(live.toPath().getParent(),".restore",".tmp");
        try {
            Files.copy(backup.toPath(),tmp,StandardCopyOption.REPLACE_EXISTING);
            if(!digest(backup).equals(digest(tmp.toFile())) || !compatible(root,backup,live)) return false;
            publish(tmp.toFile(),live);
            if(backup.delete()) receipt(root,backup).delete();
            return true;
        } finally { Files.deleteIfExists(tmp); }
    }
}
