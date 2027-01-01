using System;
using System.IO;
using SteamKit2;

namespace PortWorkshop
{
    internal static class SteamRetry
    {
        internal static int Delay(int attempt,int jitter) =>
            Math.Min(30000,1000 << Math.Max(0,Math.Min(5,attempt-1))) + (jitter & 511);

        internal static bool Transient(EResult result) => result == EResult.TryAnotherCM ||
            result == EResult.ServiceUnavailable || result == EResult.Busy || result == EResult.Timeout ||
            result == EResult.Fail || result == EResult.NoConnection || result == EResult.RemoteDisconnect;
    }

    internal static class SteamMode
    {
        internal static bool Restore(string directory,bool cooldown)
        {
            string mode=Path.Combine(directory,"start-mode");
            return !cooldown && File.Exists(mode) && File.ReadAllText(mode).Trim()=="personal" &&
                File.Exists(Path.Combine(directory,"account.gcm"));
        }

        internal static void Save(string directory,bool personal)
        {
            string mode=Path.Combine(directory,"start-mode");
            File.WriteAllText(mode+".tmp",personal ? "personal" : "guest");
            File.Move(mode+".tmp",mode,true);
        }
    }
}
