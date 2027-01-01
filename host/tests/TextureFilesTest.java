package com.local.waylith.port;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class TextureFilesTest {
    static void check(boolean ok) { if(!ok) throw new AssertionError(); }
    static File put(File root,String name,int v) throws IOException {
        File f=new File(root,name);
        Files.createDirectories(f.getParentFile().toPath());
        Files.write(f.toPath(),new byte[]{(byte)v});
        return f;
    }
    public static void main(String[] args) throws Exception {
        File mods=new File("Mods"), root=new File("launcher/tex_backup");
        File live=put(mods,"ABC/Textures/Things/Tree.png",9);
        File bak=new File(root,"ABC/Textures/Things/Tree.png");
        check(LauncherBackend.isSafeTextureCandidate(mods,live));
        check(!LauncherBackend.isSafeTextureCandidate(mods,put(new File("Mods2"),"ABC/Textures/Things/Fake.png",7)));
        for(String name:Arrays.asList("Treem.png","Tree_M.png","Tree_N.png","Tree.dds.zstd","Tree.DDS","Tree_north.png")) {
            File pair=put(live.getParentFile(),name,0);
            check(!LauncherBackend.isSafeTextureCandidate(mods,live));
            check(!LauncherBackend.isSafeTextureCandidate(mods,pair));
            check(pair.delete());
        }
        check(LauncherBackend.computeAlignedTargetDim(2001,2000,1024)==null);
        check(Arrays.equals(LauncherBackend.computeAlignedTargetDim(2048,1024,1024),new int[]{1024,512}));
        check(LauncherBackend.scaleRgbaStraight(new int[]{0xffff0000,0x0000ffff},2,1,1,1,false)[0]==0x80ff0000);
        File resized=put(live.getParentFile(),"resize.tmp",8);
        String before=TextureFiles.snapshot(live);
        TextureFiles.optimize(root,bak,live,resized,before);
        check(Files.readAllBytes(live.toPath())[0]==8 && Files.readAllBytes(bak.toPath())[0]==9);
        Files.write(live.toPath(),new byte[]{4});
        check(!TextureFiles.restore(root,bak,live) && bak.exists() && Files.readAllBytes(live.toPath())[0]==4);
        Files.write(live.toPath(),new byte[]{8});
        check(TextureFiles.restore(root,bak,live) && !bak.exists() && before.equals(TextureFiles.snapshot(live)));
        System.out.println("PASS independent PNG selection, alpha, exact aspect, backup and mod revision checks");
    }
}
