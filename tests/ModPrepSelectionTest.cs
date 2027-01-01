using System;
using System.IO;
using System.Linq;
using System.Collections.Generic;

internal static class ModPrepSelectionTest
{
    static int count;
    static void Check(bool ok) { if (!ok) throw new Exception("selection check "+(count+1)); count++; }
    public static void Main()
    {
        string temp=Path.Combine(Path.GetTempPath(),"gua-plan-"+Guid.NewGuid().ToString("N"));
        string root=Path.Combine(temp,"game","Mods","sample");
        string Put(string name,string contents="invalid old assembly") {
            string path=Path.GetFullPath(Path.Combine(root,name));
            Directory.CreateDirectory(Path.GetDirectoryName(path));
            File.WriteAllText(path,contents);
            return path;
        }
        var version=new Version(1,7);
        List<string> Files()=>ModPrep.SelectedFiles(root,version);
        try {
            Put("../../Version.txt","1.7.5041 rev1065");
            Put("1.5/Assemblies/Oops.dll");
            Put("Wrap/1.5/Assemblies/Bad.dll");
            Put("1.7/Assemblies/Compat/1.5/Bad.dll");
            Put("1.7/Assemblies/RimUnityRuntime/runtime.json","{}");
            Put("1.7/Assemblies/RimUnityRuntime/Raw.dll");
            Put("Source/bin/Debug/Invalid.dll");
            Put("Textures/Huge/Assemblies/Invalid.dll");
            Put("1.8/Assemblies/Bad.dll");
            Put("Assemblies/Good.dll");
            string good=Put("1.7/Assemblies/Good.dll");
            File.Copy(typeof(ModPrepSelectionTest).Assembly.Location,good,true);
            Check(Files().SequenceEqual(new[]{good}));
            using var resolver=ModPrep.NewResolver(new[]{AppContext.BaseDirectory,Path.GetDirectoryName(typeof(object).Assembly.Location)});
            ModPrep.Result report;
            using (var ignored=File.Open(Path.Combine(root,"1.5/Assemblies/Oops.dll"),FileMode.Open,FileAccess.ReadWrite,FileShare.None))
                report=ModPrep.PrepareFolder(root,resolver,Console.WriteLine);
            Check(report.Files==1 && report.ProblemsThatMatter(version).Count==0 && ModPrep.IsPrepared(root));
            string xml=Put("LoadFolders.xml","<loadFolders><v1.5><li>Wrap/1.5</li></v1.5><v1.7><li>1.7</li><li IfModActive='foo,bar'>Opt</li><li IfModActiveAll='foo,bar'>Both</li><li IfModNotActive='foo'>Absent</li><li>../out</li></v1.7></loadFolders>");
            Put("../out/Assemblies/Unsafe.dll");
            string opt=Put("Opt/Assemblies/Opt.rimunity");
            string both=Put("Both/Assemblies/Both.dll");
            string absent=Put("Absent/Assemblies/Absent.dll");
            Check(Files().SequenceEqual(new[]{absent,good}) && !ModPrep.IsPrepared(root));
            string cfg=Put("../../../home/unity3d/Ludeon Studios/RimWorld by Ludeon Studios/Config/ModsConfig.xml","<ModsConfigData><activeMods><li>Foo_steam</li></activeMods></ModsConfigData>");
            Check(Files().SequenceEqual(new[]{opt,good}));
            File.WriteAllText(cfg,"<ModsConfigData><activeMods><li>foo</li><li>bar</li></activeMods></ModsConfigData>");
            Check(Files().SequenceEqual(new[]{both,opt,good}));
            // Native DLLs are allowed. Simulate genuine read errors on selected files instead.
            using (var a=File.Open(opt,FileMode.Open,FileAccess.ReadWrite,FileShare.None))
            using (var b=File.Open(both,FileMode.Open,FileAccess.ReadWrite,FileShare.None))
                report=ModPrep.PrepareFolder(root,resolver,Console.WriteLine);
            Check(report.ProblemsThatMatter(version).Count==2 && !File.Exists(Path.Combine(root,ModPrep.StampName)));
            File.WriteAllText(xml,"<loadFolders><v1.6><li>Wrap/1.5</li></v1.6><default><li>Opt</li></default></loadFolders>");
            Check(Files().Single().EndsWith("Bad.dll"));
            Check(ModPrep.SelectedFiles(root,new Version(1,4)).Single()==opt);
            File.WriteAllText(xml,"<loadFolders><v1.7><li>/</li><li>1.7</li></v1.7></loadFolders>");
            Check(Files().SequenceEqual(new[]{good}));
            File.WriteAllText(xml,"<loadFolders><v1.7><li IfModActive='missing'>Both</li></v1.7></loadFolders>");
            Check(Files().Count==0);
            File.WriteAllText(xml,"<broken");
            Check(Files().SequenceEqual(new[]{good}));
            Console.WriteLine("ModPrep selected assemblies, real Cecil preparation and errors passed "+count+" checks");
        }
        finally { Directory.Delete(temp,true); }
    }
}
