#if HEADLESS_WORKSHOP
using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text.Json;
using System.Threading.Tasks;

namespace PortWorkshop
{
    // Private, per-account state. Keep only digests, file names and bounded history, never file contents.
    internal sealed class CloudJournal
    {
        internal string file;
        public Dictionary<string,string[]> Backups { get; set; } = new(StringComparer.OrdinalIgnoreCase);
        public List<string> History { get; set; } = new();
        internal static CloudJournal Open(string dir, ulong user)
        {
            string path = Path.Combine(dir,"cloud-" + user + ".json");
            var j = File.Exists(path) ? JsonSerializer.Deserialize<CloudJournal>(File.ReadAllBytes(path)) : new CloudJournal();
            j.file = path;
            j.Backups = new(j.Backups,StringComparer.OrdinalIgnoreCase);
            return j;
        }

        internal void Save()
        {
            File.WriteAllBytes(file + ".tmp",JsonSerializer.SerializeToUtf8Bytes(this));
            File.Move(file + ".tmp",file,true);
        }

        internal void Log(string text)
        {
            History.Insert(0,DateTime.Now.ToString("MM-dd HH:mm") + "  " + text);
            if (History.Count > 30) History.RemoveRange(30,History.Count-30);
            Save();
        }
    }

    internal sealed partial class CloudSaves
    {
        internal CloudJournal journal;
        internal void Validate(string key)
        {
            storage.CheckAccount();
            Require(rows != null && ticket == key && Environment.TickCount64 <= deadline);
        }

        void RememberBackup(string backup,string original,string sha)
        {
            if (journal == null) return;
            journal.Backups[backup] = new[] { original,sha };
            journal.Save();
        }

        internal string Recoverable(SavePair pair)
        {
            if (pair.Local == null || !journal.Backups.TryGetValue(pair.Name,out var b) ||
                b.Length != 2 || b[1] != pair.Local.Sha || !Safe(b[0])) return "";
            return b[0];
        }

        internal string Restore(string key,int index)
        {
            Validate(key);
            Require(index >= 0 && index < rows.Length);
            var pair = rows[index];
            string target = Recoverable(pair);
            Require(Safe(target));
            var old = rows.FirstOrDefault(p => Names.Equals(p.Name,target)) ?? new SavePair(target,null,null,null);
            rows = null;
            string id = Guid.NewGuid().ToString("N");
            string tmp = Path.Combine(saves,"." + id + ".restore");
            string dest = Path.Combine(saves,old.Name);
            withFiles(() => {
                CheckLocal(pair);
                CheckLocal(old);
                try
                {
                    File.Copy(Path.Combine(saves,pair.Name),tmp);
                    Verify(tmp,pair.Local);
                    if (old.Local != null)
                    {
                        string copy = "Backup-" + id + ".rws";
                        File.Copy(dest,Path.Combine(saves,copy));
                        Verify(Path.Combine(saves,copy),old.Local);
                        RememberBackup(copy,old.Name,old.Local.Sha);
                    }
                    CheckLocal(old);
                    File.Move(tmp,dest,old.Local != null);
                }
                finally { File.Delete(tmp); }
            });
            journal.Log("本地恢复 " + target);
            return "已恢复 " + target + "，云端未改动";
        }

    }
}
#endif
