package com.local.waylith.port;

import android.app.Activity;
import android.os.Bundle;
import android.widget.Toast;

/**
 * "导出日志" desktop shortcut entry — now unified with LauncherUi's Apple-style modal sheet.
 */
public final class ExportLogsActivity extends Activity
{
    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null && savedInstanceState.getBoolean("exporting")) {
            finish();
            return;
        }
        new android.app.AlertDialog.Builder(this)
            .setTitle("导出诊断日志？")
            .setMessage("日志包含设备信息、模组列表和运行记录，将保存到下载目录。分享前请检查个人信息。")
            .setNegativeButton("取消", (dialog, which) -> finish())
            .setOnCancelListener(dialog -> finish())
            .setPositiveButton("导出", (dialog, which) -> exportConfirmed())
            .show();
    }

    private boolean exporting;

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putBoolean("exporting", exporting);
        super.onSaveInstanceState(out);
    }

    private void exportConfirmed() {
        if (exporting) return;
        exporting = true;
        new Thread(new Runnable()
        {
            @Override
            public void run()
            {
                final String where = Diagnostics.export(ExportLogsActivity.this, null);
                runOnUiThread(new Runnable()
                {
                    @Override
                    public void run()
                    {
                        String text = where != null
                            ? "日志已保存到：\n" + where + "\n\n已遮盖常见密钥，分享前请检查内容。"
                            : "日志导出失败，请检查存储空间。";
                        if (isFinishing() || isDestroyed())
                        {
                            Toast.makeText(getApplicationContext(), text, Toast.LENGTH_LONG).show();
                            return;
                        }
                        try
                        {
                            LauncherUi.showAppleDialog(ExportLogsActivity.this, "导出诊断日志", text,
                                null, "好", false, null, null, new Runnable()
                                {
                                    @Override public void run() { finish(); }
                                });
                        }
                        catch (RuntimeException gone)
                        {
                            Toast.makeText(getApplicationContext(), text, Toast.LENGTH_LONG).show();
                            finish();
                        }
                    }
                });
            }
        }, "ExportLogs").start();
    }
}
