package com.local.waylith.port;

public final class LaunchNoticeTest {
    public static void main(String[] args) {
        if (!LaunchNotice.shouldShow(false, false)
                || LaunchNotice.shouldShow(false, true)
                || LaunchNotice.shouldShow(true, false)
                || LaunchNotice.shouldShow(true, true)) throw new AssertionError("notice state");
        if (!LaunchNotice.THANKS.contains("未闻花名开发 Steam 创意工坊浏览")
                || !LaunchNotice.THANKS.contains("魔方对 RimeGua 的赞助")) throw new AssertionError("credits");
        System.out.println("PASS first display, duplicate suppression and both credits");
    }
}
