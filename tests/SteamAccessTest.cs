#if STEAM_ACCESS_TEST
using System;
using System.IO;
using System.Reflection;
using System.Threading;
using System.Threading.Tasks;
using SteamKit2.Internal;
using SteamKit2.Authentication;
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
            Console.WriteLine("OK separate guest and personal state, queue owner, no legacy password login");
            GuardFlows(host.GetType("PortWorkshop.MobileGuard", true)).GetAwaiter().GetResult();
        }

        // Drive the exact shipped authenticator. These fixtures do not construct a SteamClient.
        private sealed class Attempt : IDisposable
        {
            private const BindingFlags Instance = BindingFlags.Instance | BindingFlags.NonPublic;
            private readonly CancellationTokenSource timeout = new CancellationTokenSource(TimeSpan.FromSeconds(5));
            private readonly MethodInfo submit, wait;
            public readonly IAuthenticator guard;
            public string prompt, id;

            public Attempt(Type type)
            {
                Action<string, string> report = (kind, nonce) => { prompt = kind; id = nonce; };
                guard = (IAuthenticator)Activator.CreateInstance(type, Instance, null,
                    new object[] {report, timeout.Token}, null);
                submit = type.GetMethod("Submit", Instance);
                wait = type.GetMethod("WaitForResult", Instance);
            }

            public bool Reply(string nonce, string code) => (bool)submit.Invoke(guard, new object[] {nonce, code});
            public void Cancel() => timeout.Cancel();
            public void Dispose() { timeout.Cancel(); timeout.Dispose(); }

            public Task<AuthPollResult> Start(Func<CancellationToken, Task<AuthPollResult>> sdk,
                Func<Task<AuthPollResult>> poll, int interval = 20)
            {
                return (Task<AuthPollResult>)wait.Invoke(guard, new object[] {sdk, poll, TimeSpan.FromMilliseconds(interval)});
            }
        }

        private static async Task GuardFlows(Type type)
        {
            var ok = (AuthPollResult)Activator.CreateInstance(typeof(AuthPollResult),
                BindingFlags.Instance | BindingFlags.NonPublic, null,
                new object[] {new CAuthentication_PollAuthSessionStatus_Response {
                    account_name = "offline", refresh_token = "test-only"
                }}, null);
            Task<AuthPollResult> NoPoll() => throw new Exception("unexpected poll");
            async Task<AuthPollResult> Both(Attempt a)
            {
                Require(!await a.guard.AcceptDeviceConfirmationAsync());
                string entered = await a.guard.GetDeviceCodeAsync(false);
                Require(entered == "ABC23");
                return ok;
            }

            // SteamKit's real choice of callbacks, with fake allowed methods and no network handler.
            // If SteamKit reaches any network operation here, the test fails.
            using (var a = new Attempt(type))
            {
                var options = new CAuthentication_BeginAuthSessionViaCredentials_Response { interval = 1f };
                options.allowed_confirmations.Add(new CAuthentication_AllowedConfirmation {
                    confirmation_type = EAuthSessionGuardType.k_EAuthSessionGuardType_DeviceCode });
                options.allowed_confirmations.Add(new CAuthentication_AllowedConfirmation {
                    confirmation_type = EAuthSessionGuardType.k_EAuthSessionGuardType_DeviceConfirmation });
                var session = (CredentialsAuthSession)Activator.CreateInstance(typeof(CredentialsAuthSession),
                    BindingFlags.Instance | BindingFlags.NonPublic, null, new object[] {null, a.guard, options}, null);
                int polls = 0;
                var result = await a.Start(session.PollingWaitForResultAsync,
                    () => Task.FromResult(++polls == 2 ? ok : null));
                Require(result == ok && polls == 2 && a.prompt == "app_device" && !a.Reply(a.id, "ABC23"));
            }
            // A real single-method session must fall back to SteamKit approval without asking for a code.
            using (var a = new Attempt(type))
            {
                var options = new CAuthentication_BeginAuthSessionViaCredentials_Response { interval = 30f };
                options.allowed_confirmations.Add(new CAuthentication_AllowedConfirmation {
                    confirmation_type = EAuthSessionGuardType.k_EAuthSessionGuardType_DeviceConfirmation });
                var session = (CredentialsAuthSession)Activator.CreateInstance(typeof(CredentialsAuthSession),
                    BindingFlags.Instance | BindingFlags.NonPublic, null, new object[] {null, a.guard, options}, null);
                var flow = a.Start(session.PollingWaitForResultAsync, NoPoll);
                Require(a.prompt == "approval" && !flow.IsCompleted && !a.Reply("", "ABC23"));
                a.Cancel();
                try { await flow; throw new Exception("expected approval cancellation"); }
                catch (OperationCanceledException) {}
            }
            using (var a = new Attempt(type))
            {
                var flow = a.Start(_ => Both(a), NoPoll, 3000);
                Require(a.prompt == "app_device" && a.id.Length == 32);
                Require(!a.Reply("old", "ABC23") && !a.Reply(a.id, "BAD") && !a.Reply(a.id, "ab234"));
                Require(a.Reply(a.id, "ABC23") && !a.Reply(a.id, "ABC23"));
                Require(await flow == ok);
            }
            using (var a = new Attempt(type))
            {
                int calls = 0;
                var result = await a.Start(async _ => {
                    calls++;
                    if (!await a.guard.AcceptDeviceConfirmationAsync()) throw new InvalidOperationException();
                    return ok;
                }, NoPoll);
                Require(result == ok && calls == 2 && a.prompt == "approval" && a.id == "" && !a.Reply("", "ABC23"));
            }
            foreach (bool email in new[] {false, true})
            using (var a = new Attempt(type))
            {
                var retry = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
                Task<string> Ask(bool wrong) => email ? a.guard.GetEmailCodeAsync("example.invalid", wrong)
                    : a.guard.GetDeviceCodeAsync(wrong);
                string kind = email ? "email" : "device";
                var flow = a.Start(async _ => {
                    Require(await Ask(false) == "ABC23");
                    var next = Ask(true);
                    retry.SetResult(true);
                    Require(await next == "NEW23");
                    return ok;
                }, NoPoll);
                string first = a.id;
                Require(a.prompt == kind && a.Reply(first, "ABC23"));
                await retry.Task.WaitAsync(TimeSpan.FromSeconds(2));
                Require(a.prompt == kind + "_retry" && first != a.id && !a.Reply(first, "NEW23"));
                Require(a.Reply(a.id, "NEW23") && await flow == ok);
            }
            // A submission that arrives during a poll must wait. If that poll already has the result,
            // no code should be sent. Otherwise SteamKit should process exactly one code.
            foreach (bool approved in new[] {false, true})
            using (var a = new Attempt(type))
            {
                int polls = 0, codes = 0;
                var polling = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
                var response = new TaskCompletionSource<AuthPollResult>(TaskCreationOptions.RunContinuationsAsynchronously);
                var flow = a.Start(async _ => {
                    var result = await Both(a);
                    codes++;
                    return result;
                }, () => { polls++; polling.TrySetResult(true); return response.Task; });
                await polling.Task.WaitAsync(TimeSpan.FromSeconds(2));
                Require(a.Reply(a.id, "ABC23") && !flow.IsCompleted);
                response.SetResult(approved ? ok : null);
                Require(await flow == ok && polls == 1 && codes == (approved ? 0 : 1));
            }
            using (var a = new Attempt(type))
            {
                var flow = a.Start(async _ => {
                    await Both(a);
                    await a.guard.GetDeviceCodeAsync(true);
                    throw new Exception("approval must end code entry");
                }, () => Task.FromResult(a.prompt == "app_device_retry" ? ok : null));
                Require(a.Reply(a.id, "ABC23"));
                Require(await flow == ok && a.prompt == "app_device_retry");
            }
            using (var a = new Attempt(type))
            {
                int polls = 0;
                var flow = a.Start(_ => Both(a), () => ++polls == 1
                    ? Task.FromException<AuthPollResult>(new IOException("temporary"))
                    : Task.FromResult(ok));
                Require(await flow == ok && polls == 2);
                Console.WriteLine("OK temporary poll failure recovered on the same challenge");
            }
            using (var a = new Attempt(type))
            {
                int polls = 0;
                var flow = a.Start(_ => Both(a), () => {
                    polls++;
                    return Task.FromException<AuthPollResult>(new IOException("offline"));
                });
                try { await flow; throw new Exception("expected network error"); }
                catch (IOException) {}
                Require(polls == 3);
                Require(!a.Reply(a.id, "ABC23"));
            }
            using (var a = new Attempt(type))
            {
                var started = new TaskCompletionSource<bool>(TaskCreationOptions.RunContinuationsAsynchronously);
                var late = new TaskCompletionSource<AuthPollResult>(TaskCreationOptions.RunContinuationsAsynchronously);
                var flow = a.Start(_ => Both(a), () => { started.SetResult(true); return late.Task; });
                await started.Task.WaitAsync(TimeSpan.FromSeconds(2));
                a.Cancel();
                try { await flow; throw new Exception("expected cancellation"); }
                catch (OperationCanceledException) {}
                late.TrySetResult(ok);
                Require(!a.Reply(a.id, "ABC23"));
            }
            Console.WriteLine("OK App approval with SteamKit callbacks, only approval, device/email, retry, single-flight races, poll failure and cancellation");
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
