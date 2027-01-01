using System;
using System.IO;
using SteamKit2;

namespace PortWorkshop
{
    // Only Steam-issued HTTPS URLs on reviewed Valve DNS zones. Never accept arbitrary storage tenants.
    internal static class CloudEndpoint
    {
        static readonly string[] Zones = {
            "steamcontent.com", "steamserver.net", "steamusercontent.com",
            "steampowered.com", "steamstatic.com"
        };

        internal static bool TryCreate(bool secure, string host, string path, out Uri uri)
        {
            uri = null;
            if (!secure || string.IsNullOrEmpty(host) || string.IsNullOrEmpty(path) ||
                path[0] != '/' || path.StartsWith("//",StringComparison.Ordinal) ||
                path.IndexOfAny(new[] { '\\', '#', '\r', '\n', '\0' }) >= 0 ||
                !Uri.TryCreate("https://" + host + path,UriKind.Absolute,out var target) ||
                !target.IsDefaultPort || target.HostNameType != UriHostNameType.Dns ||
                target.UserInfo.Length != 0 ||
                !(host.Equals(target.Host,StringComparison.OrdinalIgnoreCase) ||
                  host.Equals(target.Host + ":443",StringComparison.OrdinalIgnoreCase))) return false;
            foreach (var zone in Zones)
                if (target.Host.Equals(zone,StringComparison.OrdinalIgnoreCase) ||
                    target.Host.EndsWith("." + zone,StringComparison.OrdinalIgnoreCase))
                {
                    uri = target;
                    return true;
                }
            return false;
        }
    }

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
