package com.local.waylith.port;
import java.io.*;
import java.nio.file.*;
import java.util.*;

public final class ModLoadFoldersTest {
    private static File put(File root,String path,String text) throws IOException {
        File f=new File(root,path);
        Files.createDirectories(f.getParentFile().toPath());
        Files.write(f.toPath(),text.getBytes("UTF-8"));
        return f;
    }
    private static void check(File root,File... files) {
        if(!ModPrepStatus.inspect(root,"").files.equals(new HashSet<>(Arrays.asList(files)))) throw new AssertionError();
    }
    public static void main(String[] args) throws Exception {
        File base=new File("inventory"), root=new File(base,"game/Mods/pack");
        put(base,"game/Version.txt","1.7.5041 rev1065");
        put(root,"1.5/Assemblies/Foo.dll","");
        put(root,"1.7/Assemblies/Compat/1.5/Bad.dll","");
        put(root,"1.7/Assemblies/RimUnityRuntime/runtime.json","{}");
        put(root,"1.7/Assemblies/RimUnityRuntime/Runtime.dll","");
        put(root,"Textures/Big/Assemblies/Extra.dll","");
        put(root,"Source/bin/Debug/Bad.dll","");
        put(root,"Assemblies/Foo.dll","");
        File good=put(root,"1.7/Assemblies/Foo.dll","");
        File common=put(root,"Common/Assemblies/Bar.dll","");
        File optional=put(root,"Addon/1.7/Assemblies/Baz.rimunity","");
        check(root,good,common);
        put(root,"LoadFolders.xml","<loadFolders><v1.6><li>Common</li></v1.6><v1.7><li>1.7</li><li IfModActive='x,y' IfModNotActive='z'>Addon/1.7</li><li>../Unsafe</li></v1.7></loadFolders>");
        check(root,good);
        put(base,"home/unity3d/Ludeon Studios/RimWorld by Ludeon Studios/Config/ModsConfig.xml",
            "<ModsConfigData><activeMods><li>X_steam</li></activeMods></ModsConfigData>");
        check(root,good,optional);
        put(base,"game/Version.txt","1.6.4510");
        check(root,common);
        System.out.println("PASS active load roots, conditional XML, nested versions and duplicate paths");
    }
}
