#if STEAM_ACCESS_TEST
using System;
using System.IO;
using System.Reflection;
using SteamKit2;

namespace PortWorkshop
{
    internal static class SteamAccessTest
    {
        static void Require(bool ok) { if (!ok) throw new Exception("unexpected Steam access state"); }

        // Only touch in-memory state in this isolated test process. Do not start SteamClient.
        private static void Connections()
        {
            var host = Assembly.LoadFrom(Path.GetFullPath("PortWorkshopHost.dll"));
            var connection = host.GetType("PortWorkshop.Connection`1", true);
            var guest = connection.MakeGenericType(host.GetType("PortWorkshop.GuestIdentity", true));
            var personal = connection.MakeGenericType(host.GetType("PortWorkshop.AccountIdentity", true));
            const BindingFlags flags = BindingFlags.Public | BindingFlags.NonPublic | BindingFlags.Static;
            Require(guest.GetMethod("SignInWithPassword", flags) == null);
            Require(personal.GetMethod("SignInWithPassword", flags) == null);
            Require((bool)guest.GetField("Guest", flags).GetValue(null));
            Require(!(bool)personal.GetField("Guest", flags).GetValue(null));
            guest.GetField("wanted", flags).SetValue(null, true);
            Require(!(bool)personal.GetField("wanted", flags).GetValue(null));
            personal.GetField("Account", flags).SetValue(null, "fixture");
            Require((string)guest.GetField("Account", flags).GetValue(null) == "");
            var state = guest.GetField("State", flags);
            state.SetValue(null, Enum.Parse(state.FieldType, "Online"));
            guest.GetField("connected", flags).SetValue(null, true);
            Require((ulong)guest.GetProperty("OnlineUser", flags).GetValue(null) == 1UL);
            Require((ulong)personal.GetProperty("OnlineUser", flags).GetValue(null) == 0UL);
            Require(!(bool)guest.GetMethod("TryReadLogin", flags).Invoke(null, new object[] { null, null }));
            Console.WriteLine("OK separate guest and personal state, queue owner, guest login isolation, no password method");
        }

        public static void Main(string[] args)
        {
            string dir = args[0];
            long now = 20000;
            Require(!SteamAccess.FreshRequest("", now));
            Require(!SteamAccess.FreshRequest("19999", now));
            Require(!SteamAccess.FreshRequest("35001", now));
            Require(SteamAccess.FreshRequest("35000", now));
            string marker = Path.Combine(dir, "login.cooldown");
            switch (args[1])
            {
                case "first":
                    Connections();
                    Require(!SteamAccess.Blocked(dir));
                    Require(!SteamAccess.Limit(EResult.AccessDenied, dir));
                    Require(!File.Exists(marker));
                    Require(SteamAccess.Limit(EResult.RateLimitExceeded, dir));
                    Require(SteamAccess.Blocked(dir));
                    long seconds = long.Parse(File.ReadAllText(marker)) - DateTimeOffset.UtcNow.ToUnixTimeSeconds();
                    Require(seconds > 1790 && seconds <= 1800);
                    break;
                case "restart":
                    Require(SteamAccess.Blocked(dir));
                    break;
                case "expired":
                    Require(!SteamAccess.Blocked(dir));
                    Require(SteamAccess.Limit(EResult.AccountLoginDeniedThrottle, dir));
                    Require(SteamAccess.Blocked(dir));
                    break;
                default: throw new InvalidOperationException();
            }
            Console.WriteLine("OK SteamAccess " + args[1]);
        }
    }
}
#endif
