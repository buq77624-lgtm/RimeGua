package com.local.waylith.port;

/** Render only the verification options offered by this Steam session. */
final class SteamGuardPrompt {
    final boolean approval, email, code;
    final String hint;

    SteamGuardPrompt(String state, String prompt, String challenge) {
        String method = prompt == null ? "" : prompt;
        boolean retry = method.endsWith("_retry");
        if (retry) method = method.substring(0, method.length() - "_retry".length());
        boolean needCode = "NeedCode".equals(state);
        boolean device = "device".equals(method) || "app_device".equals(method);
        email = needCode && ("email".equals(method) || "app_email".equals(method));
        approval = "WaitingApproval".equals(state)
                || (needCode && ("app_device".equals(method) || "app_email".equals(method)));
        code = needCode && (device || email) && challenge != null && !challenge.isEmpty();
        String text;
        if (approval) {
            text = "在 Steam 中核对并批准本次登录，返回后会自动继续。";
            if (code) text += email ? "也可输入邮件验证码。" : "也可输入 5 位动态码。";
        } else if (email) {
            text = "请查看 Steam 发来的邮件，输入其中的验证码。";
        } else if (code) {
            text = "打开 Steam 的「令牌」页，查看并输入当前的 5 位动态码。";
        } else {
            text = "正在获取验证方式…";
        }
        hint = retry && code ? "验证码不正确，请重试。\n" + text : text;
    }
}
