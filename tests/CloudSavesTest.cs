#if CLOUD_TEST
using System;
using System.Collections.Generic;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Threading.Tasks;
using PortWorkshop;

class CloudSavesTest
{
    static readonly string root = Path.Combine(Path.GetTempPath(),"rg-cloud-" + Guid.NewGuid().ToString("N"));
    static readonly string dir = Path.Combine(root,"home","unity3d",CloudSaves.Folder,"Saves");
    static readonly string local = Path.Combine(dir,"测试.rws");
    const string prefix = "%WinAppDataLocalLow%\\Ludeon Studios\\RimWorld by Ludeon Studios\\Saves\\";
    const string remote = prefix + "测试.RWS";
    static int checks;
    static void Check(bool ok)
    {
        if (!ok) throw new Exception("cloud assertion " + checks);
        checks++;
    }
    static async Task Reject(Func<Task> operation)
    {
        try { await operation(); }
        catch (CloudError) { checks++; return; }
        throw new Exception("unexpected success " + checks);
    }

    sealed class Fake : ICloudStorage
    {
        internal Dictionary<string,string> files = new();
        internal bool connected = true, corrupt, ignoreUpload;
        internal Action beforeCommit, afterDownload;
        internal int writes;
        public void CheckAccount() { if (!connected) throw new CloudError("disconnected"); }
        public Task<List<SaveStamp>> List() => Task.FromResult(files.Select(item => {
            byte[] bytes = Encoding.UTF8.GetBytes(item.Value);
            string sha = Convert.ToHexString(SHA1.HashData(bytes)).ToLowerInvariant();
            return new SaveStamp(item.Key,bytes.Length,1750000000,sha);
        }).ToList());
        public Task Download(SaveStamp source, string destination)
        {
            File.WriteAllText(destination,corrupt ? "wrong" : files[source.Path]);
            afterDownload?.Invoke();
            return Task.CompletedTask;
        }
        public async Task Upload(SaveStamp snapshot, string target, Func<Task> check)
        {
            beforeCommit?.Invoke();
            await check();
            if (!ignoreUpload) files[target] = File.ReadAllText(snapshot.Path);
            writes++;
        }
    }

    static async Task Main()
    {
        Directory.CreateDirectory(dir);
        try
        {
            foreach (string bad in new[] {"../x.rws","a/b.rws","a\\b.rws",".rws","a.txt","a\n.rws","C:x.rws",".x.rws"})
                Check(CloudSaves.RemoteName(prefix + bad) == null);
            Check(CloudSaves.RemoteName(remote) == "测试.RWS");
            Check(CloudSaves.RemoteName("%LinuxHome%.config/unity3d/" + CloudSaves.Folder + "/Saves/X.rws") == "X.rws");
            Check(CloudSaves.RemoteName("%MacAppSupport%RimWorld/Saves/X.rws") == "X.rws");
            Check(CloudSaves.Join("abc\\def","save") == "abc\\def\\save");
            Check(CloudSaves.Join(prefix,"测试.RWS") == remote);
            var fake = new Fake();
            var sync = new CloudSaves(dir,fake,op => op());
            fake.files["foo.rsc"] = "scenario";
            Check((await sync.Compare()).rows.Length == 0);
            File.WriteAllText(local,"local");
            var plan = await sync.Compare();
            Check(plan.rows.Single().Remote == null);
            var stale = plan;
            plan = await sync.Compare();
            await Reject(() => sync.Transfer(stale.ticket,0,true));
            await Reject(() => sync.Transfer("expired",0,true));
            await sync.Transfer(plan.ticket,0,true);
            Check(fake.files[CloudSaves.DefaultRoot+"测试.rws"] == "local");
            await Reject(() => sync.Transfer(plan.ticket,0,true));
            Check((await sync.Compare()).rows.Single().Same);

            fake.files[remote] = "cloud";
            await Reject(() => sync.Compare());
            fake.files.Remove(CloudSaves.DefaultRoot+"测试.rws");
            plan = await sync.Compare();
            Check(!plan.rows.Single().Same && plan.rows[0].Target == remote);
            fake.corrupt = true;
            await Reject(() => sync.Transfer(plan.ticket,0,false));
            Check(File.ReadAllText(local) == "local" && Directory.GetFiles(dir).Length == 1);
            fake.corrupt = false;
            plan = await sync.Compare();
            fake.afterDownload = () => fake.connected = false;
            await Reject(() => sync.Transfer(plan.ticket,0,false));
            fake.connected = true;
            fake.afterDownload = () => File.WriteAllText(local,"edited");
            plan = await sync.Compare();
            await Reject(() => sync.Transfer(plan.ticket,0,false));
            Check(File.ReadAllText(local) == "edited");
            fake.afterDownload = null;
            plan = await sync.Compare();
            await sync.Transfer(plan.ticket,0,false);
            Check(File.ReadAllText(local) == "cloud");
            Check(File.ReadAllText(Directory.GetFiles(dir,"Backup-*").Single()) == "edited");

            async Task<string> Upload()
            {
                var p = await sync.Compare();
                return await sync.Transfer(p.ticket,Array.FindIndex(p.rows,x => x.Name == "测试.rws"),true);
            }
            File.WriteAllText(local,"newer");
            fake.beforeCommit = () => fake.files[remote] = "PC edit";
            await Reject(() => Upload());
            Check(fake.writes == 1 && fake.files[remote] == "PC edit");
            fake.beforeCommit = null;
            fake.ignoreUpload = true;
            await Reject(() => Upload());
            fake.ignoreUpload = false;
            await Upload();
            Check(fake.files[remote] == "newer");
            Check(Directory.GetFiles(dir,"Backup-*").Any(x => File.ReadAllText(x) == "PC edit"));
            File.Delete(local);
            plan = await sync.Compare();
            await sync.Transfer(plan.ticket,Array.FindIndex(plan.rows,x => x.Remote != null),false);
            Check(File.ReadAllText(Path.Combine(dir,"测试.RWS")) == "newer");
            Check(!Directory.GetFiles(dir).Any(f => Path.GetFileName(f).StartsWith(".")));
            fake.files[prefix + "../bad.rws"] = "untrusted";
            await Reject(() => sync.Compare());

            string archive = Path.Combine(root,"zip"), output = Path.Combine(root,"raw");
            using (var zip = ZipFile.Open(archive,ZipArchiveMode.Create))
            using (var stream = zip.CreateEntry("../../evil").Open()) stream.Write(new byte[] {1,2,3});
            await CloudSaves.Unpack(archive,output,3);
            Check(File.ReadAllBytes(output).SequenceEqual(new byte[] {1,2,3}));
            await Reject(() => CloudSaves.Unpack(archive,output+"2",2));
            using (var zip = ZipFile.Open(archive,ZipArchiveMode.Update)) zip.CreateEntry("second");
            await Reject(() => CloudSaves.Unpack(archive,output+"2",3));
            await Reject(() => CloudSaves.CopyExact(new MemoryStream(new byte[4]),Stream.Null,3));
            await Reject(() => CloudSaves.CopyExact(new MemoryStream(new byte[2]),Stream.Null,3));
            // Manual comparison never transfers a file. Backup recovery survives process restart.
            string autoDir = Path.Combine(root,"auto","home","unity3d",CloudSaves.Folder,"Saves");
            Directory.CreateDirectory(autoDir);
            string game = Path.Combine(autoDir,"Test.rws");
            string gameKey = CloudSaves.DefaultRoot + "Test.rws";
            var cloud = new Fake();
            cloud.files[gameKey] = "PC";
            CloudSaves Restart() => new CloudSaves(autoDir,cloud,op => op()) {journal=CloudJournal.Open(root,87)};
            var auto = Restart();
            File.WriteAllText(Path.Combine(autoDir,"private.rws"),"existing local only");
            File.WriteAllText(game,"mobile");
            var manualPlan=await auto.Compare();
            Check(File.ReadAllText(game)=="mobile" && cloud.files[gameKey]=="PC");
            await auto.Transfer(manualPlan.ticket,Array.FindIndex(manualPlan.rows,x=>x.Name=="Test.rws"),false);
            Check(File.ReadAllText(game)=="PC");
            File.WriteAllText(game,"edited phone");
            cloud.files[gameKey]="simultaneous PC edit";
            auto=Restart();
            var restorePlan=await auto.Compare();
            int restore=Array.FindIndex(restorePlan.rows,x=>auto.Recoverable(x)=="Test.rws" &&
                File.ReadAllText(Path.Combine(autoDir,x.Name))=="mobile");
            Check(restore>=0);
            auto.Restore(restorePlan.ticket,restore);
            Check(File.ReadAllText(game)=="mobile" && cloud.files[gameKey]=="simultaneous PC edit");
            Check(Directory.GetFiles(autoDir,"Backup-*").Any(f=>File.ReadAllText(f)=="edited phone"));
            Check(CloudJournal.Open(root,88).History.Count==0 && CloudJournal.Open(root,87).History.Count>0);
            Console.WriteLine("CloudSaves passed " + checks + " checks");
        }
        finally { Directory.Delete(root,true); }
    }
}
#endif
