package com.local.waylith.port;

import android.app.Activity;
import android.app.Dialog;
import android.text.InputType;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.nio.charset.StandardCharsets;

final class SteamGuardSheet {
    private SteamGuardSheet() {}

    private static EditText field(Activity a, LauncherUi.Palette p, String hint, boolean secret) {
        EditText input = LauncherUi.input(a, p, hint, "", secret);
        input.setSaveEnabled(false);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        input.setImeOptions(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING | EditorInfo.IME_FLAG_NO_EXTRACT_UI |
                (secret ? EditorInfo.IME_ACTION_DONE : EditorInfo.IME_ACTION_NEXT));
        if (!secret) input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        return input;
    }

    static Dialog show(Activity a, LauncherUi.Palette p, String challenge, boolean email) {
        boolean code = !challenge.isEmpty();
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        EditText user = field(a, p, "Steam 登录账号", false);
        EditText secret = field(a, p, code ? "5 位字母或数字" : "Steam 密码", true);
        if (!code) {
            box.addView(user);
            box.addView(LauncherUi.vGap(a, 8));
        }
        box.addView(secret);
        box.addView(LauncherUi.vGap(a, 12));
        TextView send = LauncherUi.primaryButton(a, p, code ? "提交验证码" : "下一步", null);
        send.setMinHeight(LauncherUi.dp(a, 44));
        box.addView(send);
        String hint = code ? (email ? "输入 Steam 邮件里的验证码。" : "输入 Steam App 令牌页的当前动态码。字母不分大小写。")
                : "工坊服务会将账号和密码提交给 Steam。密码和验证码不写入文件，仅加密保存登录令牌。";
        Dialog dlg = LauncherUi.showAppleDialog(a, code ? (email ? "邮件验证" : "Steam 手机令牌") : "App 验证",
                hint, box, null, false, null, "取消", () -> { user.getText().clear(); secret.getText().clear(); });
        if (dlg.getWindow() != null)
            dlg.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        send.setOnClickListener(v -> {
            String name = user.getText().toString().trim();
            if (!code && (name.isEmpty() || name.length() > 128 || name.contains("\n") || name.contains("\r"))) {
                user.setError("请输入 Steam 登录账号"); return;
            }
            String value = secret.getText().toString();
            if (code) value = GuardMailbox.normalize(value);
            if (value.isEmpty() || value.length() > 512) {
                secret.setError(code ? "请输入 5 位字母或数字" : "请检查密码"); return;
            }
            send.setEnabled(false);
            byte[] data = ((code ? "code\n" + challenge : "app\n" + name) + "\n" + value)
                    .getBytes(StandardCharsets.UTF_8);
            secret.getText().clear();
            user.getText().clear();
            dlg.dismiss();
            SteamGuardBridge.submit(a, data);
        });
        secret.setOnEditorActionListener((v, action, event) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            if (send.isEnabled()) send.performClick();
            return true;
        });
        return dlg;
    }
}
