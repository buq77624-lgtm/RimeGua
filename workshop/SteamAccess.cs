#if HEADLESS_WORKSHOP
using System;
using System.IO;
using System.Net.Sockets;
using System.Text;
using SteamKit2;

namespace PortWorkshop
{
	internal static class SteamAccess
	{
		static readonly object Gate = new object();
		static long until;
		static bool loaded;

		internal static bool FreshRequest(string expiry, long now)
		{
			return long.TryParse(expiry, out long untilMs) && untilMs > now && untilMs <= now + 15000;
		}

		internal static bool Blocked(string dir)
		{
			lock (Gate)
			{
				if (!loaded)
				{
					try { long.TryParse(File.ReadAllText(Path.Combine(dir,"login.cooldown")), out until); }
					catch (IOException) {}
					catch (UnauthorizedAccessException) {}
					loaded = true;
				}
				return until > DateTimeOffset.UtcNow.ToUnixTimeSeconds();
			}
		}

		internal static bool Limit(EResult result, string dir)
		{
			if (result != EResult.RateLimitExceeded && result != EResult.AccountLoginDeniedThrottle) return false;
			lock (Gate)
			{
				loaded = true;
				until = DateTimeOffset.UtcNow.ToUnixTimeSeconds() + 1800;
				string file = Path.Combine(dir,"login.cooldown");
				try {
					File.WriteAllText(file+".tmp",until.ToString());
					File.Move(file+".tmp",file,true);
				} catch (IOException) {} catch (UnauthorizedAccessException) {}
				return true;
			}
		}

		// Android creates this private per-process endpoint. No token-bearing IPC files.
		internal static string Vault(string dir, byte op, string text)
		{
			try
			{
				string id = File.ReadAllText(Path.Combine(dir,"vault.endpoint"));
				if (!Guid.TryParseExact(id,"N",out _)) return "";
				using var socket = new Socket(AddressFamily.Unix,SocketType.Stream,ProtocolType.Unspecified);
				socket.ReceiveTimeout = socket.SendTimeout = 3000;
				socket.Connect(new UnixDomainSocketEndPoint("\0rg." + id));
				using var stream = new NetworkStream(socket);
				if (stream.ReadByte()!=1) return "";
				byte[] data = Encoding.UTF8.GetBytes(text);
				if (data.Length>16384) return "";
				stream.WriteByte(op);
				stream.WriteByte((byte)(data.Length>>8));
				stream.WriteByte((byte)data.Length);
				stream.Write(data,0,data.Length);
				int n = stream.ReadByte()*256+stream.ReadByte();
				if (n<1 || n>16384) return "";
				byte[] answer = new byte[n];
				try {
					stream.ReadExactly(answer,0,n);
					return Encoding.UTF8.GetString(answer);
				} finally { Array.Clear(answer, 0, answer.Length); }
			}
			catch (Exception) { return ""; }
		}
	}
}
#endif
