package com.local.waylith.port;

import android.content.Context;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import static com.local.waylith.port.LauncherUi.*;

/** Content only. The dialog owner manages its window, bitmap and filesystem callbacks. */
final class ModInspectorView {
    private ModInspectorView() {}

    static void addHeader(Context c, LauncherUi.Palette p, LinearLayout sheet, LauncherBackend.ModInspectItem mod) {
        sheet.addView(text(c, mod.name, 18f, p.label, true));
        HorizontalScrollView badgeScroll = new HorizontalScrollView(c);
        badgeScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout badges = row(c);
        badges.setPadding(0, dp(c, 8), 0, dp(c, 10));
        if (mod.active)
        {
            badges.addView(tag(c, "已启用 #" + mod.loadOrder, p.greenTint, p.green));
        }
        else
        {
            badges.addView(tag(c, "未启用", p.inputBg, p.secondary));
        }
        badges.addView(hGap(c, 6));
        boolean sup17 = LauncherBackend.modSupports17(mod);
        badges.addView(tag(c, sup17 ? "1.7 兼容" : "旧版声明",
            sup17 ? p.inputBg : p.orangeTint, sup17 ? p.secondary : p.orange));
        badges.addView(hGap(c, 6));
        if (mod.dllCount > 0)
        {
            badges.addView(tag(c, mod.preppedV16 ? ("C# · " + mod.dllCount + " DLL (v16)") : ("待预编译 · " + mod.dllCount + " DLL"),
                mod.preppedV16 ? p.accentTint : p.orangeTint, mod.preppedV16 ? p.accent : p.orange));
        }
        else
        {
            badges.addView(tag(c, "纯 XML / 资源", p.inputBg, p.secondary));
        }
        if (mod.aiFileCount > 0)
        {
            badges.addView(hGap(c, 6));
            badges.addView(tag(c, "AI 汉化 " + mod.aiFileCount, p.accentTint, p.accent));
        }
        else if (mod.hasCnFolder)
        {
            badges.addView(hGap(c, 6));
            badges.addView(tag(c, "内置中文", p.greenTint, p.green));
        }
        badgeScroll.addView(badges);
        sheet.addView(badgeScroll);
    }

    static String metadata(LauncherBackend.ModInspectItem mod, LauncherBackend.ModDetailInfo detail, String displayPath) {
        StringBuilder sb = new StringBuilder();
        sb.append("PackageId：").append(mod.packageId != null && !mod.packageId.isEmpty() ? mod.packageId : "未声明").append('\n');
        sb.append("目录名称：").append(mod.folderName).append('\n');
        if (mod.author != null && !mod.author.isEmpty()) sb.append("作者：").append(mod.author).append('\n');
        if (mod.supportedVersions != null && !mod.supportedVersions.isEmpty()) sb.append("支持版本：").append(mod.supportedVersions).append('\n');
        sb.append("存放路径：").append(displayPath);

        if (detail != null)
        {
            if (!detail.dependencies.isEmpty())
            {
                sb.append("\n\n【前置依赖 modDependencies】\n• ").append(String.join("\n• ", detail.dependencies));
            }
            if (!detail.loadAfter.isEmpty())
            {
                sb.append("\n\n【需后加载 loadAfter】\n").append(String.join("、", detail.loadAfter));
            }
            if (!detail.loadBefore.isEmpty())
            {
                sb.append("\n\n【需先加载 loadBefore】\n").append(String.join("、", detail.loadBefore));
            }
            if (!detail.incompatibleWith.isEmpty())
            {
                sb.append("\n\n【已知冲突 incompatibleWith】\n").append(String.join("、", detail.incompatibleWith));
            }
            if (detail.description != null && !detail.description.isEmpty())
            {
                sb.append("\n\n【模组简介】\n").append(detail.description);
            }
        }
        return sb.toString();
    }

    static void addMetadata(Context c, LauncherUi.Palette p, LinearLayout sheet, int screenH,
                            LauncherBackend.ModInspectItem mod, LauncherBackend.ModDetailInfo detail, String displayPath) {
        final int maxH = (int) (screenH * (screenHeightDp(c) < 480f ? 0.34f : 0.42f));
        ScrollView sv = new ScrollView(c)
        {
            @Override protected void onMeasure(int wSpec, int hSpec)
            {
                super.onMeasure(wSpec, MeasureSpec.makeMeasureSpec(maxH, MeasureSpec.AT_MOST));
            }
        };
        sv.setBackground(roundRect(c, p.dark ? 0xFF100F0D : 0xFFF3F0EA, p.separator, 12f));
        sv.setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12));

        TextView metaTv = text(c, metadata(mod, detail, displayPath), 12.5f, p.secondary, false);
        metaTv.setLineSpacing(dp(c, 3.5f), 1f);
        sv.addView(metaTv, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sheet.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    static LinearLayout actions(Context c, LauncherUi.Palette p, Runnable dismiss, Runnable onOpenDir,
                                Runnable onViewAbout, Runnable onCopyId, Runnable onHistory) {
        LinearLayout buttons = row(c);
        buttons.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        if (onHistory != null) {
            buttons.addView(tintedButton(c, p, "历史版本", v -> { dismiss.run(); onHistory.run(); }));
            buttons.addView(hGap(c, 8));
        }
        if (onCopyId != null) {
            buttons.addView(neutralButton(c, p, "复制 ID", v -> onCopyId.run()));
            buttons.addView(hGap(c, 8));
        }
        if (onViewAbout != null) {
            buttons.addView(tintedButton(c, p, "About.xml", v -> { dismiss.run(); onViewAbout.run(); }));
            buttons.addView(hGap(c, 8));
        }
        if (onOpenDir != null) {
            buttons.addView(tintedButton(c, p, "进入目录", v -> { dismiss.run(); onOpenDir.run(); }));
            buttons.addView(hGap(c, 8));
        }
        buttons.addView(primaryButton(c, p, "关闭", v -> dismiss.run()));
        return buttons;
    }
}
