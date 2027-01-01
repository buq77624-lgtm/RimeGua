// Build with mobile/AtlasSafety.cs, hooks/AstcCache.cs, System.IO.Hashing.
// Arguments are the built PortHooks.dll and an empty temporary cache directory.
using System;
using System.Collections.Generic;
using System.IO;
using System.Reflection;
using System.Threading.Tasks;
using PortHooks;
using PortMobile;

internal static class TextureSafetyChecks
{
	private static int checks;
	private static void Expect(bool ok, string name)
	{
		if (!ok) throw new Exception(name);
		checks++;
	}

	private static void Layout()
	{
		Expect(AtlasSafety.CanRead(8192, 4096, 4, true), "standard atlas");
		Expect(!AtlasSafety.CanRead(8, 8, 4, true), "2x2 and 1x1 BC tail");
		Expect(AtlasSafety.CanRead(8, 8, 4, false), "RGBA tail");
		Expect(!AtlasSafety.CanRead(12, 8, 2, true), "6x4 requires padded row");
		Expect(!AtlasSafety.CanRead(7, 8, 1, true), "odd BC width");
		Expect(!AtlasSafety.CanRead(0, 8, 1, false) && !AtlasSafety.CanRead(8, 8, 32, false), "out of range");
		Expect(!AtlasSafety.CanRead(65536, 65536, 1, true), "size overflow");
		int mismatches = 0;
		for (int w = 1; w <= 128; w++)
		for (int h = 1; h <= 128; h++)
		{
			bool fits = true;
			for (int i = 0; i < 8; i++)
			{
				int x = Math.Max(1,w>>i), y = Math.Max(1,h>>i);
				fits &= x*y == ((x+3)/4)*((y+3)/4)*16;
				if (fits != AtlasSafety.CanRead(w,h,i+1,true)) mismatches++;
			}
		}
		Expect(mismatches == 0, "block copy geometry");
		var file = new [] {new byte[64], new byte[16]};
		var gpu = new [] {new byte[128], new byte[64], new byte[16]};
		gpu[1][16] = 11;
		Expect(AtlasSafety.Matches(gpu,file,8,8,2), "reuse ignores tail");
		gpu[1][15] = 11;
		Expect(!AtlasSafety.Matches(gpu,file,8,8,2), "detect last-byte difference");
		file[1] = new byte[15];
		Expect(!AtlasSafety.Complete(file,8,8,2,true), "short level");
		file[1] = null;
		Expect(!AtlasSafety.Matches(gpu,file,8,8,2), "missing level");
		Expect(!AtlasSafety.Complete(null,8,8,2,true), "failed readback");
		Console.WriteLine("OK 131072 compressed readback geometries, incomplete levels and stale tails");
	}

	private static void Codec()
	{
		var levels = new [] {new byte[64],new byte[16],new byte[16],new byte[16]};
		levels[0][32] = 99;
		using var stream = new MemoryStream();
		using var output = new BinaryWriter(stream);
		AstcCache.Write(output, 5, 7, 8, true, levels);
		byte[] encoded = stream.ToArray();
		Expect(encoded.Length == 140, "encoded size");
		bool Valid(byte[] data, ulong key = 5)
		{
			try
			{
				using var reader = new BinaryReader(new MemoryStream(data));
				byte[][] read = AstcCache.Read(reader, key, 7, 8, 4, out bool srgb);
				return srgb && read.Length == 4 && read[0][32] == 99;
			}
			catch (InvalidDataException) { return false; }
			catch (EndOfStreamException) { return false; }
		}
		Expect(Valid(encoded), "round trip");
		Expect(!Valid(encoded,6), "wrong cache entry");
		for (int i=0; i<encoded.Length; i++)
		{
			byte[] copy = (byte[])encoded.Clone();
			copy[i] ^= 1;
			Expect(!Valid(copy), "byte corruption " + i);
			Expect(!Valid(encoded.AsSpan(0,i).ToArray()), "truncation " + i);
		}
		var old = encoded.AsSpan(0,encoded.Length-8).ToArray();
		old[3] = (byte)'1';
		Expect(Valid(old), "ASC1 compatibility");
		Array.Resize(ref old,old.Length+1);
		Expect(!Valid(old), "trailing bytes");
		levels[1] = new byte[12];
		try { AstcCache.Write(output, 5, 7, 8, true, levels); throw new Exception("accepted partial write"); }
		catch (InvalidDataException) {}
		Console.WriteLine("OK ASC1/ASC2, key mismatch, 140 mutations and 140 truncations");
	}

	private static void Store(string assembly, string dir)
	{
		var type = Assembly.LoadFrom(Path.GetFullPath(assembly)).GetType("PortHooks.Astc",true);
		const BindingFlags flags = BindingFlags.Static|BindingFlags.NonPublic;
		object Call(string name, params object[] args) => type.GetMethod(name,flags).Invoke(null,args);
		long Total() => (long)type.GetField("cacheBytes",flags).GetValue(null);
		ulong key = 10;
		var gate = type.GetField("publishGate",flags).GetValue(null);
		var tickets = (Dictionary<ulong,object>)type.GetField("atlasWrites",flags).GetValue(null);
		type.GetField("cacheDir",flags).SetValue(null,dir);
		string file = Path.Combine(dir,key.ToString("x16")+".astc");
		bool Read() => (bool)Call("TryRead", key, 8, 8, 2, null, false);
		var levels = new [] {new byte[64],new byte[16]};
		Call("WriteAtlas",key,8,8,true,levels,false);
		Expect(Read() && Total()==108, "published");
		type.GetField("cacheLimit",flags).SetValue(null,108L);
		levels[0][5] = 8;
		Call("WriteAtlas",key,8,8,true,levels,false);
		Expect(Read() && Total()==108 && File.ReadAllBytes(file)[25]==8,"repair at quota");
		byte[] bytes = File.ReadAllBytes(file);
		bytes[47] ^= 3;
		File.WriteAllBytes(file,bytes);
		Expect(!Read() && !File.Exists(file) && Total()==0,"bad data discarded exactly once");
		Expect(!Read() && Total()==0,"repeat miss");
		object stale = new object();
		lock(gate) tickets[key] = stale;
		Call("Forget",key);
		Call("Write",key,8,8,true,levels,stale);
		Expect(!File.Exists(file) && Total()==0,"late writer cannot resurrect a dropped page");
		lock(gate) tickets[key] = stale;
		Call("WriteAtlas",key,8,8,true,levels,false);
		Call("Write",key,8,8,true,new [] {new byte[64],new byte[16]},stale);
		Expect(Read() && File.ReadAllBytes(file)[25]==8 && Total()==108,"repair wins over old writer");
		Call("Forget",key);
		Parallel.For(0,16,i => Call("WriteAtlas",(ulong)(100+i),8,8,true,levels,false));
		Expect(Total()==108 && Directory.GetFiles(dir,"*.astc").Length==1, "quota is atomic");
		Expect(Directory.GetFiles(dir,"*.tmp").Length==0 && tickets.Count==0,"no dangling writes");
		Console.WriteLine("OK PortHooks quota, atomic publication, rejection and stale writes");
	}

	public static void Main(string[] args)
	{
		Layout();
		Codec();
		Store(args[0],args[1]);
		Console.WriteLine("PASS " + checks + " checks");
	}
}
