#if STEAM_POLICY_TEST
using System;
using System.IO;
using System.Threading.Tasks;
using SteamKit2;
using PortWorkshop;

namespace SteamKit2
{
    internal enum EResult { TryAnotherCM, ServiceUnavailable, Busy, Timeout, Fail, NoConnection, RemoteDisconnect,
        InvalidPassword, Expired, AccountLoginDeniedThrottle, RateLimitExceeded, LoggedInElsewhere }
}

internal static class SteamPolicyTest
{
    static void Check(bool value) { if (!value) throw new Exception("invalid Steam startup or retry policy"); }
    public static void Main()
    {
        Check(CloudEndpoint.TryCreate(true,"us.STEAMCONTENT.com:443","/file?sig=abc",out var endpoint)
            && endpoint.Query == "?sig=abc");
        Check(!CloudEndpoint.TryCreate(false,"steamcontent.com","/file",out _));
        foreach (var host in new[] { "steamcontent.com.example.org","notsteamcontent.com",
            "127.0.0.1","localhost","user@steamcontent.com","steamcontent.com:8080","example.org" })
            Check(!CloudEndpoint.TryCreate(true,host,"/file",out _));
        foreach (var path in new[] { "//example.org", "/file#frag", "/file\r\n" })
            Check(!CloudEndpoint.TryCreate(true,"cdn.steamcontent.com",path,out _));
        Check(CmRoutes.CacheFile("data",true,"wifi") != CmRoutes.CacheFile("data",false,"wifi"));
        Check(CmRoutes.CacheFile("data",true,"wifi") != CmRoutes.CacheFile("data",true,"cellular"));
        Check(CmRoutes.Bucket("vpn") == "vpn" && CmRoutes.Bucket("../user") == "other");
        Check(CmRoutes.Eligible(true,"ws") && !CmRoutes.Eligible(false,"ws"));
        Check(!CmRoutes.Eligible(true,"off") && CmRoutes.Eligible(false,"auto"));
        for(int i=0; i<32; ++i)
            Check(CmRoutes.CanRetryNow((i&1)!=0,(i&2)!=0,(i&4)!=0,(i&8)!=0,(i&16)!=0?"offline":"wifi") == (i==5));
        var hosts = new[] { ("cmp1-tyo3.example",27019), ("cmp2-tyo3.example",443),
            ("cmp1-hkg1.example",443), ("cmp2-hkg1.example",443) };
        var ranked = new System.Collections.Generic.List<(string,int)>(CmRoutes.Diverse(hosts, pair => pair));
        Check(ranked.Count == 4 && ranked[0] == hosts[1] && ranked[1] == hosts[2]);
        int calls=0;
        Task<int> Run() => Task.FromResult(++calls);
        Check(CmRoutes.Share("wifi:host",Run).Result==1);
        Check(CmRoutes.Share("wifi:host",Run).Result==1);
        Check(CmRoutes.Share("cellular:host",Run).Result==2);
        CmRoutes.Invalidate();
        Check(CmRoutes.Share("wifi:host",Run).Result==3);
        Check(CmRoutes.Probe("localhost",443,false,(h,p,t,c) => Task.FromResult(15)).Result==15);
        var stalled = new TaskCompletionSource<int>();
        int Pick(Task<int>[] probes,int failures) => CmSelection.Pick(probes,
            (i,ms) => CmSelection.Score(ms,i==0,false,failures,true))
            .WaitAsync(TimeSpan.FromSeconds(2)).GetAwaiter().GetResult();
        var pair = new[] { Task.FromResult(90),Task.FromResult(65) };
        var lateWs = new TaskCompletionSource<int>();
        Task.Delay(260).ContinueWith(_=>lateWs.TrySetResult(360));
        int actual = CmSelection.Pick(new[]{lateWs.Task, Task.FromResult(40)},
            (i,ms)=>CmSelection.Score(ms,i==0,false,0,true),i=>i==1)
            .WaitAsync(TimeSpan.FromSeconds(2)).GetAwaiter().GetResult();
        Check(actual==0);
        Check(Pick(pair,0)==0 && Pick(pair,1)==1);
        Check(Pick(new[]{Task.FromResult(450),Task.FromResult(30)},0)==1);
        Check(Pick(new[]{stalled.Task,Task.FromResult(45)},0)==1);
        Check(Pick(new[]{Task.FromResult(int.MaxValue)},0)==-1);
        Check(Pick(Array.Empty<Task<int>>(),0)==-1);
        Check(CmSelection.Score(90,true,true,0,true)<CmSelection.Score(70,true,false,0,true));
        Console.WriteLine("PASS CM protocol fallback, latency, cached route, stalled and unreachable nodes");
        string dir=Directory.CreateDirectory("test-mode").FullName;
        string saved=Path.Combine(dir,"account.gcm");
        Check(!SteamMode.Restore(dir,false));
        SteamMode.Save(dir,true);
        Check(!SteamMode.Restore(dir,false));
        File.WriteAllBytes(saved,new byte[]{1});
        Check(SteamMode.Restore(dir,false) && !SteamMode.Restore(dir,true));
        SteamMode.Save(dir,false);
        Check(!SteamMode.Restore(dir,false) && File.Exists(saved));
        SteamMode.Save(dir,true);
        File.Delete(saved);
        Check(!SteamMode.Restore(dir,false));
        foreach(var e in new[]{EResult.Busy,EResult.Timeout,EResult.NoConnection,EResult.RemoteDisconnect,EResult.TryAnotherCM})
            Check(SteamRetry.Transient(e));
        foreach(var e in new[]{EResult.Expired,EResult.AccountLoginDeniedThrottle,EResult.RateLimitExceeded,EResult.InvalidPassword,EResult.LoggedInElsewhere})
            Check(!SteamRetry.Transient(e));
        int previous=0;
        for(int i=1;i<100;i++) {
            int delay=SteamRetry.Delay(i,0);
            Check(delay>=previous && delay<=30000 && SteamRetry.Delay(i,-1)==delay+511);
            previous=delay;
        }
        Console.WriteLine("PASS personal restore, anonymous persistence, cooldown, retry classification and capped delays");
    }
}
#endif
