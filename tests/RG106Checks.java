package com.local.waylith.port;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public class RG106Checks {
    static void check(boolean b) { if(!b) throw new AssertionError(); }
    static File put(File root,String path,String value) throws Exception {
        File f=new File(root,path); f.getParentFile().mkdirs();
        Files.write(f.toPath(),value.getBytes("UTF-8")); return f;
    }
    public static void main(String[] args) throws Exception {
        File base=Files.createTempDirectory(new File(".").toPath(),"qa").toFile();
        File versions=new File(base,"versions");
        File live=put(base,"game/test.dll","old");
        File incoming=put(versions,"new/core/test.dll","new");
        File slot=new File(versions,"old/core/test.dll");
        File config=put(base,"config.xml","ok");
        VersionMoves t=new VersionMoves(base,versions);
        t.begin();t.snapshot(config);t.move(live,slot);t.move(incoming,live);
        put(base,"config.xml","interrupted");
        new VersionMoves(base,versions).recover();
        check(live.isFile() && incoming.isFile() && !slot.exists());
        check(Files.readAllLines(live.toPath()).get(0).equals("old"));
        check(Files.readAllLines(config.toPath()).get(0).equals("ok"));
        t.begin(); t.move(live,slot); t.importStarted(); put(base,"game/test.dll","partial");
        new VersionMoves(base,versions).recover();
        check(Files.readAllLines(live.toPath()).get(0).equals("old"));
        t.begin();
        boolean refused=false;
        try {t.move(live,incoming);} catch(IOException expected){refused=true;}
        check(refused);t.recover();
        t.begin(); t.move(live,slot); t.move(incoming,live);t.finish(); t.recover();
        check(Files.readAllLines(live.toPath()).get(0).equals("new"));
        check(Files.readAllLines(slot.toPath()).get(0).equals("old"));
        System.out.println("PASS interrupted switch, partial import, collision and commit");
        Set<String> paths=new HashSet<>(Arrays.asList("Pack/Mod/","Pack/Mod/1.6/","Pack/Second/"));
        check(ModPrepStatus.internalVersion("Pack/Mod/1.6/",paths));
        paths.removeIf(prefix -> ModPrepStatus.internalVersion(prefix,paths));
        check(ModPrepStatus.owner("Pack/Mod/1.6/About/About.xml",paths).equals("Pack/Mod/"));
        check(ModPrepStatus.owner("Pack/Second/Defs/x.xml",paths).equals("Pack/Second/"));
        check(ModPrepStatus.owner("Pack/Other/Defs/x.xml",paths)==null);
        System.out.println("PASS nested version folders and sibling mods");
        File dir=new File(base,"mod");
        File dll=put(dir,"1.7/RU/Assemblies/Test.rimunity","abc");
        put(dir,"LoadFolders.xml","<loadFolders><v1.7><li>1.7/RU</li><li>1.7/Compat</li></v1.7></loadFolders>");
        String stamp="v16\n1.7/RU/Assemblies/Test.rimunity\t3\n";
        put(dir,".port17-prepared",stamp);
        check(ModPrepStatus.verified(dir,stamp));
        for (String name : Arrays.asList("UIRethemedMainBar.dll","UIRethemedSchedule.dll")) {
            File ui=new File(base,name+"-mod");
            String uiPath="Versions/1.7/Assemblies/"+name;
            put(ui,uiPath,"new");
            put(ui,"LoadFolders.xml","<loadFolders><v1.7><li>Versions/1.7</li></v1.7></loadFolders>");
            String old="v16\n"+uiPath+"\t3";
            String done="v16+deps\n"+uiPath+"\t3";
            put(ui,".port17-prepared",old);
            check(!ModPrepStatus.verified(ui,old));
            put(ui,".port17-prepared",done);
            check(ModPrepStatus.verified(ui,done));
            check(!ModPrepStatus.verified(ui,done.replace("\t3","\t9")));
        }
        System.out.println("PASS UI Rethemed targeted cache migration");
        check(!ModPrepStatus.verified(dir,stamp.replace("v16","v15")));
        check(!ModPrepStatus.verified(dir,"v16\n../game/test.dll\t3"));
        check(!ModPrepStatus.verified(dir,stamp.replace("\t3","\t9")));
        check(ModPrepStatus.inspect(dir,stamp).prepared);
        File next=put(dir,"1.7/Compat/Assemblies/Extra.rimunity","added");
        ModPrepStatus.Inventory changed = ModPrepStatus.inspect(dir,stamp);
        check(!changed.prepared && changed.files.size()==2);
        put(dir,"Textures/Ignore.dll","texture");
        check(ModPrepStatus.inspect(dir,stamp).files.size()==2);
        check(next.delete() && ModPrepStatus.inspect(dir,stamp).prepared);
        System.out.println("PASS new assembly folder, removed folder contents, ignored texture tree");
        put(dir,"1.7/RU/Assemblies/Extra.DLL","added");
        check(!ModPrepStatus.verified(dir,stamp));
        System.out.println("PASS RimUnity, cache version, file size, extra DLL and invalid path");
        File save=put(base,"test.rws","<save><meta><gameVersion>1.7.5041 rev1065</gameVersion><modIds><li>ludeon.rimworld</li><li>A_steam</li></modIds></meta><game/></save>");
        SaveOrder order=SaveOrder.read(save);
        check(order.matches(Arrays.asList("ludeon.rimworld","a"),"1.7.5041"));
        check(!order.matches(Arrays.asList("ludeon.rimworld","a"),"1.7.5036"));
        check(!order.matches(Arrays.asList("a","ludeon.rimworld"),"1.7.5041"));
        System.out.println("PASS save metadata and game-version mismatch");
    }
}
