#if HEADLESS_WORKSHOP
using System;
using System.Threading;
using System.Threading.Tasks;
using SteamKit2;
using SteamKit2.Authentication;

namespace PortWorkshop
{
    // An authenticator belongs to exactly one attempt. Neither the code nor the password is cached here.
    internal sealed class MobileGuard : IAuthenticator
    {
        private readonly Action<string, string> prompt;
        private readonly CancellationToken cancellation;
        private readonly object gate = new object();
        private TaskCompletionSource<string> pending;
        private string challenge;
        private bool appOffered, codeOffered, approvalOnly;
        private Func<Task<AuthPollResult>> poll;
        private TimeSpan interval;
        private AuthPollResult approved;

        internal MobileGuard(Action<string, string> prompt, CancellationToken cancellation)
        {
            this.prompt = prompt;
            this.cancellation = cancellation;
        }

        // Keep SteamKit in charge of the allowed methods, code submission, and wrong-code retries.
        // Probe the next offered method once. If there is none, let SteamKit poll this same session.
        internal async Task<AuthPollResult> WaitForResult(
            Func<CancellationToken, Task<AuthPollResult>> wait, Func<Task<AuthPollResult>> pollStatus, TimeSpan cadence)
        {
            cancellation.ThrowIfCancellationRequested();
            poll = pollStatus;
            interval = cadence;
            try
            {
                return await wait(cancellation).WaitAsync(cancellation).ConfigureAwait(false);
            }
            catch (Exception e) when ((e is InvalidOperationException || e is NotImplementedException)
                && appOffered && !codeOffered && !cancellation.IsCancellationRequested)
            {
                approvalOnly = true;
                return await wait(cancellation).WaitAsync(cancellation).ConfigureAwait(false);
            }
            catch (OperationCanceledException) when (approved != null && !cancellation.IsCancellationRequested)
            {
                // Only the pending code callback was cancelled by a completed Steam approval.
                return approved;
            }
            finally
            {
                approved = null;
                poll = null;
            }
        }

        public Task<bool> AcceptDeviceConfirmationAsync()
        {
            cancellation.ThrowIfCancellationRequested();
            appOffered = true;
            if (approvalOnly) prompt("approval", "");
            return Task.FromResult(approvalOnly);
        }

        public Task<string> GetDeviceCodeAsync(bool wrong) => Ask("device", wrong);
        public Task<string> GetEmailCodeAsync(string email, bool wrong) => Ask("email", wrong);

        private async Task<string> Ask(string type, bool wrong)
        {
            cancellation.ThrowIfCancellationRequested();
            codeOffered = true;
            var source = new TaskCompletionSource<string>(TaskCreationOptions.RunContinuationsAsynchronously);
            string id = Guid.NewGuid().ToString("N");
            lock (gate) { pending = source; challenge = id; }
            try
            {
                prompt((appOffered ? "app_" : "") + type + (wrong ? "_retry" : ""), id);
                // SteamKit waits for this callback before it sends the code. Poll only here, so a
                // submission can never race an in-flight poll or consume the same token twice.
                int transientFailures = 0;
                while (appOffered && !source.Task.IsCompleted)
                {
                    var delay = Task.Delay(interval, cancellation);
                    if (await Task.WhenAny(source.Task, delay).ConfigureAwait(false) == source.Task) break;
                    cancellation.ThrowIfCancellationRequested();
                    if (source.Task.IsCompleted) break;
                    AuthPollResult result;
                    try
                    {
                        result = await poll().WaitAsync(cancellation).ConfigureAwait(false);
                        transientFailures = 0;
                    }
                    catch (Exception ex) when ((ex is System.IO.IOException || ex is TimeoutException)
                        && !cancellation.IsCancellationRequested && ++transientFailures <= 2)
                    {
                        // Keep the current challenge and respect Steam's polling cadence.
                        // Do not restart credential auth or resubmit a code.
                        continue;
                    }
                    cancellation.ThrowIfCancellationRequested();
                    if (result != null)
                    {
                        approved = result;
                        // Stop SteamKit's code branch, even if a code arrived during the last poll.
                        throw new OperationCanceledException("Steam App approval completed");
                    }
                }
                cancellation.ThrowIfCancellationRequested();
                return await source.Task.WaitAsync(cancellation).ConfigureAwait(false);
            }
            finally
            {
                lock (gate)
                {
                    if (pending == source) { pending = null; challenge = null; }
                }
            }
        }

        internal bool Submit(string id, string code)
        {
            if (code == null || code.Length != 5) return false;
            foreach (char ch in code)
                if (!(ch >= 'A' && ch <= 'Z') && !(ch >= '0' && ch <= '9')) return false;
            lock (gate)
            {
                if (pending == null || cancellation.IsCancellationRequested || id != challenge) return false;
                bool ok = pending.TrySetResult(code);
                pending = null;
                challenge = null;
                return ok;
            }
        }
    }

    internal static partial class Connection<TIdentity>
    {
        private static readonly object phoneGate = new object();
        private static MobileGuard phone;
        internal static volatile string PhoneChallenge = "";

        private static void CancelPhone()
        {
            lock (phoneGate)
            {
                phone = null;
                CodePrompt = PhoneChallenge = "";
            }
        }

        internal static void ReceivePhone(string ticket)
        {
            if (Guest || !connected || !wanted || !Guid.TryParseExact(ticket, "N", out _)) return;
            string input = SteamAccess.Vault(PrivateDir, 4, ticket);
            lock (phoneGate)
            {
                if (!connected || !wanted || SteamAccess.Blocked(PrivateDir)) return;
                if (State != SessionState.NeedCode && State != SessionState.SignedOut) return;
                if (input.Length == 0) { Message = "验证请求已过期，请重新输入。"; return; }
                string[] fields = input.Split('\n', 3);
                if (fields.Length != 3) return;
                if (fields[0] == "code")
                {
                    if (State != SessionState.NeedCode || phone == null || fields[1] != PhoneChallenge) return;
                    if (phone.Submit(fields[1], fields[2]))
                    {
                        CodePrompt = PhoneChallenge = Message = "";
                        ConnectPhase = "正在验证 Steam 令牌…";
                        State = SessionState.Authenticating;
                    }
                    else Message = "本次验证已变化，请按当前提示操作。";
                    return;
                }
                if (State != SessionState.SignedOut || fields[0] != "app"
                        || fields[1].Length == 0 || fields[2].Length == 0) return;
                long sequence = Interlocked.Increment(ref authOpSeq);
                CancelAuth();
                var cancel = authCancel = new CancellationTokenSource(TimeSpan.FromMinutes(3));
                var guard = phone = new MobileGuard((type, id) =>
                {
                    lock (phoneGate)
                    {
                        if (cancel.IsCancellationRequested || sequence != Interlocked.Read(ref authOpSeq) || !wanted) return;
                        PhoneChallenge = id;
                        CodePrompt = type;
                        Message = "";
                        ConnectPhase = type == "approval" || type.StartsWith("app_", StringComparison.Ordinal)
                            ? "等待 Steam App 批准" : "等待输入验证码";
                        State = type == "approval" ? SessionState.WaitingApproval : SessionState.NeedCode;
                    }
                }, cancel.Token);
                State = SessionState.Authenticating;
                Message = "";
                ConnectPhase = "正在向 Steam 请求验证…";
                var details = Details();
                details.Username = fields[1];
                details.Password = fields[2];
                details.Authenticator = guard;
                Task.Run(() => RunPhone(details, guard, cancel, sequence));
            }
        }

        private static async Task RunPhone(AuthSessionDetails details, MobileGuard guard,
                CancellationTokenSource cancel, long sequence)
        {
            bool Current() => ReferenceEquals(phone, guard) && wanted && connected && sequence == Interlocked.Read(ref authOpSeq);
            try
            {
                cancel.Token.ThrowIfCancellationRequested();
                var begin = client.Authentication.BeginAuthSessionViaCredentialsAsync(details);
                var session = await begin.WaitAsync(TimeSpan.FromSeconds(25), cancel.Token);
                details.Password = null;
                var interval = session.PollingInterval;
                if (interval <= TimeSpan.Zero) interval = TimeSpan.FromSeconds(5);
                else if (interval < TimeSpan.FromSeconds(1)) interval = TimeSpan.FromSeconds(1);
                var result = await guard.WaitForResult(session.PollingWaitForResultAsync,
                    session.PollAuthSessionStatusAsync, interval);
                lock (phoneGate)
                {
                    if (!Current() || cancel.IsCancellationRequested) return;
                    Signed(result);
                    CancelPhone();
                }
            }
            catch (Exception error)
            {
                lock (phoneGate)
                {
                    if (!Current()) return;
                    CancelPhone();
                    if (error is AuthenticationException auth && SteamAccess.Limit(auth.Result, PrivateDir))
                    {
                        BlockLogin();
                        return;
                    }
                    State = SessionState.SignedOut;
                    ConnectPhase = "";
                    Message = error is TimeoutException || error is OperationCanceledException
                        ? "Steam 验证超时，请检查网络后重新登录。"
                        : error is System.IO.IOException ? "验证连接已中断，请重连后再试。"
                        : error is AuthenticationException denied && denied.Result == EResult.InvalidPassword
                        ? "登录失败，请核对 Steam 账号和密码。"
                        : "Steam 未完成验证，请检查网络、改用另一种方式或稍后重试。";
                }
            }
            finally
            {
                details.Password = null;
                cancel.Cancel();
            }
        }
    }
}
#endif
