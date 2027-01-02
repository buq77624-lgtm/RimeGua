// Offline exercise of the compiled host, with a private directory and no Steam session.
using System;
using System.IO;
using System.Reflection;
using System.Text.Json;
using PortMobile;

internal static class WorkshopSnapshotChecks
{
    static void Check(bool result) { if (!result) throw new Exception("snapshot assertion failed"); }

    static void Main(string[] args)
    {
        var type = Assembly.LoadFrom(Path.GetFullPath(args[0])).GetType("PortWorkshop.HeadlessHost", true);
        const BindingFlags flags = BindingFlags.Static | BindingFlags.NonPublic;
        var begin = (Func<Utf8JsonWriter>)type.GetMethod("BeginState",flags).CreateDelegate(typeof(Func<Utf8JsonWriter>));
        var commit = (Action<Utf8JsonWriter,bool>)type.GetMethod("PublishState",flags).CreateDelegate(typeof(Action<Utf8JsonWriter,bool>));
        string path = Path.Combine(args[1],"state.json");
        Check(!File.Exists(path));
        type.GetField("stateFile",flags).SetValue(null,path);
        void Publish(string item, bool force=false)
        {
            using var w = begin();
            w.WriteStartObject();
            w.WriteString("sessionState","Online");
            w.WriteStartArray("items");
            w.WriteStringValue(item);
            w.WriteEndArray();
            commit(w,force);
        }
        string Read()
        {
            using var doc = JsonDocument.Parse(File.ReadAllBytes(path));
            Check(doc.RootElement.GetProperty("updatedAt").GetInt64()>0);
            return doc.RootElement.GetProperty("items")[0].GetString();
        }
        int writes=0;
        var sentinel = new DateTime(2000,1,1,0,0,0,DateTimeKind.Utc);
        for (int i=0;i<80;i++)
        {
            Publish("测试",i%8==0);
            if (File.GetLastWriteTimeUtc(path)!=sentinel) writes++;
            Check(Read()=="测试");
            File.SetLastWriteTimeUtc(path,sentinel);
        }
        Check(writes==10);
        Publish("变更");
        Check(Read()=="变更");
        string large = new string('x',600000);
        Publish(large);
        Check(Read()==large);
        Publish("small");
        Check(Read()=="small");
        using (var held = File.Open(path+".tmp",FileMode.Create,FileAccess.Write,FileShare.None))
        {
            try { Publish("retry"); throw new Exception("expected sharing violation"); }
            catch (IOException) { }
        }
        Check(Read()=="small");
        Publish("retry");
        Check(Read()=="retry");
        Console.WriteLine("PASS idle 80 ticks / 10 writes, forced heartbeat, changed state, large to small, failed publish retry");
        for (int i=0;i<16;i++)
        {
            bool known=(i&1)!=0, auto=(i&2)!=0, forced=(i&4)!=0, verified=(i&8)!=0;
            Check(AtlasSafety.SkipReadback(known,auto,forced,verified)==(known && !forced && (!auto || verified)));
        }
        Console.WriteLine("PASS 16 atlas combinations including forced verification and uncached pages");
    }
}
