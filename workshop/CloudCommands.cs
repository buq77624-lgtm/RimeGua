#if HEADLESS_WORKSHOP
using System;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Threading;
using System.Threading.Tasks;

namespace PortWorkshop
{
    internal static class CloudCommands
    {
        static CloudSaves current;
        internal static void Release() => current = null;
        static int running;
        internal static bool Busy => Volatile.Read(ref running) != 0;

        // The launcher never supplies a filesystem path, cloud URL or account credentials.
        internal static void Request(string ipc, JsonElement command, Func<bool> enabled)
        {
            if (!Guid.TryParseExact(command.GetProperty("req").GetString(),"N",out var req)) return;
            var args = command.Clone();
            ulong requester = Personal.OnlineUser;
            string path = Path.Combine(ipc,"cloud_" + req.ToString("N") + ".json");
            bool acquired = Interlocked.CompareExchange(ref running,1,0) == 0;
            _ = Task.Run(async () => {
                object response;
                try
                {
                    if (!acquired) throw new CloudError("正在处理另一项云存档任务，稍后请刷新");
                    if (!SteamAccess.FreshRequest(args.GetProperty("expires").GetString(),DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()))
                        throw new CloudError("请求已过期，请刷新");
                    if (!enabled() || requester <= 1 || requester != Personal.OnlineUser) throw new CloudError("请先连接 Steam 个人账号");
                    var previous = current;
                    current = null;
                    string cmd = args.GetProperty("cmd").GetString();
                    ulong user = requester;
                    if (cmd != "cloud_list" && cmd != "cloud_restore" && cmd != "cloud_upload" && cmd != "cloud_download")
                        throw new CloudError("未知云存档请求");
                    var storage = new SteamCloudTransport(() => enabled() && Personal.OnlineUser == user);
                    if (!await storage.OwnsGame())
                    {
                        response = new { denied = true, error = "Steam 未确认此账号拥有 RimWorld，已关闭云存档。请使用拥有本体的个人账号。" };
                    }
                    else if (cmd == "cloud_list")
                    {
                        string root = Directory.GetParent(ipc).FullName;
                        var next = new CloudSaves(Path.Combine(root,"home","unity3d",CloudSaves.Folder,"Saves"),storage,
                            operation => HeadlessInstall.WithGameFiles(Downloads.ModsFolder,operation));
                        var journal = next.journal = CloudJournal.Open(Session.PrivateDir,user);
                        var (ticket,rows) = await next.Compare();
                        response = new { ticket, account = Personal.Account, history = journal.History,
                            rows = rows.Select((p,i) => new {
                                index = i, name = p.Name, same = p.Same, restore = next.Recoverable(p),
                                local = p.Local?.Size ?? 0, localTime = p.Local?.Seconds ?? 0,
                                remote = p.Remote?.Size ?? 0, remoteTime = p.Remote?.Seconds ?? 0
                            }).ToArray() };
                        storage.CheckAccount();
                        current = next;
                    }
                    else
                    {
                        if (previous == null) throw new CloudError("清单已过期，请刷新");
                        string key = args.GetProperty("ticket").GetString();
                        previous.Validate(key);
                        int index = args.GetProperty("index").GetInt32();
                        if (cmd == "cloud_restore")
                            response = new { message = previous.Restore(key,index) };
                        else if (cmd == "cloud_upload" || cmd == "cloud_download")
                            response = new { message = await previous.Transfer(key,index,cmd == "cloud_upload") };
                        else throw new CloudError("未知云存档请求");
                    }
                }
                catch (CloudError e) { response = new { error = e.Message }; }
                catch (IOException) { response = new { error = "无法读写存档，请检查空间、文件和网络后刷新" }; }
                catch (Exception) { response = new { error = "Steam 传输未确认，请检查连接并刷新清单" }; }
                finally { if (acquired) Volatile.Write(ref running,0); }
                try
                {
                    File.WriteAllBytes(path + ".tmp",JsonSerializer.SerializeToUtf8Bytes(response));
                    File.Move(path + ".tmp",path,true);
                }
                catch (IOException) { }
            });
        }
    }
}
#endif
