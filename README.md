# RimeGua

**在安卓手机和平板上本地运行电脑版 RimWorld 1.7。**

[下载 1.0.8](https://github.com/buq77624-lgtm/rimworld-android-port/releases/tag/v1.0.8) · [开始使用](#开始使用) · [开发指南](docs/CUSTOMIZING.md) · [English](#english)

![RimeGua 启动器殖民地主题插画](host/assets/theme/colony_camp.png)

如果你想在手机上接着玩电脑上的殖民地，又不想每次换模组都连电脑，RimeGua 就是为这件事做的。

能在安卓上跑起来，靠的是上游 [Port17](https://github.com/samilry/rimworld-android-port)。它接上了游戏的窗口、Vulkan 渲染和 PC 模组运行环境。RimeGua 在这个基础上做了一个中文启动器，把导入游戏、换版本、排模组、管存档这些事放到手机上。

安装包不带游戏和 DLC。你需要从自己的电脑上导入正版游戏文件。导入后可以离线玩，下载工坊模组和在线翻译时才需要联网。

## 开始使用

1. 准备支持 Vulkan 的 **ARM64** 安卓设备，系统为 **Android 8.0 或更新版本**。1.0.8 的适配目标为 **RimWorld 1.7.5041**。
2. 下载签名 APK。同包名、同签名的旧版 RimeGua 可直接覆盖安装。重要存档可先在「版本与存档」备份。
3. 把电脑上的游戏目录打成标准 ZIP，复制到安卓设备。在启动器导入本体，确认识别出的版本和 DLC。
4. 打开「模组管理」，先导入模组 ZIP，再导入对应排序文件。检查缺失前置和冲突，保存排序。带程序集的模组可提前执行离线预编译。
5. 回到首页启动游戏。遇到黑屏、闪退或红字，可从启动器导出日志，在 Issue 里注明游戏版本、设备型号、模组列表和复现步骤。

## 打开启动器以后

| 入口 | 一般用来做什么 |
| --- | --- |
| **开始游玩** | 查看本体、模组、存档和可用内存，选择性能预设。首页卡片可拖动重排，支持默认、双子星和夏莱主题的明暗配色。 |
| **版本与存档** | 导入、切换游戏版本，导入与备份存档。点存档可核对运行环境，匹配后启动并读档。旧档通常只能核对游戏版本和模组 ID。 |
| **模组管理** | 双栏查看启用状态，拖动调序，批量启用或停用，自动排序并检查依赖。支持导入与保存 RML、排序快照，以及从本地备份回退单个模组。 |
| **工坊下载** | 在启动器登录 Steam，浏览并下载可访问的创意工坊内容。完成后在模组管理中检查前置、启用并保存排序。 |
| **AI 工具** | 通过自己配置的翻译接口扫描未汉化词条并在后台翻译。重新加载游戏后可查看生成的译文。 |
| **目录管理** | 查看数据位置、存档副本和模组备份。导出时可为标准 ZIP 命名。 |

「模组管理 → 方案与工具 → 离线预编译与体检」可提前处理带程序集的模组。下次启动能否复用缓存取决于模组文件和预处理规则是否有变化。自动排序后仍可按模组作者的要求手动调整。

## 进游戏后怎么操作

游戏内支持调整虚拟按键、双摇杆和 HUD 尺寸。图形选项提供帧率上限、运行策略与「最近采样」，可查看游戏更新频率、TPS、长帧及 GC 停顿。游戏速度优先模式下，触控时会暂时压缩单帧分给模拟的时间，以改善响应。

性能预设有极速、均衡和省内存三档。平时可以从均衡开始。省内存会更早释放暂时没用到的资源，重新用到时可能要多等一会儿。大档跑得怎么样，也跟机型、温度和模组搭配有关。

**TPS+ 2.0.3** 是可选的独立模组，主要减少小人找工作时的重复查询。可以在「方案与工具」安装内置版，或导入 Release 的独立 ZIP。先启用 Harmony，TPS+ 只留一份，并避免与 RimTurbo 或独立 MP+ 同时开启。实验性的预约末轮检查默认关闭，游戏内可用 60 秒开关对比查看跳过的查询、TPS 和长帧。[TPS+ 使用说明](mods/RimeGuaTPS/README.md)

## 我的游戏和模组能用吗？

1.0.8 主要适配游戏 1.7.5041。PC 模组可以直接按原目录导入，需要兼容处理的程序集由 ModPrep 准备。遇到红字，可以先看是不是少了前置。有些带原生扩展的模组，或者改到同一段游戏逻辑的模组，可能还要单独排查。模组「历史版本」只使用设备上已有的备份，回退前会保留当前版本。

## 代码结构

```mermaid
flowchart LR
  A["自己的 PC 本体与模组"] --> B["RimeGua 启动器"]
  B --> C["本体导入与模组预处理"]
  C --> D["Port17 安卓宿主 · CoreCLR · Vulkan"]
  D --> E["RimWorld 1.7 · 触控与 HUD"]
  F["可选 TPS+ 模组"] --> E
```

| 目录 | 职责 |
| --- | --- |
| [host/](host/) | Android 启动器、后台服务、原生宿主和 Vulkan 拦截层 |
| [setup/](setup/) · [patch/](patch/) · [hooks/](hooks/) | 本体导入、ModPrep 规则、运行时兼容和启动钩子 |
| [mobile/](mobile/) | 游戏内触控、HUD、帧率策略与性能诊断 |
| [workshop/](workshop/) | Steam 创意工坊下载服务 |
| [mods/RimeGuaTPS/](mods/RimeGuaTPS/) | 独立 TPS+ 模组 |

[源码构建](BUILDING.md) · [二次开发指南](docs/CUSTOMIZING.md) · [1.0.8 实现与验证记录](docs/ROADMAP-108.md) · [上游技术文档](docs/TECHNICAL.md) · [历史更新](CHANGELOG.md)

## 致谢与许可

| 项目 | 仓库 / 地址 | 借鉴与参考内容 |
|---|---|---|
| **Port17（上游核心）** | [samilry/rimworld-android-port](https://github.com/samilry/rimworld-android-port) | MIT 开源上游核心移植：.NET 10 CoreCLR、Waylith / Vulkan / GLFW / 音频原生层、`PortHooks` / `PortMobile` / `PortSetup` / `PortWorkshop` 基础架构 |
| **RimArcho** | [ToumanLin/RimArcho](https://github.com/ToumanLin/RimArcho) | 模组智能排序算法、强/弱拓扑约束分级与日志语料约束权重表（`observed.json`）、多版本管理及红字排错思路（见 `RimArchoOrderEngine.java` / `RimArchoRules.java`） |
| **RimCrow** | [Inky-Feather/RimCrow](https://github.com/Inky-Feather/RimCrow) | 双栏交互式模组工作台布局、模组缩略图缓存、依赖与异常高亮、拖拽排序、多方案/快照备份、贴图优化与日志分组诊断等桌面端模组管理器交互设计 |
| **AI 智能汉化网络（ATC）** | [as5611198/RimWorld-Auto-AI-Translation-Core](https://github.com/as5611198/RimWorld-Auto-AI-Translation-Core) · [Steam 工坊](https://steamcommunity.com/sharedfiles/filedetails/?id=3721659501) | 多 AI 供应商 / OpenAI 兼容接口接入、自动扫描 `Keyed` / `DefInjected` / `Defs` 未汉化词条、占位符与 XML 标签安全校验及边玩边译体验（见 `AiTranslateService.java`） |
| **RimSort & 社区排序规则库** | [RimSort/RimSort](https://github.com/RimSort/RimSort) · [RimSort/Community-Rules-Database](https://github.com/RimSort/Community-Rules-Database) | 社区模组排序规则库（`communityRules.json`）、`loadTop` / `loadBottom` 层级规范及模组排序规则生态 |

本仓库代码采用 [MIT 许可](LICENSE)。第三方组件按各自许可分发，详见 [许可目录](host/licenses/) 和 [NOTICE](host/licenses/NOTICE.txt)。RimWorld 是 Ludeon Studios 的商标，本项目与 Ludeon Studios 无关。游戏文件由玩家自行提供，第三方模组归各自作者所有。

### AI-assisted development / AI 开发致谢

- **Google Gemini**：协助早期 RimeGua 启动器代码的实现。
- **OpenAI Codex**：协助后续架构重构、测试与维护。

AI credits acknowledge development assistance, not official endorsement or direct repository access.

## English

RimeGua is an unofficial launcher and fork of [Port17](https://github.com/samilry/rimworld-android-port) for running the PC build of RimWorld locally on ARM64 Android devices with Vulkan. Release 1.0.8 targets RimWorld 1.7.5041. Import your own legally obtained PC game and DLC files.

The launcher supports game-version switching, saves, load-order editing, offline mod preparation, Steam Workshop downloads, translation tools, and file management. The optional TPS+ mod reduces repeated work queries and includes an in-game comparison tool.

[Downloads](https://github.com/buq77624-lgtm/rimworld-android-port/releases/tag/v1.0.8) · [Build instructions](BUILDING.md#english) · [Port17 technical overview](docs/OVERVIEW.en.md) · [License](LICENSE)
