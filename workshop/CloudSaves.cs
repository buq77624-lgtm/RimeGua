#if HEADLESS_WORKSHOP
using System;
using System.Collections.Generic;
using System.IO;
using System.IO.Compression;
using System.Linq;
using System.Security.Cryptography;
using System.Text;
using System.Threading.Tasks;

namespace PortWorkshop
{
    internal sealed class CloudError : Exception
    {
        internal CloudError(string message) : base(message) { }
    }

    internal record SaveStamp(string Path, long Size, long Seconds, string Sha);
    internal record SavePair(string Name, SaveStamp Local, SaveStamp Remote, string Target)
    {
        internal bool Same => Local != null && Remote != null && Local.Sha == Remote.Sha && Local.Size == Remote.Size;
    }

    internal interface ICloudStorage
    {
        void CheckAccount();
        Task<List<SaveStamp>> List();
        Task Download(SaveStamp source, string destination);
        Task Upload(SaveStamp snapshot, string target, Func<Task> checkBeforeCommit);
    }

    // Each instance belongs to one account and one listing. Commands only select a row.
    internal sealed partial class CloudSaves
    {
        internal const string Folder = "Ludeon Studios/RimWorld by Ludeon Studios";
        internal const string DefaultRoot = "%WinAppDataLocalLow%" + Folder + "/Saves/";
        internal const long Limit = 512L * 1024 * 1024;
        static readonly StringComparer Names = StringComparer.OrdinalIgnoreCase;
        static readonly string[] Roots = {
            DefaultRoot, "%LinuxHome%.config/unity3d/" + Folder + "/Saves/", "%MacAppSupport%RimWorld/Saves/"
        };
        readonly string saves;
        readonly ICloudStorage storage;
        readonly Action<Action> withFiles;
        string ticket;
        long deadline;
        SavePair[] rows;

        internal CloudSaves(string saves, ICloudStorage storage, Action<Action> withFiles)
        {
            this.saves = saves;
            this.storage = storage;
            this.withFiles = withFiles;
        }

        internal static bool Safe(string name) =>
            name != null && name.Length > 4 && name.EndsWith(".rws", StringComparison.OrdinalIgnoreCase)
            && !name.StartsWith(".") && name.Trim() == name && Encoding.UTF8.GetByteCount(name) <= 255
            && name.IndexOfAny("/\\:*?\"<>|".ToCharArray()) < 0 && !name.Any(char.IsControl);

        internal static string RemoteName(string path)
        {
            string normalized = path.Replace('\\','/');
            foreach (var root in Roots)
            {
                int end = root.IndexOf('%',1) + 1;
                if (normalized.StartsWith(root.Insert(end,"/"), StringComparison.OrdinalIgnoreCase))
                    normalized = normalized.Remove(end,1);
                if (!normalized.StartsWith(root,StringComparison.OrdinalIgnoreCase)) continue;
                string name = normalized.Substring(root.Length);
                return Safe(name) ? name : null;
            }
            return null;
        }

        internal static string Join(string prefix, string file)
        {
            if (string.IsNullOrEmpty(prefix) || prefix.EndsWith("/") || prefix.EndsWith("\\"))
                return prefix + file;
            return prefix + (prefix.Contains('\\') && !prefix.Contains('/') ? "\\" : "/") + file;
        }

        static void Require(bool ok)
        {
            if (!ok) throw new CloudError("存档或清单已变化，请刷新后重新确认");
        }

        internal static SaveStamp Read(string path)
        {
            var f = new FileInfo(path);
            Require(f.Exists && f.LinkTarget == null);
            if (f.Length == 0 || f.Length > Limit)
                throw new CloudError("存档为空或超过 512 MiB，请先检查 " + f.Name);
            using var stream = File.OpenRead(path);
            string hash = Convert.ToHexString(SHA1.HashData(stream)).ToLowerInvariant();
            Require(stream.Length == f.Length);
            return new SaveStamp(f.Name, f.Length, new DateTimeOffset(f.LastWriteTimeUtc).ToUnixTimeSeconds(), hash);
        }

        void CheckDirectory()
        {
            // No links in any component below the app's external files directory.
            var dir = new DirectoryInfo(saves);
            for (int i = 0; i < 5; i++, dir = dir.Parent)
                Require(dir != null && dir.LinkTarget == null);
        }

        Dictionary<string,SaveStamp> Local(string only = null)
        {
            CheckDirectory();
            var result = new Dictionary<string,SaveStamp>(Names);
            if (!Directory.Exists(saves)) return result;
            foreach (var path in Directory.EnumerateFiles(saves))
            {
                string name = Path.GetFileName(path);
                if (!Safe(name) || (only != null && !Names.Equals(only,name))) continue;
                if (!result.TryAdd(name,Read(path))) throw new CloudError("本地存在仅大小写不同的同名存档，请先重命名");
            }
            return result;
        }

        async Task<Dictionary<string,SaveStamp>> Remote()
        {
            storage.CheckAccount();
            var files = await storage.List();
            storage.CheckAccount();
            var result = new Dictionary<string,SaveStamp>(Names);
            foreach (var item in files)
            {
                if (!item.Path.EndsWith(".rws",StringComparison.OrdinalIgnoreCase)) continue;
                var name = RemoteName(item.Path);
                if (name == null || item.Size <= 0 || item.Size > Limit || item.Sha?.Length != 40 ||
                    !result.TryAdd(name,item))
                    throw new CloudError("云端有未知路径、重名或异常存档，已停止同步。请通过 Steam 网页核对");
            }
            return result;
        }

        static string Root(Dictionary<string,SaveStamp> files)
        {
            var prefixes = files.Select(x => x.Value.Path.Substring(0,x.Value.Path.Length-x.Key.Length))
                .Distinct(Names).Take(2).ToArray();
            return prefixes.Length == 1 ? prefixes[0] : DefaultRoot;
        }

        internal async Task<(string ticket,SavePair[] rows)> Compare()
        {
            var remote = await Remote();
            var local = Local();
            string root = Root(remote);
            rows = local.Keys.Union(remote.Keys,Names).Select(name => {
                local.TryGetValue(name,out var l);
                remote.TryGetValue(name,out var r);
                return new SavePair(name,l,r,r?.Path ?? root + name);
            }).OrderBy(x => x.Same).ThenByDescending(x => Math.Max(x.Local?.Seconds ?? 0,x.Remote?.Seconds ?? 0))
                .ThenBy(x => x.Name,Names).ToArray();
            storage.CheckAccount();
            ticket = Guid.NewGuid().ToString("N");
            deadline = Environment.TickCount64 + 300000;
            return (ticket,rows);
        }

        internal static async Task CopyExact(Stream source, Stream output, long size, System.Threading.CancellationToken cancel = default)
        {
            Require(size > 0 && size <= Limit);
            byte[] buffer = new byte[65536];
            int n;
            while ((n = await source.ReadAsync(buffer,0,buffer.Length,cancel)) != 0)
            {
                size -= n;
                if (size < 0) throw new CloudError("下载超过声明大小");
                await output.WriteAsync(buffer,0,n,cancel);
            }
            if (size != 0) throw new CloudError("下载不完整");
        }

        internal static async Task Unpack(string archive, string destination, long size)
        {
            using var zip = ZipFile.OpenRead(archive);
            if (zip.Entries.Count != 1 || zip.Entries[0].Length != size)
                throw new CloudError("云存档压缩格式异常");
            using var input = zip.Entries[0].Open();
            using var output = File.Open(destination,FileMode.CreateNew);
            await CopyExact(input,output,size);
        }

        static void Verify(string path, SaveStamp expected)
        {
            var actual = Read(path);
            if (actual.Size != expected.Size || actual.Sha != expected.Sha) throw new CloudError("存档完整性校验失败");
        }

        async Task CheckRemote(SavePair pair)
        {
            var current = await Remote();
            current.TryGetValue(pair.Name,out var found);
            Require(found == pair.Remote && (found != null || Root(current)+pair.Name == pair.Target));
        }

        void CheckLocal(SavePair pair)
        {
            Local(pair.Name).TryGetValue(pair.Name,out var current);
            Require(current == pair.Local);
            storage.CheckAccount();
        }

        internal async Task<string> Transfer(string key, int index, bool upload)
        {
            Require(rows != null && key == ticket && Environment.TickCount64 <= deadline && index >= 0 && index < rows.Length);
            var pair = rows[index];
            rows = null;
            return await TransferPair(pair,upload);
        }

        async Task<string> TransferPair(SavePair pair, bool upload)
        {
            Require(!pair.Same && (upload ? pair.Local : pair.Remote) != null);
            await CheckRemote(pair);
            string token = Guid.NewGuid().ToString("N");
            string original = Path.Combine(saves,pair.Name);
            string downloaded = Path.Combine(saves,"."+token+".download");
            string snapshot = Path.Combine(saves,"."+token+".snapshot");
            bool conflict = pair.Local != null && pair.Remote != null;
            string suffix = Encoding.UTF8.GetByteCount(pair.Name) <= 200 ? "-" + pair.Name : ".rws";
            string backup = "Backup-" + DateTime.Now.ToString("yyyyMMdd-HHmmss") + "-" + token.Substring(0,8) + suffix;
            string previous = Path.Combine(saves,backup);
            try
            {
                withFiles(() => {
                    CheckLocal(pair);
                    Directory.CreateDirectory(saves);
                    if (upload || conflict)
                    {
                        File.Copy(original,snapshot);
                        Verify(snapshot,pair.Local);
                    }
                });
                if (!upload || conflict)
                {
                    await storage.Download(pair.Remote,downloaded);
                    Verify(downloaded,pair.Remote);
                    if (pair.Remote.Seconds > 0)
                        File.SetLastWriteTimeUtc(downloaded,DateTimeOffset.FromUnixTimeSeconds(pair.Remote.Seconds).UtcDateTime);
                    await CheckRemote(pair);
                }
                withFiles(() => {
                    CheckLocal(pair);
                    if (conflict)
                    {
                        File.Move(upload ? downloaded : snapshot,previous);
                        RememberBackup(backup,pair.Name,upload ? pair.Remote.Sha : pair.Local.Sha);
                    }
                    if (!upload) File.Move(downloaded,original,conflict);
                });
                if (upload)
                {
                    try
                    {
                        await storage.Upload(pair.Local with { Path = snapshot }, pair.Target, async () => {
                            await CheckRemote(pair);
                            withFiles(() => CheckLocal(pair));
                        });
                        var updated = await Remote();
                        Require(updated.TryGetValue(pair.Name,out var stored) && stored.Sha == pair.Local.Sha && stored.Size == pair.Local.Size);
                    }
                    catch (Exception)
                    {
                        throw new CloudError("上传未能确认，请刷新并核对云端版本" + (conflict ? "。旧云档已保留为 " + backup : ""));
                    }
                }
                if (journal != null)
                {
                    journal.Log((upload ? "上传 " : "下载 ") + pair.Name);
                }
                return (upload ? "已上传 " : "已下载 ") + pair.Name + (conflict ? "。旧版本已保留为 " + backup : "");
            }
            finally
            {
                foreach (var temp in new[] {snapshot,downloaded})
                    try { File.Delete(temp); } catch (IOException) { }
            }
        }
    }
}
#endif
