# RimWorld 的 Steam 云存档

在「存档 → Steam 云存档」或「设置 → 游戏与存档 → Steam 云存档」手动操作。也可以在「首页 → 编辑首页 → ＋ Steam 云存档 → 完成」添加卡片。卡片的「从云端下载」「上传到云端」只列出对应方向的候选存档，点「全部存档与历史」查看一致的文件、备份与历史。打开清单只比较文件，传输需要选择单个存档并确认。

## 账号与历史

- 后台通过 [Player.GetOwnedGames](https://github.com/SteamRE/SteamKit/blob/3.4.0/SteamKit2/SteamKit2/Base/Generated/SteamMsgPlayer.cs#L4749) 查询当前个人账号的 AppID 294100。清单、上传、下载和恢复都需要验证拥有本体。游客、未登录、未拥有或验证失败时不访问云文件。
- 进入游戏、退出游戏、恢复登录、断线重连都不会自动读取云存档清单或传输文件。旧版本的自动同步设置不再生效。
- 「同步历史」保留该账号最近 30 条记录。发生覆盖前先保留旧版本。对本版生成且校验通过的备份可选择「恢复原存档」，本地现有版本也会先备份，恢复不会修改云端。原有旧版备份仍可从手机存档列表直接读取。

## 内存与进程

启动前会请求空闲工坊进程退出。若有模组正在下载，会提示并保留下载进程，释放个人连接和手动清单。游戏不携带云任务，退出时不会启动上传服务。[CloudSync.cs](../workshop/CloudSync.cs) 只保存分账号的手动历史和备份索引。旧版本自动任务字段在读入时忽略。

## Steam 连接与恢复

- 进入「工坊 → 账号」。首次主动连接后，启动器会记住启用状态。个人登录成功后默认恢复个人模式。选「切到匿名并记住」保留加密登录记录，但不再自动登录个人账号。选「退出登录」清除记录。选「关闭后台服务」或「停止服务」取消下次自启。旧版用户升级后首次需明确选择个人登录。
- [Slay 的会话服务](https://github.com/ModinMobileSTS/SlayTheAmethystModded/blob/2c25e9bffe8b73cf4cb6b0df18b9ee7375003112/app/src/main/java/io/stamethyst/backend/steam/SteamCmSessionService.kt) 在独立进程共享个人连接。[目录缓存](https://github.com/ModinMobileSTS/SlayTheAmethystModded/blob/2c25e9bffe8b73cf4cb6b0df18b9ee7375003112/app/src/main/java/io/stamethyst/backend/steam/SteamCmDirectoryCache.kt) 合并并发刷新并在失败时复用缓存。[节点选择](https://github.com/ModinMobileSTS/SlayTheAmethystModded/blob/2c25e9bffe8b73cf4cb6b0df18b9ee7375003112/app/src/main/java/io/stamethyst/backend/steam/SteamCmSelectionPolicy.kt) 按网络类型记住近期低延迟节点。
- Gua 的个人订阅和手动云存档复用工坊进程已有的个人连接，公开下载继续走独立匿名连接。按身份与网络类型分别缓存 24 小时内登录成功的节点。未设置加速开关时默认自动选线，保留手动关闭和代理配置。直连自动选线优先试上次成功线路，750 毫秒后仍在握手则并行验证备用线路，WebSocket 候选需完成实际握手。游客和个人仅共享短期测速结果。网络恢复会唤醒等待重连的会话，不打断登录验证。握手、自动登录和临时断线分别处理，首次断线快速重试，持续失败逐步延长到约 30 秒并加少量随机延迟。速率限制仍遵守 30 分钟冷却，过期凭据需重新登录。不会自动重试状态不明的写操作。

## 使用与恢复

1. 在其他设备退出 RimWorld，等 Steam 显示云同步完成。手机上也先退出游戏。
2. 在「工坊 → 账号」连接个人账号。也可以从云存档窗口跳转，登录完成后返回存档页重新打开窗口。公开模组仍使用游客连接。
3. 查看账号、存档名、大小和修改时间。内容一致的存档没有传输按钮。「仅云端」可下载，「仅本地」可上传。「内容不同」需要手动决定保留哪份作为当前版本。时间只供参考。
4. 替换本地前，原本地文件会备份到手机。替换云端前，原云端文件会先下载、校验并备份到手机。备份名称以 Backup- 开头，可在游戏存档列表中直接读取。备份不会自动上传。
5. 操作后会刷新清单。关闭弹窗不会取消已提交的操作。若出现超时或未确认，先刷新并在 [Steam 官方远程存储页](https://store.steampowered.com/account/remotestorageapp/?appid=294100) 核对，再决定是否重试。不要在电脑和手机上同时写同一份存档。

只处理 Saves 直接目录内的 .rws 文件，单文件上限 512 MiB。当前没有自动合并、双端删除或跨设备写锁。未知云路径、同名映射冲突、无效大小、损坏数据或不完整清单可能使同步停止，此时可用「官方网页」手动下载后导入。云存档不包含模组，读档前仍需核对游戏版本和模组顺序。

## 参考项目与技术来源

- [SlayTheAmethystModded 的 SteamCloudProtocolClient](https://github.com/ModinMobileSTS/SlayTheAmethystModded/blob/2c25e9bffe8b73cf4cb6b0df18b9ee7375003112/app/src/main/java/io/stamethyst/backend/steamcloud/SteamCloudProtocolClient.kt#L14-L41) 使用项目的 steam-protocol 建立 Steam CM 连接，通过 JavaSteam 的 Protobuf 消息调用 Cloud 服务。[构建配置](https://github.com/ModinMobileSTS/SlayTheAmethystModded/blob/2c25e9bffe8b73cf4cb6b0df18b9ee7375003112/app/build.gradle.kts#L654) 指定 JavaSteam 1.6.0。
- 连接层可以追溯到 [Apricityx/WorkshopAndroidDownloader](https://github.com/Apricityx/WorkshopAndroidDownloader/tree/5708ef76be2e77df43270692a29d1669578e5fb0/steam-protocol/src/main/kotlin/top/apricityx/workshop/steam/protocol)。与 [Slay 早期提交的相同目录](https://github.com/ModinMobileSTS/SlayTheAmethystModded/tree/0c97cec1419daadb57845cb025a6a2fee0089bae/steam-protocol/src/main/kotlin/top/apricityx/workshop/steam/protocol) 对照，10 个文件的 Git blob ID 相同，包括 OkHttpSteamCmSession.kt、SteamPacketCodec.kt 与 SteamAuthenticationClient.kt。后续代码有分化。
- [Longi94/JavaSteam](https://github.com/Longi94/JavaSteam) 是 [SteamRE/SteamKit](https://github.com/SteamRE/SteamKit) 的 Java 移植。Slay 的 [应用层](https://github.com/ModinMobileSTS/SlayTheAmethystModded/tree/2c25e9bffe8b73cf4cb6b0df18b9ee7375003112/app/src/main/java/io/stamethyst/backend/steamcloud) 另行实现了路径映射、按账号保存基准、三方比较、冲突规划和上传批次。可依次查看 SteamCloudPathMapper、SteamCloudSyncPlanner、SteamCloudSyncEngine 与 SteamCloudClient。
- RimeGua 直接使用既有的 [SteamKit2 3.4.0 Cloud 服务](https://github.com/SteamRE/SteamKit/blob/3.4.0/SteamKit2/SteamKit2/Base/Generated/SteamMsgCloud.cs#L2571)。参考项目的云同步源码许可未核实，本次独立实现 C# 和 Java 代码，没有引入参考项目源码或新的 Steam 登录依赖。

## 代码与协议

[CloudSavesDialog.java](../host/java/com/local/waylith/port/CloudSavesDialog.java) 按请求 ID 等待后台结果。[CloudCommands.cs](../workshop/CloudCommands.cs) 串行处理清单和传输，清单有效期 5 分钟。传输只接受最近一次清单的一次性票据和行号。账号、连接或登录操作序号变化时会拒绝继续。返回给启动器的数据不含下载地址、访问凭据或原始网络异常。

[CloudSaves.cs](../workshop/CloudSaves.cs) 负责路径映射、比较和文件操作。根据 [Valve 的 Auto-Cloud 说明](https://partner.steamgames.com/doc/features/cloud) 和 [294100 的 UFS 配置镜像](https://api.steamcmd.net/v1/info/294100)，本地路径为 home/unity3d/Ludeon Studios/RimWorld by Ludeon Studios/Saves。对已有文件保留服务器原始路径和大小写。新增文件优先使用清单中唯一的存档前缀，否则使用下列推定默认路径。

~~~text
%WinAppDataLocalLow%Ludeon Studios/RimWorld by Ludeon Studios/Saves/<名称>.rws
~~~

兼容 LinuxHome 和 MacAppSupport 对应根目录，验证 Windows 和 Unix 分隔符。真实账号的初次上传映射仍需用 PC 客户端实测。下载写入独立临时文件，支持原始数据和单文件 ZIP，校验长度和 Steam 提供的 SHA-1 后发布。上传使用快照。替换本地前与上传提交前都会重新核对文件，仍应避免其他设备并发修改。

[SteamCloudTransport.cs](../workshop/SteamCloudTransport.cs) 只使用个人账号，固定 AppID 294100。读取 GetAppFileChangelist 全量清单，用 ClientFileDownload 获取下载指令。上传依次调用 BeginAppUploadBatch、BeginHTTPUpload、HTTPS PUT、CommitHTTPUpload、CompleteAppUploadBatchBlocking，最后重新拉取清单核对哈希。仅接受 HTTPS 文件地址，不跟随重定向。网络异常时不自动重试可能已提交的写入。

## 复测

运行 [host/test-workshop.py](../host/test-workshop.py) 执行离线回归。[CloudSavesTest](../tests/CloudSavesTest.cs) 使用模拟云端覆盖文件传输、失败保护与路径检查。[CloudCommandsTest](../tests/CloudCommandsTest.cs) 用模拟服务覆盖真实 JSON 命令处理、账号隔离、重复提交和错误信息。正式 SteamKit2 接口需要另外编译完整的 PortWorkshopHost.dll。常规构建见 [BUILDING.md](../BUILDING.md)。

首次联网验收建议使用另存的测试档。先在 PC 建立独立测试档并退出游戏，手机核对清单和下载读档。再用另一个新名字从手机上传，核实 PC 同步和读档结果。最后仅对测试档做同名冲突、备份恢复、断网与切换账号检查。当前仅完成离线测试和构建校验。

真机验收时分别选个人、匿名和停止服务，冷启动验证上次选择。模拟断网和 Wi-Fi 切换，观察重连及冷却，确认不出现多次个人登录。记录游戏启动与退出的网络请求，确认没有清单、下载或上传命令。保持工坊空闲时检查游戏内进程列表，另测仍有模组下载的情况。
