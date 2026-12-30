package com.local.waylith.port;

import android.content.Context;
import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

/** Renders an existing digest or report. No log access, credentials or diagnosis requests. */
final class LogReportView {
    private LogReportView() {}

    static int visibleRows(LauncherBackend.LogErrorDigest digest) {
        return Math.min(24, digest.groups.size());
    }

    static String trace(LauncherBackend.LogErrorGroup g) {
        return "来源日志：" + g.sourceFile + "\n触发次数：" + g.count + " 次\n"
            + (!g.suspectedMod.isEmpty() ? ("本地疑似模组：" + g.suspectedMod + " (" + g.suspectedPkgId + ")\n") : "")
            + "\n【异常详情与堆栈】\n" + g.sampleTrace;
    }

    static void addErrors(Context context, LauncherUi.Palette pal, LinearLayout errCard,
                          LauncherBackend.LogErrorDigest digest, Consumer<LauncherBackend.LogErrorGroup> open) {
        if (digest == null)
        {
            errCard.addView(LauncherUi.settingRow(context, pal, "尚未扫描运行日志",
                "点击右上「扫描最新日志」，自动抓取 Player.log、Port17.log 与 record.txt 的异常并去重汇总", null));
        }
        else
        {
            String sum = "扫描来源：" + digest.sourcesSummary
                + " · 捕获 " + digest.totalErrorLines + " 次异常 · 去重后 " + digest.uniqueGroups + " 类";
            errCard.addView(LauncherUi.settingRow(context, pal,
                digest.groups.isEmpty() ? "未发现明显红字报错" : ("共检出 " + digest.uniqueGroups + " 类红字（点行看完整堆栈）"),
                sum,
                LauncherUi.tag(context, digest.groups.isEmpty() ? "健康" : (digest.groups.size() + " 条汇总"),
                    digest.groups.isEmpty() ? pal.greenTint : pal.redTint,
                    digest.groups.isEmpty() ? pal.green : pal.red)));

            int showCap = visibleRows(digest);
            for (int i = 0; i < showCap; i++)
            {
                final LauncherBackend.LogErrorGroup g = digest.groups.get(i);
                errCard.addView(LauncherUi.insetDivider(context, pal));
                LinearLayout row = LauncherUi.row(context);
                row.setBackground(LauncherUi.tapBg(context, 0x00000000, pal.rowPressed, 0, 0f));
                row.setPadding(LauncherUi.dp(context, 14), LauncherUi.dp(context, 9.5f), LauncherUi.dp(context, 14), LauncherUi.dp(context, 9.5f));
                row.setClickable(true);
                row.setFocusable(true);
                row.setOnClickListener(v -> open.accept(g));

                View bar = new View(context);
                bar.setBackground(LauncherUi.roundRect(context, pal.red, 0, 2f));
                row.addView(bar, new LinearLayout.LayoutParams(LauncherUi.dp(context, 3), LauncherUi.dp(context, 30)));
                row.addView(LauncherUi.hGap(context, 10));

                LinearLayout info = new LinearLayout(context);
                info.setOrientation(LinearLayout.VERTICAL);
                TextView ttl = LauncherUi.text(context, g.title, 12.5f, pal.label, true);
                ttl.setMaxLines(2);
                ttl.setEllipsize(TextUtils.TruncateAt.END);
                info.addView(ttl);

                String sub = g.sourceFile + (!g.suspectedMod.isEmpty() ? (" · 疑似：" + g.suspectedMod) : "");
                TextView subTv = LauncherUi.text(context, sub, 11f, !g.suspectedMod.isEmpty() ? pal.orange : pal.secondary, false);
                subTv.setPadding(0, LauncherUi.dp(context, 2), 0, 0);
                info.addView(subTv);
                row.addView(info, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                row.addView(LauncherUi.hGap(context, 8));
                row.addView(LauncherUi.tag(context, "×" + g.count, pal.redTint, pal.red));
                errCard.addView(row);
            }
        }
    }

    static void addReport(Context context, LauncherUi.Palette pal, LinearLayout aiCard,
                          boolean apiReady, String model, String report,
                          View.OnClickListener copy, View.OnClickListener mods) {
        String apiInfo = apiReady
            ? ("使用已配置模型：" + model + " · 将发送去重 Top15 红字 + 当前启用模组对照")
            : "尚未配置 AI 访问密钥或模型，请先点「配置接口」完成智能识别";
        aiCard.addView(LauncherUi.settingRow(context, pal, "诊断引擎", apiInfo,
            LauncherUi.tag(context, apiReady ? "已就绪" : "待配置", apiReady ? pal.greenTint : pal.orangeTint, apiReady ? pal.green : pal.orange)));
        aiCard.addView(LauncherUi.fullDivider(context, pal));

        LinearLayout repPad = new LinearLayout(context);
        repPad.setOrientation(LinearLayout.VERTICAL);
        repPad.setPadding(LauncherUi.dp(context, 16), LauncherUi.dp(context, 14), LauncherUi.dp(context, 16), LauncherUi.dp(context, 16));
        if (report.isEmpty())
        {
            repPad.addView(LauncherUi.text(context, "点击右上「AI 智能诊断」后，这里会生成：\n• 最可能引起报错的具体模组 / 缺失前置 / 版本冲突\n• 是否属于致命报错或无害警告\n• 可在「模组管理」直接执行禁用或调序的步骤", 12.5f, pal.secondary, false));
        }
        else
        {
            TextView rTv = LauncherUi.text(context, report, 13f, pal.label, false);
            rTv.setLineSpacing(LauncherUi.dp(context, 4), 1f);
            repPad.addView(rTv);
            repPad.addView(LauncherUi.vGap(context, 12));
            LinearLayout bRow = LauncherUi.row(context);
            bRow.addView(LauncherUi.neutralButton(context, pal, "复制诊断报告", copy));
            bRow.addView(LauncherUi.hGap(context, 8));
            bRow.addView(LauncherUi.tintedButton(context, pal, "前往模组管理 ›", mods));
            repPad.addView(bRow);
        }
        aiCard.addView(repPad);
    }
}
