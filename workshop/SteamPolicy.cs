using System;
using System.IO;
using SteamKit2;
using System.Collections.Generic;
using System.Threading.Tasks;
using System.Threading;
using System.Net.WebSockets;
using System.Diagnostics;
using System.Linq;

namespace PortWorkshop
{
    // No account data is ever sent on a probe. Only the selected SteamClient logs on.
    internal static class CmRoutes
    {
        internal static string Bucket(string value) => value switch {
            "wifi" or "cellular" or "vpn" or "offline" => value, _ => "other"
        };

        internal static string CacheFile(string dir, bool guest, string bucket) =>
            Path.Combine(dir, (guest ? "guest_cm_" : "personal_cm_") + Bucket(bucket) + ".txt");

        internal static bool Eligible(bool ws, string mode) =>
            mode == "auto" || mode == "all" || (ws && mode == "ws");

        internal static bool CanRetryNow(bool wanted, bool connected, bool connecting, bool blocked, string bucket) =>
            wanted && !connected && connecting && !blocked && bucket != "offline";

        // Prefer one port 443 route per cluster before filling in alternate ports.
        internal static IEnumerable<T> Diverse<T>(IEnumerable<T> servers, Func<T,(string host,int port)> endpoint)
        {
            var first = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            var rest = new List<T>();
            foreach (T server in servers.OrderBy(s => endpoint(s).port == 443 ? 0 : 1))
            {
                var (host, _) = endpoint(server);
                string label = host.Split('.')[0];
                int split = label.IndexOf('-');
                string cluster = split < 0 ? host : label.Substring(split + 1);
                if (first.Add(cluster)) yield return server;
                else rest.Add(server);
            }
            foreach (T server in rest) yield return server;
        }

        // Short-lived, transport-only single flight. Guest and personal logins share no credentials.
        private static readonly Dictionary<string, (long start, Task<int> task)> recent = new();
        private static readonly SemaphoreSlim slots = new(5);
        internal static Task<int> Share(string key, Func<Task<int>> run)
        {
            lock (recent)
            {
                long now = Environment.TickCount64;
                if (recent.TryGetValue(key, out var old) && now - old.start < 3500) return old.task;
                if (recent.Count >= 64) recent.Clear();
                var task = run();
                recent[key] = (now, task);
                return task;
            }
        }

        internal static void Invalidate()
        {
            lock (recent) recent.Clear();
        }

        internal static async Task<int> Probe(string host, int port, bool ws,
            Func<string,int,int,CancellationToken,Task<int>> tcp)
        {
            using var limit = new CancellationTokenSource(2450);
            try
            {
                await slots.WaitAsync(limit.Token).ConfigureAwait(false);
                try
                {
                    if (!ws) return await tcp(host,port,1800,limit.Token).ConfigureAwait(false);
                    var watch = Stopwatch.StartNew();
                    using var socket = new ClientWebSocket();
                    socket.Options.Proxy = null;
                    await socket.ConnectAsync(new UriBuilder("wss", host, port, "/cmsocket/").Uri,
                        limit.Token).ConfigureAwait(false);
                    if (socket.State != WebSocketState.Open) return int.MaxValue;
                    socket.Abort();
                    return Math.Max(1, (int)watch.ElapsedMilliseconds);
                }
                finally { slots.Release(); }
            }
            catch (Exception ex) when (ex is not OutOfMemoryException) { return int.MaxValue; }
        }
    }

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

    // Only transport probes race. The caller connects a single SteamClient after selection.
    internal static class CmSelection
    {
        internal static int Score(int ms, bool ws, bool cached, int failures, bool automatic)
        {
            // A completed TLS + WebSocket upgrade carries more evidence than an open TCP port.
            int penalty = automatic && ws != (failures % 2 == 0) ? (ws ? 90 : 400) : 0;
            return ms + penalty - (cached && failures == 0 ? 55 : 0);
        }

        internal static async Task<int> Pick(IReadOnlyList<Task<int>> probes, Func<int,int,int> score,
            Func<int,bool> waitForWs = null)
        {
            var signals = new List<Task>();
            for (int i = 0; i < probes.Count; i++) signals.Add(probes[i]);
            int best = -1, cost = int.MaxValue;
            // Give other reachable nodes a short opportunity; a dead DNS entry cannot hold up login.
            Task window = null;
            Task limit = Task.Delay(2500);
            while (signals.Count > 0)
            {
                var deadline = window ?? limit;
                signals.Add(deadline);
                var next = await Task.WhenAny(signals).ConfigureAwait(false);
                signals.RemoveAt(signals.Count - 1);
                if (next == deadline || limit.IsCompleted) break;
                signals.Remove(next);
                if (next.Status != TaskStatus.RanToCompletion || ((Task<int>)next).Result == int.MaxValue) continue;
                if (window == null)
                {
                    int index = 0;
                    while (index < probes.Count && !ReferenceEquals(probes[index], next)) index++;
                    int wait = waitForWs != null && index < probes.Count && waitForWs(index) ? 500 : 180;
                    window = Task.WhenAny(limit, Task.Delay(wait));
                }
                if (signals.Count == 0) break;
            }
            for (int i = 0; i < probes.Count; i++)
            {
                var p = probes[i];
                if (!p.IsCompletedSuccessfully || p.Result == int.MaxValue) continue;
                int value = score(i,p.Result);
                if (value < cost) { best = i; cost = value; }
            }
            return best;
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
