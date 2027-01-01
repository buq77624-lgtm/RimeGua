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
        var stalled = new TaskCompletionSource<int>();
        int Pick(Task<int>[] probes,int failures) => CmSelection.Pick(probes,
            (i,ms) => CmSelection.Score(ms,i==0,false,failures,true))
            .WaitAsync(TimeSpan.FromSeconds(2)).GetAwaiter().GetResult();
        var pair = new[] { Task.FromResult(90),Task.FromResult(65) };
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
