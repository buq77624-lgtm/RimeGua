using System;
using System.Collections.Generic;
using System.Diagnostics;
using System.IO;
using System.Reflection;
using System.Text;
using System.Xml.Linq;

namespace PortModPrep
{
	/// <summary>
	/// Standalone offline ModPrep v16 runner executed in the isolated ":modprep" service process
	/// from the Port17 Launcher. Calls v0.7.1 PortHooks.dll's exact ModPrepHost.Prepare() so newly
	/// imported PC modpacks are 100% precompiled and stamped before launching RimWorld.
	/// Usage: PortModPrep.dll <extDir> <mode:active|all> <force:0|1>
	/// </summary>
	internal static class Program
	{
		public static int Main(string[] args)
		{
			if (args.Length < 1)
			{
				Console.Error.WriteLine("[modprep] missing extDir");
				return 1;
			}
			string ext = args[0];
			string mode = args.Length >= 2 ? args[1] : "active";
			bool force = args.Length >= 3 && args[2] == "1";

			string setupDir = Path.Combine(ext, "setup");
			string gameDir = Path.Combine(ext, "game");
			string modsDir = Path.Combine(gameDir, "Mods");
			string progressPath = Path.Combine(setupDir, "modprep-progress.txt");
			string resultPath = Path.Combine(setupDir, "modprep-result.txt");
			string cancelPath = Path.Combine(setupDir, "modprep-cancel");

			try
			{
				Directory.CreateDirectory(setupDir);
				if (File.Exists(cancelPath)) File.Delete(cancelPath);
				WriteText(progressPath, "0/0|正在初始化离线预编译引擎...|0|0|0");

				string hooksPath = Path.Combine(gameDir, "PortHooks.dll");
				if (!File.Exists(hooksPath))
				{
					WriteText(resultPath, "error\n未找到 PortHooks.dll，请先启动一次游戏完成内核解压。");
					return 2;
				}

				Assembly hooksAsm = Assembly.LoadFrom(hooksPath);
				Type modPrepType = hooksAsm.GetType("ModPrep");
				Type hostType = hooksAsm.GetType("PortHooks.ModPrepHost");
				if (modPrepType == null || hostType == null)
				{
					WriteText(resultPath, "error\n当前 PortHooks.dll 不包含 ModPrep 入口。");
					return 3;
				}
				MethodInfo isPreparedFn = modPrepType.GetMethod("IsPrepared", BindingFlags.Public | BindingFlags.Static);
				MethodInfo inventoryFn = modPrepType.GetMethod("PreparedInventory", BindingFlags.Public | BindingFlags.Static);
				MethodInfo prepareFn = hostType.GetMethod("Prepare", BindingFlags.Public | BindingFlags.Static);
				MethodInfo releaseFn = hostType.GetMethod("Release", BindingFlags.Public | BindingFlags.Static);
				FieldInfo stampField = modPrepType.GetField("StampName", BindingFlags.Public | BindingFlags.Static);
				string stampName = stampField != null ? (string)stampField.GetRawConstantValue() : ".port17-prepared";

				if (isPreparedFn == null || prepareFn == null)
				{
					WriteText(resultPath, "error\n未找到 ModPrep.Prepare 方法。");
					return 4;
				}

				var sw = Stopwatch.StartNew();
				var targetDirs = CollectTargetModDirs(ext, modsDir, mode, cancelPath);
				long scanMs = sw.ElapsedMilliseconds;
				long lastProgressMs = scanMs;
				bool tightHeap = !string.IsNullOrEmpty(Environment.GetEnvironmentVariable("DOTNET_GCHeapHardLimit"));
				int gcEveryMods = tightHeap ? 4 : 12;
				long gcEveryDllBytes = tightHeap ? (8L << 20) : (24L << 20);
				int total = targetDirs.Count;
				int prepped = 0, skipped = 0, failed = 0, incompatible = 0;
                var failures = new List<string>();
				long dllBytesSinceGc = 0;

				for (int i = 0; i < total; i++)
				{
					if (File.Exists(cancelPath))
					{
						File.Delete(cancelPath);
						WriteText(resultPath, $"ok\n已中止离线预编译：已完成 {prepped} 个，命中缓存 {skipped} 个，耗时 {sw.Elapsed.TotalSeconds:F1} 秒。");
						return 0;
					}
					var target = targetDirs[i];
					string dir = target.Root;
					string folderName = Path.GetFileName(dir);
					try
					{
						if (target.ScanFailure != null) throw new IOException("无法读取模组目录", target.ScanFailure);
						string pid = target.Id;
						if (pid == "zetrith.prepatcher" || pid == "prepatcher")
						{
							incompatible++;
							Console.WriteLine("[modprep] skipped 1.6 Mono-only mod: " + folderName + " (" + pid + ")");
							continue;
						}
						if (force)
						{
							string st = Path.Combine(dir, stampName);
							if (File.Exists(st)) File.Delete(st);
						}
						bool already = !force && (inventoryFn != null
							? (bool)inventoryFn.Invoke(null, new object[] { dir, target.Files })
							: (bool)isPreparedFn.Invoke(null, new object[] { dir }));
						if (already)
						{
							skipped++;
						}
						else
						{
							WriteText(progressPath, $"{i}/{total}|正在预编译：{folderName}|{prepped}|{skipped}|{sw.ElapsedMilliseconds}");
							long modDllBytes = 0;
							foreach (string file in target.Files) modDllBytes += new FileInfo(file).Length;
							Action<string> logger = line => Console.WriteLine("[modprep] " + line);
							object report = prepareFn.Invoke(null, new object[] { dir, logger });
                            var problems = report?.GetType().GetMethod("ProblemsThatMatter")?.Invoke(report, new object[] { new Version(1, 7) }) as List<string>;
                            if (problems != null && problems.Count > 0)
                            {
                                File.Delete(Path.Combine(dir, stampName));
                                throw new IOException(problems[0]);
                            }
                            if (!(bool)isPreparedFn.Invoke(null, new object[] { dir }))
                                throw new IOException("预编译记录回读失败");
							prepped++;
							dllBytesSinceGc += modDllBytes;
							if (prepped % gcEveryMods == 0 || dllBytesSinceGc >= gcEveryDllBytes)
							{
								dllBytesSinceGc = 0;
								ReleaseAndTrim(releaseFn, aggressive: false);
							}
						}
					}
					catch (Exception ex)
					{
						failed++;
                        if (failures.Count < 5) failures.Add(folderName);
						Exception inner = ex is TargetInvocationException tie && tie.InnerException != null ? tie.InnerException : ex;
						Console.Error.WriteLine("[modprep] failed on " + folderName + ": " + inner.GetType().Name + ": " + inner.Message);
						if (inner is OutOfMemoryException)
						{
							dllBytesSinceGc = 0;
							ReleaseAndTrim(releaseFn, aggressive: true);
						}
					}
					if (sw.ElapsedMilliseconds - lastProgressMs >= 250 || i + 1 == total)
					{
						lastProgressMs = sw.ElapsedMilliseconds;
						WriteText(progressPath, $"{i + 1}/{total}|已处理：{folderName}|{prepped}|{skipped}|{sw.ElapsedMilliseconds}");
					}
				}

				if (prepped + failed > 0) ReleaseAndTrim(releaseFn, aggressive: false);

				Console.WriteLine($"[modprep] inventory={scanMs}ms total={sw.ElapsedMilliseconds}ms mods={total} cached={skipped} prepared={prepped} failed={failed}");
				var sb = new StringBuilder();
				sb.Append(failed > 0 || incompatible > 0 ? "partial\n" : "ok\n")
                    .Append(mode == "all" ? "全部模组" : "已启用模组")
                    .Append(" · 新处理 ").Append(prepped)
					.Append(" 个，已命中 v16 缓存 ").Append(skipped).Append(" 个");
				if (incompatible > 0) sb.Append("，已跳过 1.6 Mono 专用不兼容模组（如 Prepatcher）").Append(incompatible).Append(" 个");
				if (failed > 0) sb.Append("，跳过异常 ").Append(failed).Append(" 个");
				sb.Append("，耗时 ").Append(sw.Elapsed.TotalSeconds.ToString("F1")).Append(" 秒。");
				if (failures.Count > 0) sb.Append("未完成：").Append(string.Join("、", failures));
				WriteText(resultPath, sb.ToString());
				return 0;
			}
			catch (OperationCanceledException)
			{
				WriteText(resultPath, "ok\n已中止离线预编译。");
				return 0;
			}
			catch (Exception e)
			{
				Console.Error.WriteLine("[modprep] fatal: " + e);
				WriteText(resultPath, "error\n离线预编译异常：" + e.Message);
				return 5;
			}
		}

		private sealed class Target
		{
			internal string Root;
			internal string Id;
			internal Exception ScanFailure;
			internal readonly List<string> Files = new List<string>();
		}

		private static List<Target> CollectTargetModDirs(string ext, string modsDir, string mode, string cancelPath)
		{
			var result = new List<Target>();
			if (!Directory.Exists(modsDir)) return result;

			HashSet<string> activeIds = null;
			if (string.Equals(mode, "active", StringComparison.OrdinalIgnoreCase))
			{
				string cfg = Path.Combine(ext, "home", "unity3d", "Ludeon Studios", "RimWorld by Ludeon Studios", "Config", "ModsConfig.xml");
				activeIds = ReadActiveIds(cfg);
                if (activeIds.Count == 0) throw new IOException("未读到已启用列表，请保存排序或选择全部预编译。");
			}

			foreach (string dir in Directory.GetDirectories(modsDir))
			{
				string name = Path.GetFileName(dir);
				if (string.IsNullOrEmpty(name) || name.StartsWith(".")) continue;

				if (File.Exists(cancelPath)) throw new OperationCanceledException();
				var target = new Target { Root = dir };
				if (activeIds != null)
				{
					target.Id = NormalizePkgId(ReadPackageId(dir));
					if (!activeIds.Contains(target.Id)) continue;
				}
				try { VisitAssemblies(dir, 0, target.Files); }
				catch (Exception ex) when (ex is IOException || ex is UnauthorizedAccessException)
				{
					// One unreadable mod must not prevent all other mods from preparing.
					target.ScanFailure = ex;
				}
				if (target.ScanFailure == null && target.Files.Count == 0) continue;
				target.Id ??= NormalizePkgId(ReadPackageId(dir));
				result.Add(target);
			}
			result.Sort((a,b) => StringComparer.OrdinalIgnoreCase.Compare(a.Root, b.Root));
			return result;
		}

		private static string NormalizePkgId(string id)
		{
			if (string.IsNullOrWhiteSpace(id)) return "";
			string s = id.Trim().ToLowerInvariant();
			if (s.EndsWith("_steam", StringComparison.Ordinal)) s = s.Substring(0, s.Length - 6);
			return s;
		}

		private static HashSet<string> ReadActiveIds(string xmlPath)
		{
			var set = new HashSet<string>(StringComparer.OrdinalIgnoreCase);
			try
			{
				var doc = XDocument.Load(xmlPath);
				var active = doc.Root?.Element("activeMods");
				if (active != null)
				{
					foreach (var li in active.Elements("li"))
					{
						string v = NormalizePkgId(li.Value);
						if (v.Length > 0) set.Add(v);
					}
				}
			}
			catch { }
			return set;
		}

		private static string ReadPackageId(string modDir)
		{
			string about = null;
            foreach (string rel in new[] { "About/About.xml", "about/about.xml", "About/about.xml", "about/About.xml" })
            {
                string candidate = Path.Combine(modDir, rel);
                if (File.Exists(candidate)) { about = candidate; break; }
            }
            if (about == null) return null;
			try
			{
				var doc = XDocument.Load(about);
				foreach (var el in doc.Root.Elements())
				{
					if (string.Equals(el.Name.LocalName, "packageId", StringComparison.OrdinalIgnoreCase))
					{
						return (el.Value ?? "").Trim();
					}
				}
			}
			catch { }
			return null;
		}

        // Match the launcher's candidate folders, including third-party version layouts.
        private static bool IsModAssembly(string path) =>
            path.EndsWith(".dll", StringComparison.OrdinalIgnoreCase) ||
            path.EndsWith(".rimunity", StringComparison.OrdinalIgnoreCase);

        // Directory and assembly discovery share one enumeration. Never descend into
        // texture trees or RimUnity's private runtime.
        private static void VisitAssemblies(string folder, int depth, List<string> files)
        {
            if (depth > 6) return;
            foreach (FileSystemInfo entry in new DirectoryInfo(folder).EnumerateFileSystemInfos()) {
                if (entry is FileInfo) {
                    if (!entry.Name.StartsWith(".") && IsModAssembly(entry.Name)) files.Add(entry.FullName);
                    continue;
                }
                string n = entry.Name.ToLowerInvariant();
                if (n.StartsWith(".") || n=="textures" || n=="languages" || n=="sounds" ||
                    n=="defs" || n=="patches" || n=="source" || n=="about" ||
                    (n=="rimunityruntime" && File.Exists(Path.Combine(entry.FullName,"runtime.json")))) continue;
                VisitAssemblies(entry.FullName, depth+1, files);
            }
        }

		private static void ReleaseAndTrim(MethodInfo releaseFn, bool aggressive)
		{
			if (releaseFn != null)
			{
				try { releaseFn.Invoke(null, null); } catch { }
			}
			try
			{
				if (aggressive)
				{
					GC.Collect(GC.MaxGeneration, GCCollectionMode.Forced, blocking: true, compacting: true);
					GC.WaitForPendingFinalizers();
					GC.Collect(GC.MaxGeneration, GCCollectionMode.Forced, blocking: true, compacting: true);
				}
				else
				{
					GC.Collect(GC.MaxGeneration, GCCollectionMode.Optimized, blocking: false);
				}
			}
			catch { }
		}

		private static void WriteText(string path, string text)
		{
			try
            {
                string tmp = path + ".writing";
                File.WriteAllText(tmp, text, new UTF8Encoding(false));
                File.Move(tmp, path, true);
            }
            catch (Exception e) { Console.Error.WriteLine("[modprep] " + e.Message); }
		}
	}
}
