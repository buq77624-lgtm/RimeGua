#if HEADLESS_WORKSHOP
using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Net.Http;
using System.Threading;
using System.Threading.Tasks;
using SteamKit2;
using SteamKit2.Internal;

namespace PortWorkshop
{
    internal static partial class Connection<TIdentity>
    {
        internal static SteamClient CloudClient => Guest || OnlineUser <= 1 ? null : client;
        internal static long CloudGeneration => Interlocked.Read(ref authOpSeq);
    }

    internal sealed class SteamCloudTransport : ICloudStorage
    {
        const uint App = Session.App;
        readonly SteamClient client = Personal.CloudClient;
        readonly ulong owner = Personal.OnlineUser;
        readonly long generation = Personal.CloudGeneration;
        readonly Cloud service;
        readonly Func<bool> enabled;
        static readonly HttpClient Http = new HttpClient(new SocketsHttpHandler {
            ConnectTimeout = TimeSpan.FromSeconds(12), AllowAutoRedirect = false, UseCookies = false,
            PooledConnectionLifetime = TimeSpan.FromMinutes(2)
        }) { Timeout = Timeout.InfiniteTimeSpan };

        internal SteamCloudTransport(Func<bool> enabled)
        {
            this.enabled = enabled;
            CheckAccount();
            service = client.GetHandler<SteamUnifiedMessages>().CreateService<Cloud>();
        }

        public void CheckAccount()
        {
            if (!enabled() || client == null || client != Personal.CloudClient || owner <= 1 ||
                owner != Personal.OnlineUser || generation != Personal.CloudGeneration)
                throw new CloudError("个人账号已断开或切换，请重新连接后刷新");
        }

        async Task<T> Call<T>(Func<AsyncJob<SteamUnifiedMessages.ServiceMethodResponse<T>>> start)
            where T : ProtoBuf.IExtensible, new()
        {
            CheckAccount();
            var response = await start().ToTask().WaitAsync(TimeSpan.FromSeconds(30));
            CheckAccount();
            if (response.Result != EResult.OK)
                throw new CloudError("Steam 云存档请求失败 · " + response.Result);
            return response.Body;
        }

        internal async Task<bool> OwnsGame()
        {
            CheckAccount();
            var player = client.GetHandler<SteamUnifiedMessages>().CreateService<Player>();
            var query = new CPlayer_GetOwnedGames_Request {
                steamid = owner, include_played_free_games = false, include_free_sub = false,
                include_appinfo = false, skip_unvetted_apps = false
            };
            query.appids_filter.Add(App);
            var result = await Call(() => player.GetOwnedGames(query));
            return result.games.Any(game => game.appid == App);
        }

        public async Task<List<SaveStamp>> List()
        {
            var data = await Call(() => service.GetAppFileChangelist(new CCloud_GetAppFileChangelist_Request {
                appid = App, synced_change_number = 0
            }));
            if (data.is_only_delta) throw new CloudError("Steam 仅返回增量清单，请稍后刷新");
            var result = new List<SaveStamp>();
            foreach (var f in data.files)
            {
                if (f.persist_state == ECloudStoragePersistState.k_ECloudStoragePersistStateDeleted ||
                    f.persist_state == ECloudStoragePersistState.k_ECloudStoragePersistStateForgotten) continue;
                if (f.persist_state != ECloudStoragePersistState.k_ECloudStoragePersistStatePersisted)
                    throw new CloudError("Steam 返回了未知文件状态，请稍后刷新");
                string prefix = "";
                if (data.path_prefixes.Count > 0 || f.ShouldSerializepath_prefix_index())
                {
                    if (f.path_prefix_index >= data.path_prefixes.Count) throw new CloudError("Steam 清单路径不完整");
                    prefix = data.path_prefixes[(int)f.path_prefix_index];
                }
                string path = CloudSaves.Join(prefix,f.file_name);
                if (!path.EndsWith(".rws",StringComparison.OrdinalIgnoreCase)) continue;
                if (f.sha_file?.Length != 20 || f.time_stamp > 253402300799UL)
                    throw new CloudError("Steam 清单缺少有效的存档信息");
                result.Add(new SaveStamp(path,f.raw_file_size,(long)f.time_stamp,Convert.ToHexString(f.sha_file).ToLowerInvariant()));
            }
            return result;
        }

        static HttpRequestMessage Request(HttpMethod method, bool secure, string host, string path,
            IEnumerable<(string Name,string Value)> headers, HttpContent content = null)
        {
            if (!secure || string.IsNullOrEmpty(host) || string.IsNullOrEmpty(path) || !path.StartsWith("/") ||
                !Uri.TryCreate("https://" + host + path,UriKind.Absolute,out var uri) ||
                !string.IsNullOrEmpty(uri.UserInfo) || !(uri.Authority.Equals(host,StringComparison.OrdinalIgnoreCase) ||
                    (uri.IsDefaultPort && (uri.Host + ":443").Equals(host,StringComparison.OrdinalIgnoreCase))))
                throw new CloudError("Steam 未提供可用的 HTTPS 传输地址");
            var request = new HttpRequestMessage(method,uri) { Content = content };
            foreach (var (name,value) in headers)
            {
                switch (name.ToLowerInvariant())
                {
                    case "host": case "content-length": case "transfer-encoding": case "connection": continue;
                }
                if (!request.Headers.TryAddWithoutValidation(name,value))
                    content?.Headers.TryAddWithoutValidation(name,value);
            }
            return request;
        }

        public async Task Download(SaveStamp source, string destination)
        {
            var info = await Call(() => service.ClientFileDownload(new CCloud_ClientFileDownload_Request {
                appid = App, filename = source.Path, realm = 1, force_proxy = false
            }));
            if (info.is_explicit_delete || info.encrypted || info.raw_file_size != source.Size ||
                info.file_size == 0 || info.file_size > CloudSaves.Limit ||
                (info.sha_file?.Length > 0 && !Convert.ToHexString(info.sha_file).Equals(source.Sha,StringComparison.OrdinalIgnoreCase)))
                throw new CloudError("云端文件已变化或不支持，请刷新");
            using var request = Request(HttpMethod.Get,info.use_https,info.url_host,info.url_path,
                info.request_headers.Select(h => (h.name,h.value)));
            using var timeout = new CancellationTokenSource(TimeSpan.FromMinutes(3));
            bool zip = info.file_size != info.raw_file_size;
            string wire = zip ? destination + ".zip" : destination;
            try
            {
                using var response = await Http.SendAsync(request,HttpCompletionOption.ResponseHeadersRead,timeout.Token);
                response.EnsureSuccessStatusCode();
                using var input = await response.Content.ReadAsStreamAsync(timeout.Token);
                using (var output = File.Open(wire,FileMode.CreateNew))
                    await CloudSaves.CopyExact(input,output,info.file_size,timeout.Token);
                CheckAccount();
                if (zip) await CloudSaves.Unpack(wire,destination,source.Size);
            }
            finally { if (zip) File.Delete(wire); }
        }

        public async Task Upload(SaveStamp snapshot, string target, Func<Task> checkBeforeCommit)
        {
            var batch = new CCloud_BeginAppUploadBatch_Request {
                appid = App, machine_name = "RimeGua", client_id = 0, app_build_id = 0
            };
            batch.files_to_upload.Add(target);
            ulong id = (await Call(() => service.BeginAppUploadBatch(batch))).batch_id;
            if (id == 0) throw new CloudError("Steam 未创建上传批次");
            bool pending = false, committed = false;
            Task<CCloud_CommitHTTPUpload_Response> Commit(bool ok) =>
                Call(() => service.CommitHTTPUpload(new CCloud_CommitHTTPUpload_Request {
                    appid = App, filename = target, file_sha = snapshot.Sha, transfer_succeeded = ok
                }));
            try
            {
                var begin = new CCloud_BeginHTTPUpload_Request {
                    appid = App, filename = target, file_sha = snapshot.Sha, file_size = checked((uint)snapshot.Size),
                    upload_batch_id = id, is_public = false
                };
                begin.platforms_to_sync.Add("all");
                var info = await Call(() => service.BeginHTTPUpload(begin));
                pending = true;
                using var content = new StreamContent(File.OpenRead(snapshot.Path));
                using var request = Request(HttpMethod.Put,info.use_https,info.url_host,info.url_path,
                    info.request_headers.Select(h => (h.name,h.value)),content);
                using var timeout = new CancellationTokenSource(TimeSpan.FromMinutes(3));
                using var response = await Http.SendAsync(request,HttpCompletionOption.ResponseHeadersRead,timeout.Token);
                response.EnsureSuccessStatusCode();
                await checkBeforeCommit();
                // A timed-out commit may already have succeeded. Never send the opposite decision.
                pending = false;
                committed = (await Commit(true)).file_committed;
                if (!committed) throw new CloudError("Steam 未确认上传");
            }
            finally
            {
                if (pending) try { await Commit(false); } catch (Exception) { }
                await Call(() => service.CompleteAppUploadBatchBlocking(new CCloud_CompleteAppUploadBatch_Request {
                    appid = App, batch_id = id, batch_eresult = (uint)(committed ? EResult.OK : EResult.Fail)
                }));
            }
        }
    }
}
#endif
