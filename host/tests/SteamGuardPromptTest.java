package com.local.waylith.port;

public class SteamGuardPromptTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) {
        SteamGuardPrompt both = new SteamGuardPrompt("NeedCode", "app_device", "A");
        check(both.approval && both.code && !both.email && both.hint.contains("批准") && both.hint.contains("5 位"));
        SteamGuardPrompt retry = new SteamGuardPrompt("NeedCode", "app_device_retry", "B");
        check(retry.approval && retry.code && retry.hint.contains("不正确"));
        SteamGuardPrompt app = new SteamGuardPrompt("WaitingApproval", "approval", "");
        check(app.approval && !app.code && !app.email && !app.hint.contains("动态码"));
        SteamGuardPrompt device = new SteamGuardPrompt("NeedCode", "device", "A");
        check(!device.approval && device.code && !device.email && !device.hint.contains("批准"));
        SteamGuardPrompt email = new SteamGuardPrompt("NeedCode", "email_retry", "B");
        check(email.email && email.code && !email.approval && email.hint.contains("邮件"));
        SteamGuardPrompt mix = new SteamGuardPrompt("NeedCode", "app_email", "B");
        check(mix.email && mix.code && mix.approval);
        check(!new SteamGuardPrompt("NeedCode", "app_device", "").code);
        check(!new SteamGuardPrompt("Online", "app_device", "OLD").code);
        check(!new SteamGuardPrompt("NeedCode", "unexpected", "A").code);
        check(!new SteamGuardPrompt("NeedCode", null, null).code);
        System.out.println("PASS App approval, device code, email, retry, stale and missing challenges");
    }
}
