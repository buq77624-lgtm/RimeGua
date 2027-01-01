#if CLOUD_IPC_TEST
using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Threading.Tasks;
using PortWorkshop;

namespace PortWorkshop
{
    // Stand-ins for host dependencies. No login or network.
    static class Session { internal static string PrivateDir; }
    static class Personal { internal static ulong OnlineUser; internal static string Account => "tester"; }
    static class Downloads { internal static string ModsFolder => ""; }
    static class HeadlessInstall { internal static void WithGameFiles(string path, Action operation) => operation(); }
    static class SteamAccess { internal static bool FreshRequest(string expiry, long now) => long.Parse(expiry) > now; }
    sealed class SteamCloudTransport : ICloudStorage
    {
        readonly ulong owner = Personal.OnlineUser;
        readonly Func<bool> enabled;
        internal static TaskCompletionSource gate;
        internal static int uploads,lists;
        internal static bool owns = true;
        internal Task<bool> OwnsGame() => Task.FromResult(owns);
        internal SteamCloudTransport(Func<bool> enabled) { this.enabled = enabled; }
        public void CheckAccount()
        {
            if (owner != Personal.OnlineUser || !enabled()) throw new CloudError("changed");
        }
        public async Task<List<SaveStamp>> List()
        {
            lists++;
            if (gate != null) await gate.Task;
            return new List<SaveStamp>();
        }
        public Task Download(SaveStamp source,string dest) => throw new Exception();
        public async Task Upload(SaveStamp snapshot,string target,Func<Task> check)
        {
            await check();
            uploads++;
            throw new IOException("private URL");
        }
    }
}

class CloudCommandsTest
{
    static readonly string root = Path.Combine(Path.GetTempPath(),"cloud-ipc-" + Guid.NewGuid().ToString("N"));
    static readonly string ipc = Path.Combine(root,"private","steam","ipc");
    static void Check(bool ok) { if (!ok) throw new Exception("IPC assertion failed"); }
    static async Task<JsonElement> Run(string cmd = "cloud_list", string ticket = "", bool fresh = true, string run = "")
    {
        string req = Guid.NewGuid().ToString("N");
        string expires = (DateTimeOffset.UtcNow.ToUnixTimeMilliseconds() + (fresh ? 12000 : -12000)).ToString();
        var arg = JsonSerializer.SerializeToElement(new { cmd, req, ticket, expires, run, index = 0 });
        CloudCommands.Request(ipc,root,arg,() => true);
        string file = Path.Combine(ipc,"cloud_" + req + ".json");
        for (int i = 0; i < 300 && !File.Exists(file); i++) await Task.Delay(10);
        using var response = JsonDocument.Parse(File.ReadAllBytes(file));
        File.Delete(file);
        return response.RootElement.Clone();
    }

    static async Task Main()
    {
        Directory.CreateDirectory(ipc);
        Session.PrivateDir = root;
        try
        {
            string saves = Path.Combine(root,"home","unity3d",CloudSaves.Folder,"Saves");
            Directory.CreateDirectory(saves);
            File.WriteAllText(Path.Combine(saves,"Test.rws"),"body");
            Personal.OnlineUser = 1;
            Check((await Run()).TryGetProperty("error",out _));
            Personal.OnlineUser = 42;
            Check((await Run(fresh:false)).TryGetProperty("error",out _));
            SteamCloudTransport.owns = false;
            File.WriteAllText(Path.Combine(root,"cloud-auto"),"42");
            Check((await Run()).GetProperty("denied").GetBoolean());
            Check(SteamCloudTransport.lists == 0);
            SteamCloudTransport.owns = true;
            SteamCloudTransport.gate = new TaskCompletionSource();
            var pending = Run();
            Check(CloudCommands.Busy);
            Check((await Run()).TryGetProperty("error",out _));
            SteamCloudTransport.gate.SetResult();
            var list = await pending;
            Check(list.GetProperty("rows")[0].GetProperty("local").GetInt64() == 4);
            Check(!list.ToString().Contains(root) && !list.ToString().Contains("sha"));
            string key = list.GetProperty("ticket").GetString();
            Personal.OnlineUser++;
            Check((await Run("cloud_upload",key)).TryGetProperty("error",out _));
            Check(SteamCloudTransport.uploads == 0);
            key = (await Run()).GetProperty("ticket").GetString();
            var failure = await Run("cloud_upload",key);
            Check(failure.TryGetProperty("error",out _) && !failure.ToString().Contains("private URL"));
            Check((await Run("cloud_upload",key)).TryGetProperty("error",out _));
            Check(SteamCloudTransport.uploads == 1 && !Directory.EnumerateFiles(ipc).Any());
            key = (await Run()).GetProperty("ticket").GetString();
            foreach (var obsolete in new[]{"cloud_enable","cloud_pull","cloud_push"})
                Check((await Run(obsolete,key)).TryGetProperty("error",out _));
            key=(await Run()).GetProperty("ticket").GetString();
            SteamCloudTransport.owns=false;
            Check((await Run("cloud_upload",key)).GetProperty("denied").GetBoolean());
            Check(SteamCloudTransport.uploads==1);
            Console.WriteLine("CloudCommands passed ownership, manual only, guest, expiry, concurrency, account, redaction and replay checks");
        }
        finally { Directory.Delete(root,true); }
    }
}
#endif
