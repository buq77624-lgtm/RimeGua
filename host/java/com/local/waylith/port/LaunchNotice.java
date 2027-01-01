package com.local.waylith.port;

/** Shared copy for the first opening and About. No account or network access. */
final class LaunchNotice {
    private LaunchNotice() {}

    static final String SEEN = "launcher_notice_seen_v1";
    static final String MESSAGE =
            "RimeGua 是基于 samilry 的 Port17 开发的免费开源启动器，与 Ludeon Studios 和 Valve 均无官方关联。"
            + "安装包不含游戏本体，请自行导入正版《环世界》。\n\n"
            + "第三方 Steam 登录存在账号风险。请只安装可信来源的模组，更新游戏或更换模组前请备份存档。";
    static final String THANKS =
            "感谢未闻花名开发 Steam 创意工坊浏览等功能。\n"
            + "感谢魔方对 RimeGua 的赞助与支持。";

    static boolean shouldShow(boolean seen, boolean showing) {
        return !seen && !showing;
    }
}
