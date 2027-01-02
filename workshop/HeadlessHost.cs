using System;
using System.Collections;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Text;
using System.Text.Json;
using System.Text.RegularExpressions;
using System.Threading;
using PortHooks;
#if !UPDATE_TEST
using QRCoder;
#endif

namespace PortWorkshop
{
	/// <summary>
	/// Validates the local update source under the game-files lock before preparing and publishing mods.
	/// </summary>
	internal static class HeadlessInstall
	{
		private static readonly object installGate = new object();

        internal static string Root(string mods) => Directory.GetParent(Path.GetFullPath(mods).TrimEnd(Path.DirectorySeparatorChar)).Parent.FullName;

        // Other processes own this byte while loading the game, switching versions or running ModPrep.
        internal static string Installation(string mods)
        {
            string root = Root(mods);
            string registry = Path.Combine(root,"versions","registry.json");
            string version = Path.Combine(root,"game","Version.txt");
            string active="";
            if(File.Exists(registry)) {
                using var doc=JsonDocument.Parse(File.ReadAllBytes(registry));
                if(doc.RootElement.TryGetProperty("activeId", out var id)) active=id.GetString();
            }
            return active+"|"+(File.Exists(version)?File.ReadAllText(version).Trim():"");
        }

        private static FileStream TryLease(string mods)
        {
            var lease = new FileStream(Path.Combine(Root(mods),".game-files.lock"),FileMode.OpenOrCreate,FileAccess.ReadWrite,FileShare.ReadWrite);
            try { lease.Lock(0,1); return lease; }
            catch (IOException e) when ((e.HResult & 65535) == 11 || (e.HResult & 65535) == 13 || (e.HResult & 65535) == 33)
            {
                lease.Dispose();
                return null;
            }
            catch { lease.Dispose(); throw; }
        }

        internal static void WithGameFiles(string mods, Action operation)
        {
            lock (installGate)
            {
                using var lease = TryLease(mods);
                if (lease == null) throw new IOException("游戏文件正被使用");
                operation();
            }
        }

        // All replaces happen within the same filesystem. Old files are outside Mods.
        private static void Publish(string folder, string target, string root)
        {
            string cache = Path.Combine(root,"launcher","workshop-previous");
            Directory.CreateDirectory(cache);
            string token = Guid.NewGuid().ToString("N");
            string next = Path.Combine(cache,token+".new");
            string backup = Path.Combine(cache,token+".old");
            string journal = Path.Combine(cache,"pending");
            if (File.Exists(journal)) throw new IOException("上次安装中断，请先重新打开启动器恢复");
            try {
                MoveDirectoryCrossSafe(folder,next);
                if (!Directory.Exists(target)) { Directory.Move(next,target); return; }
                string name=Path.GetFileName(target);
                if (name.StartsWith(".")) throw new IOException("模组目录无效");
                if (name.IndexOfAny(new[]{'\n','\r'})>=0) throw new IOException("模组目录名称无效");
                File.WriteAllLines(journal+".tmp",new[]{token,name});
                File.Move(journal+".tmp",journal);
                try {
                    Directory.Move(target,backup);
                    Directory.Move(next,target);
                } catch {
                    if (!Directory.Exists(target) && Directory.Exists(backup)) Directory.Move(backup,target);
                    if (Directory.Exists(target)) File.Delete(journal);
                    throw;
                }
                File.Move(journal,Path.Combine(cache,token+".info"));
            } finally {
                if (Directory.Exists(next)) Directory.Delete(next,true);
            }
        }

		public static bool Install(string stage, string modsRoot, Version gameVersion, string expectedInstall, ulong workshopId, string nonce, out string problems)
		{
			problems = "";
			try
			{
				var found = new List<string>();
				FindMods(stage, 0, found);
				if (found.Count == 0)
				{
					problems = "未找到有效模组（缺少 About/About.xml）";
					return false;
				}


				lock (installGate)
				{
					using var lease = TryLease(modsRoot);
                    if (lease == null) { problems = "RG_BUSY"; return false; }
                    string root=Root(modsRoot);
                    if (Directory.Exists(Path.Combine(root,"versions",".switch-pending"))) throw new IOException("请先恢复游戏版本");
                    if(Installation(modsRoot)!=expectedInstall) throw new IOException("下载期间已切换本体，原模组未更改，请确认版本后重试");
                    Directory.CreateDirectory(modsRoot);
                    if (nonce!=null && found.Count!=1) throw new IOException("首次绑定仅支持单个模组");
                    var batch=new HashSet<string>(found.Select(UpdateTarget.Package));
                    if (batch.Count!=found.Count) throw new IOException("条目中存在重复的 packageId");
                    var targets=found.ToDictionary(folder=>folder,folder=>UpdateTarget.Resolve(modsRoot,folder,workshopId,nonce,batch));
                    foreach (string folder in found)
                    {
                        AboutFile(folder,true);
                        File.Delete(Path.Combine(folder,UpdateTarget.Choice));
                        File.Delete(Path.Combine(folder,UpdateTarget.Source));
                        string receipt=Path.Combine(stage,workshopId.ToString(),".workshop");
                        if (Path.GetDirectoryName(receipt)!=folder) File.Copy(receipt,Path.Combine(folder,".workshop"),true);
                        string target=targets[folder];
                        string shown=workshopId.ToString();
                        if (target == null)
                        {
							target = Path.Combine(modsRoot, Path.GetFileName(folder));
							for (int n = 2; Directory.Exists(target); n++)
							{
								target = Path.Combine(modsRoot, Path.GetFileName(folder) + "_" + n);
							}
						}

                        Version v=gameVersion ?? new Version(1,7);
                        if (PortPlatform.HasModAssemblies(folder,v.Major,v.Minor))
                        {
                            string report=PortPlatform.PrepareModFolder(folder,v.Major,v.Minor,out string[] errors);
                            Console.WriteLine("[workshop-host] prep " + shown + ": " + report);
                            if (errors!=null && errors.Length>0)
                                throw new IOException("预编译失败，已保留原模组 · " + string.Join("; ",errors.Take(2)));
                        }
                        Publish(folder,target,root);
					}
					try
					{
						PortPlatform.ReleaseModPrep();
					}
					catch (Exception)
					{
					}
				}

				return true;
			}
			catch (Exception e)
			{
				try { PortPlatform.ReleaseModPrep(); } catch { }
                problems = e.Message;
				Console.WriteLine("[workshop-host] install failed: " + e);
				return false;
			}
		}

		private static void FindMods(string folder, int depth, List<string> into)
		{
			if (AboutFile(folder, false) != null)
			{
				into.Add(folder);
				return;
			}
			if (depth < 3 && Directory.Exists(folder))
			{
				foreach (string inside in Directory.GetDirectories(folder))
				{
					FindMods(inside, depth + 1, into);
				}
			}
		}

		private static string AboutFile(string folder, bool fixSpelling)
		{
			string expected = Path.Combine(folder, "About", "About.xml");
			if (File.Exists(expected)) return expected;
			string about = Lookup(folder, "About", true);
			string file = about == null ? null : Lookup(about, "About.xml", false);
			if (file == null || !fixSpelling) return file;
			if (Path.GetFileName(file) != "About.xml") File.Move(file, Path.Combine(about, "About.xml"));
			if (Path.GetFileName(about) != "About") Directory.Move(about, Path.Combine(folder, "About"));
			return expected;
		}

		private static string Lookup(string parent, string wanted, bool dir)
		{
			try
			{
				IEnumerable<string> entries = dir ? Directory.EnumerateDirectories(parent) : Directory.EnumerateFiles(parent);
				return entries.FirstOrDefault(e => Path.GetFileName(e).Equals(wanted, StringComparison.OrdinalIgnoreCase));
			}
			catch (Exception)
			{
				return null;
			}
		}

		private static void MoveDirectoryCrossSafe(string src, string dst)
		{
			try
			{
				Directory.Move(src, dst);
			}
			catch (IOException)
			{
				CopyDirectory(src, dst);
				Directory.Delete(src, true);
			}
		}

		private static void CopyDirectory(string src, string dst)
		{
			Directory.CreateDirectory(dst);
			foreach (string file in Directory.GetFiles(src))
				File.Copy(file, Path.Combine(dst, Path.GetFileName(file)), true);
			foreach (string sub in Directory.GetDirectories(src))
				CopyDirectory(sub, Path.Combine(dst, Path.GetFileName(sub)));
		}
	}

#if !UPDATE_TEST
	/// <summary>
	/// Standalone headless Steam Workshop service entry point running inside ":workshop" CoreCLR process.
	/// Commands, session state and cloud replies are private. Public catalog and queue paths stay unchanged.
	/// </summary>
	internal static class HeadlessHost
	{
		private static string ipcDir;
		private static string stateFile;
        private static string privateIpc;
        private static string releaseAck = "";
		private static volatile bool personalMode;
        private static bool rememberOnSuccess;
        private static string ModeFile => Path.Combine(Session.PrivateDir,"start-mode");
        private static void RememberMode(bool personal)
        {
            rememberOnSuccess = false;
            try {
                SteamMode.Save(Session.PrivateDir,personal);
            } catch (Exception ex) when (ex is IOException || ex is UnauthorizedAccessException) {
                try { File.Delete(ModeFile); } catch (Exception) {}
                accountNotice = "无法保存下次启动的登录方式";
            }
        }

        private static void RestoreMode()
        {
            try {
                if (SteamMode.Restore(Session.PrivateDir,SteamAccess.Blocked(Session.PrivateDir))) {
                    personalMode = true;
                    Personal.Start();
                }
            } catch (Exception ex) when (ex is IOException || ex is UnauthorizedAccessException) {
                accountNotice = "无法读取登录偏好，已使用匿名连接";
            }
        }
		private static string accountNotice = "";
		private static WorkshopQueue queue;
		private static volatile bool shutdownRequested;

		private static string lastQrUrl = "";
		private static int cachedQrSize;
		private static string cachedQrBits = "";
		// Only the host pump publishes state. Compare the UTF-8 payload before adding its
		// heartbeat timestamp. Keep the previous buffer intact until the rename succeeds.
		private static System.Buffers.ArrayBufferWriter<byte> nextState = new();
		private static System.Buffers.ArrayBufferWriter<byte> previousState = new();
		private static int previousLength = -1;

		private static Utf8JsonWriter BeginState()
		{
			nextState.Clear();
			return new Utf8JsonWriter(nextState);
		}

		private static void PublishState(Utf8JsonWriter writer, bool force)
		{
			writer.Flush();
			int length = nextState.WrittenCount;
			if (!force && length == previousLength &&
				nextState.WrittenSpan.SequenceEqual(previousState.WrittenSpan.Slice(0, length))) return;
			writer.WriteNumber("updatedAt", DateTimeOffset.UtcNow.ToUnixTimeMilliseconds());
			writer.WriteEndObject();
			writer.Flush();
			string tmp = stateFile + ".tmp";
			File.WriteAllBytes(tmp, nextState.WrittenSpan);
			File.Move(tmp, stateFile, true);
			previousLength = length;
			(nextState, previousState) = (previousState, nextState);
			// Don't pin the buffers of a large collection after it leaves the queue.
			if (nextState.Capacity > 262144 && length < nextState.Capacity / 4)
				nextState = new System.Buffers.ArrayBufferWriter<byte>();
		}

		public static void MarkModsDirty()
		{
			try
			{
				if (!string.IsNullOrEmpty(ipcDir))
				{
					Directory.CreateDirectory(ipcDir);
			foreach (var result in Directory.GetFiles(ipcDir, "browse_*.json*"))
				try { File.Delete(result); } catch (IOException) {}
					File.WriteAllText(Path.Combine(ipcDir, "mods_dirty"), DateTimeOffset.UtcNow.ToUnixTimeMilliseconds().ToString());
				}
			}
			catch (Exception)
			{
			}
		}

		public static int Main(string[] args)
		{
			if (args == null || args.Length < 1 || string.IsNullOrWhiteSpace(args[0]))
			{
				Console.Error.WriteLine("[workshop-host] missing extDir");
				return 1;
			}

			string extDir = args[0];
			ipcDir = Path.Combine(extDir, "workshop_ipc");
			privateIpc = Directory.CreateDirectory(Path.Combine(Session.PrivateDir,"ipc")).FullName;
            stateFile = Path.Combine(privateIpc, "state.json");
			Directory.CreateDirectory(ipcDir);

			// Retire only transient data from the old external mailbox. Never execute old commands.
            foreach (string name in new[] { "state.json", "state.json.tmp" })
                try { File.Delete(Path.Combine(ipcDir,name)); } catch (IOException) { } catch (UnauthorizedAccessException) { }
            foreach (string dir in new[] { ipcDir, privateIpc })
            foreach (string stale in Directory.GetFiles(dir, "cloud_*.json*"))
				try { File.Delete(stale); } catch (IOException) { }
			queue = new WorkshopQueue(ipcDir);
			Downloads.ModsFolder = Path.Combine(extDir, "game", "Mods");
			Downloads.GameVersion = ReadGameVersion(Path.Combine(extDir, "game", "Version.txt"));
			LoadAndApplyNetConfig(ipcDir);
            PollNetwork();

			Console.WriteLine("[workshop-host] started for " + Downloads.ModsFolder + " (ver " + Downloads.GameVersion + ")");
			Session.Start();
			RestoreMode();
			WriteStateSnapshot(force: true);

			long tick = 0;
			while (!shutdownRequested)
			{
				if (tick % 5 == 0) PollNetwork();
				queue.Pump();
				ProcessCommands();
				WriteStateSnapshot(force: (tick % 8 == 0));
				Thread.Sleep(180);
				tick++;
			}

			try
			{
				Personal.Stop();
				Session.Stop();
			}
			catch (Exception)
			{
			}
			WriteStateSnapshot(force: true);
			Console.WriteLine("[workshop-host] shutdown cleanly");
			return 0;
		}

		private static Version ReadGameVersion(string versionFile)
		{
			try
			{
				if (File.Exists(versionFile))
				{
					string first = File.ReadAllLines(versionFile).FirstOrDefault() ?? "";
					var m = Regex.Match(first, "(\\d+)\\.(\\d+)");
					if (m.Success)
					{
						return new Version(int.Parse(m.Groups[1].Value), int.Parse(m.Groups[2].Value));
					}
				}
			}
			catch (Exception)
			{
			}
			return new Version(1, 7);
		}

		private static void ProcessCommands()
		{
			try
			{
				string[] files = Directory.GetFiles(privateIpc, "cmd*.json");
				if (files.Length == 0) return;
				Array.Sort(files, StringComparer.Ordinal);
				foreach (string file in files)
				{
					string raw = "";
					try
					{
						raw = File.ReadAllText(file, Encoding.UTF8);
						File.Delete(file);
					}
					catch (Exception)
					{
						continue;
					}
					if (string.IsNullOrWhiteSpace(raw)) continue;
					try
					{
						using JsonDocument doc = JsonDocument.Parse(raw);
						JsonElement root = doc.RootElement;
						string cmd = root.TryGetProperty("cmd", out JsonElement cEl) ? (cEl.GetString() ?? "") : "";
						Console.WriteLine("[workshop-host] cmd: " + cmd);
						switch (cmd)
						{
							case "cloud_release":
                                if (!Guid.TryParseExact(GetStr(root,"req"),"N",out var releaseId)) break;
								rememberOnSuccess = false;
								if (!CloudCommands.Busy)
								{
									CloudCommands.Release();
									personalMode = false;
									Personal.Stop();
                                    releaseAck = releaseId.ToString("N");
								}
								break;
							case "cloud_restore":
							case "cloud_list":
							case "cloud_download":
							case "cloud_upload":
								CloudCommands.Request(privateIpc, Directory.GetParent(ipcDir).FullName, root, () => personalMode && !shutdownRequested);
								break;
							case "query_files":
								Browse.Request(ipcDir, root);
								break;
							case "connect":
								Session.Start();
								break;
							case "disconnect":
								personalMode = false;
								Personal.Stop();
								Session.Stop();
								break;
							case "resume_mode":
                                if (!personalMode && SteamAccess.FreshRequest(GetStr(root,"expires"),
                                        DateTimeOffset.UtcNow.ToUnixTimeMilliseconds())) RestoreMode();
                                break;
                            case "personal_login":
								if (!personalMode && !SteamAccess.Blocked(Session.PrivateDir)
									&& SteamAccess.FreshRequest(GetStr(root,"expires"), DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()))
								{
									accountNotice = "";
									rememberOnSuccess = true;
									personalMode = true;
									Personal.Start();
								}
								break;
							case "guard_input":
								if (personalMode && !SteamAccess.Blocked(Session.PrivateDir)
									&& SteamAccess.FreshRequest(GetStr(root, "expires"), DateTimeOffset.UtcNow.ToUnixTimeMilliseconds()))
									Personal.ReceivePhone(GetStr(root, "ticket"));
								break;
							case "restart_auth":
								if (SteamAccess.Blocked(Session.PrivateDir)) break;
								if (personalMode) Personal.Restart();
								else Session.Start();
								break;
							case "back_to_guest":
							case "sign_out":
								RememberMode(false);
								CloudCommands.Release();
								personalMode = false;
								Personal.Stop();
								accountNotice = cmd == "sign_out"
									? (Personal.ForgetLogin() ? "已清除个人登录记录" : "无法确认登录记录已清除，请重启工坊后重试")
									: "";
								break;
							case "replace_bound":
                                if (Session.OnlineUser==0 || Downloads.Busy) Downloads.Status="请先登录并等待当前工坊任务结束";
                                else if (ulong.TryParse(GetStr(root,"id"),out ulong boundId) && Guid.TryParse(GetStr(root,"nonce"),out _))
                                    Downloads.ReplaceBound(boundId,GetStr(root,"nonce"));
                                break;
                            case "enqueue":
							case "add_links":
								queue.Enqueue(Downloads.ParseIds(GetStr(root, "text")), cmd == "enqueue" &&
									root.TryGetProperty("start", out var start) && start.GetBoolean());
								break;
							case "cancel_one":
								if (ulong.TryParse(GetStr(root, "id"), out ulong cancelId)) queue.Cancel(cancelId);
								break;
							case "load_subscriptions":
								Downloads.AddSubscriptions();
								break;
							case "check_updates":
								Downloads.AddInstalled();
								break;
							case "download_selected":
								if (Downloads.Busy)
									queue.Enqueue(Downloads.Snapshot().Where(i => i.Selected).Select(i => i.Id), true);
								else Downloads.DownloadSelected();
								break;
							case "toggle_select":
								if (root.TryGetProperty("id", out JsonElement idEl) && ulong.TryParse(idEl.ToString(), out ulong tid))
								{
									bool sel = root.TryGetProperty("selected", out JsonElement sEl) && sEl.GetBoolean();
									Downloads.ToggleSelect(tid, sel);
								}
								break;
							case "select_all":
								{
									bool selAll = root.TryGetProperty("selected", out JsonElement sEl) && sEl.GetBoolean();
									Downloads.SelectAllDownloadable(selAll);
								}
								break;
							case "clear_list":
								Downloads.ClearIdleItems();
								break;
							case "clear_resume":
								Downloads.ClearResume();
								break;
							case "switch_node":
								accountNotice = "";
								if (personalMode) Personal.SwitchNodeAndReconnect();
								else Session.SwitchNodeAndReconnect();
								break;
							case "apply_net_config":
								{
									string netMode = GetStr(root, "netMode");
									uint cellId = GetUInt(root, "cellId", 0);
									string proxyUrl = GetStr(root, "proxyUrl");
									int concurrency = GetInt(root, "concurrency", 8);
									bool reconnect = !root.TryGetProperty("reconnect", out JsonElement recEl) || recEl.GetBoolean();
									SaveNetConfig(ipcDir, netMode, cellId, proxyUrl, concurrency);
									Session.ApplyNetworkConfig(netMode, cellId, proxyUrl, concurrency, reconnect);
								Personal.ApplyNetworkConfig(netMode, cellId, proxyUrl, concurrency, personalMode && reconnect);
								}
								break;
							case "cancel_downloads":
								queue.CancelAll();
								break;
							case "download_one":
								if (root.TryGetProperty("id", out JsonElement dIdEl) && ulong.TryParse(dIdEl.ToString(), out ulong dId))
								{
									if (Downloads.Busy || !Downloads.Snapshot().Any(i => i.Id == dId && (i.Manifest != 0 || !string.IsNullOrEmpty(i.FileUrl))))
										queue.Enqueue(new[] { dId }, true);
									else Downloads.DownloadOne(dId);
								}
								break;
							case "remove_item":
								if (root.TryGetProperty("id", out JsonElement rIdEl) && ulong.TryParse(rIdEl.ToString(), out ulong rId))
								{
									queue.Cancel(rId);
									Downloads.RemoveItem(rId);
								}
								break;
							case "select_updatable":
								Downloads.SelectUpdatable();
								break;
							case "shutdown":
								shutdownRequested = true;
								break;
						}
						WriteStateSnapshot(force: true);
					}
					catch (Exception e)
					{
						Console.WriteLine("[workshop-host] bad command json: " + e.Message);
					}
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[workshop-host] ProcessCommands error: " + e.Message);
			}
		}

		private static string GetStr(JsonElement root, string prop)
		{
			return root.TryGetProperty(prop, out JsonElement el) ? (el.ValueKind == JsonValueKind.String ? (el.GetString() ?? "") : el.ToString()) : "";
		}

		private static int GetInt(JsonElement root, string prop, int fallback)
		{
			if (!root.TryGetProperty(prop, out JsonElement el)) return fallback;
			if (el.ValueKind == JsonValueKind.Number && el.TryGetInt32(out int v)) return v;
			return int.TryParse(el.ToString(), out int parsed) ? parsed : fallback;
		}

		private static uint GetUInt(JsonElement root, string prop, uint fallback)
		{
			if (!root.TryGetProperty(prop, out JsonElement el)) return fallback;
			if (el.ValueKind == JsonValueKind.Number && el.TryGetUInt32(out uint v)) return v;
			return uint.TryParse(el.ToString(), out uint parsed) ? parsed : fallback;
		}

        private static string networkStamp;
        private static void PollNetwork()
        {
            try
            {
                string file = Path.Combine(privateIpc,"network.txt");
                if (!File.Exists(file)) return;
                string stamp = File.ReadAllText(file).Trim();
                if (stamp == networkStamp || stamp.Length == 0) return;
                networkStamp = stamp;
                string bucket = CmRoutes.Bucket(stamp.Split('|')[0]);
                CmRoutes.Invalidate();
                Session.NetworkChanged(bucket);
                Personal.NetworkChanged(bucket);
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }

		private static void LoadAndApplyNetConfig(string folder)
		{
			try
			{
				string cfg = Path.Combine(folder, "net_config.json");
				if (!File.Exists(cfg)) return;
				string raw = File.ReadAllText(cfg, Encoding.UTF8);
				if (string.IsNullOrWhiteSpace(raw)) return;
				using JsonDocument doc = JsonDocument.Parse(raw);
				JsonElement root = doc.RootElement;
				string netMode = GetStr(root, "netMode");
				uint cellId = GetUInt(root, "cellId", 0);
				string proxyUrl = GetStr(root, "proxyUrl");
				int concurrency = GetInt(root, "concurrency", 8);
				Session.ApplyNetworkConfig(netMode, cellId, proxyUrl, concurrency, reconnect: false);
				Personal.ApplyNetworkConfig(netMode, cellId, proxyUrl, concurrency, reconnect: false);
			}
			catch (Exception e)
			{
				Console.WriteLine("[workshop-host] net_config load ignored: " + e.Message);
			}
		}

		private static void SaveNetConfig(string folder, string netMode, uint cellId, string proxyUrl, int concurrency)
		{
			try
			{
				string cfg = Path.Combine(folder, "net_config.json");
				using var ms = new MemoryStream();
				using (var w = new Utf8JsonWriter(ms))
				{
					w.WriteStartObject();
					w.WriteString("netMode", string.IsNullOrEmpty(netMode) ? "auto" : netMode);
					w.WriteNumber("cellId", cellId);
					w.WriteString("proxyUrl", proxyUrl ?? "");
					w.WriteNumber("concurrency", Math.Clamp(concurrency, 2, 12));
					w.WriteEndObject();
				}
				File.WriteAllBytes(cfg, ms.ToArray());
			}
			catch (Exception e)
			{
				Console.WriteLine("[workshop-host] net_config save failed: " + e.Message);
			}
		}

		private static void UpdateQrCache(string url)
		{
			if (string.IsNullOrEmpty(url))
			{
				lastQrUrl = "";
				cachedQrSize = 0;
				cachedQrBits = "";
				return;
			}
			if (url == lastQrUrl && cachedQrSize > 0) return;
			try
			{
				using var gen = new QRCodeGenerator();
				using QRCodeData data = gen.CreateQrCode(url, QRCodeGenerator.ECCLevel.M);
				int n = data.ModuleMatrix.Count;
				var sb = new StringBuilder(n * n);
				for (int r = 0; r < n; r++)
				{
					BitArray row = data.ModuleMatrix[r];
					for (int c = 0; c < n; c++)
					{
						sb.Append(row[c] ? '1' : '0');
					}
				}
				lastQrUrl = url;
				cachedQrSize = n;
				cachedQrBits = sb.ToString();
			}
			catch (Exception e)
			{
				Console.WriteLine("[workshop-host] QR encode failed: " + e.Message);
				lastQrUrl = "";
				cachedQrSize = 0;
				cachedQrBits = "";
			}
		}

		private static void WriteStateSnapshot(bool force)
		{
			try
			{
				bool personal = personalMode;
				SessionState st = personal ? Personal.State : Session.State;
                if (personal && rememberOnSuccess && st == SessionState.Online)
                    RememberMode(!Personal.SaveUnconfirmed);
				string qrUrl = personal && st == SessionState.SignedOut ? (Personal.QrUrl ?? "") : "";
				UpdateQrCache(qrUrl);

				List<Item> items = Downloads.Snapshot();
				var known = items.Select(it => it.Id).ToHashSet();
				foreach (ulong waiting in queue.Waiting)
					if (known.Add(waiting)) items.Add(new Item { Id = waiting, Title = waiting.ToString(), State = ItemState.Queued });
				using (var w = BeginState())
				{
					w.WriteStartObject();
					w.WriteString("sessionState", st.ToString());
					w.WriteBoolean("personal", personal);
                    w.WriteString("releaseAck",releaseAck);
					w.WriteBoolean("guestOnline", Session.Online);
					w.WriteBoolean("cooldown", SteamAccess.Blocked(Session.PrivateDir));
					w.WriteString("account", personal ? Personal.Account : Session.Account);
					w.WriteString("message", SteamAccess.Blocked(Session.PrivateDir) ? "Steam 登录限流，冷却最长 30 分钟" : personal ? Personal.Message : accountNotice != "" ? accountNotice : Session.Message);
					w.WriteString("codePrompt", personal ? Personal.CodePrompt : "");
					w.WriteString("guardChallenge", personal ? Personal.PhoneChallenge : "");
					w.WriteString("qrUrl", qrUrl);
					w.WriteNumber("qrSize", cachedQrSize);
					w.WriteString("qrBits", cachedQrBits);
					w.WriteBoolean("busy", Downloads.Busy);
					w.WriteBoolean("cloudBusy", CloudCommands.Busy);
					w.WriteString("status", Downloads.Status ?? "");
					w.WriteBoolean("shuttingDown", shutdownRequested);
					w.WriteString("connectPhase", (personal ? Personal.ConnectPhase : Session.ConnectPhase) ?? "");
					bool established = st != SessionState.Connecting && st != SessionState.Off;
                    w.WriteString("connectedHost", established ? (personal ? Personal.ConnectedHost : Session.ConnectedHost) ?? "" : "");
					w.WriteNumber("connectedPingMs", established ? (personal ? Personal.ConnectedPingMs : Session.ConnectedPingMs) : -1);
					w.WriteString("cdnHost", Session.ActiveCdnHost ?? "");
					w.WriteString("netMode", Session.NetMode ?? "auto");
					w.WriteNumber("cellId", Session.PreferredCellId);
					w.WriteString("proxyUrl", Session.ActiveProxyUrl ?? "");
					w.WriteNumber("concurrency", Session.ChunkConcurrency);
					w.WriteNumber("queueDone", Downloads.QueueDone);
					w.WriteNumber("queueTotal", Downloads.QueueTotal);
					int total = Downloads.QueueTotal;
					float progress = items.FirstOrDefault(i => i.Id == Downloads.ActiveDownloadId)?.Progress ?? 0f;
					w.WriteNumber("queuePercent", total == 0 ? 0 : Math.Clamp((int)(100 * (Downloads.QueueDone + progress) / total), 0, 100));
					w.WriteString("activeItemId", Downloads.ActiveDownloadId == 0 ? "" : Downloads.ActiveDownloadId.ToString());
					w.WriteStartArray("items");
					foreach (Item it in items)
					{
						w.WriteStartObject();
						w.WriteString("id", it.Id.ToString());
						w.WriteString("title", it.Title ?? "");
						w.WriteNumber("size", it.Size);
						w.WriteString("state", it.State.ToString());
						w.WriteNumber("progress", Math.Round(it.Progress, 3));
						w.WriteString("error", it.Error ?? "");
						w.WriteBoolean("selected", it.Selected);
						w.WriteString("requiredBy", it.RequiredBy == 0 ? "" : it.RequiredBy.ToString());
						w.WriteString("previewUrl", it.PreviewUrl ?? "");
						w.WriteString("summary", it.Summary ?? "");
						w.WriteString("tags", it.Tags ?? "");
						w.WriteNumber("updated", it.Updated);
						w.WriteNumber("subscriptions", it.Subscriptions);
						w.WriteNumber("downloaded", it.DownloadedBytes);
						w.WriteNumber("speed", it.SpeedBytesPerSec);
						w.WriteEndObject();
					}
					w.WriteEndArray();
					PublishState(w, force);
				}
			}
			catch (Exception e)
			{
				Console.WriteLine("[workshop-host] WriteStateSnapshot failed: " + e.Message);
			}
		}
	}
#endif
}
