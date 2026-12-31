package com.local.waylith.port;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.Gravity;
import android.widget.ImageView;
import android.view.ViewGroup;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;

import static com.local.waylith.port.LauncherUi.*;

/** Content only. The dialog owner manages its window, bitmap and filesystem callbacks. */
final class ModInspectorView {
    private ModInspectorView() {}

    static void addHeader(Context c, Palette p, LinearLayout sheet, LauncherBackend.ModInspectItem mod,
                          Bitmap preview) {
        LinearLayout heading = row(c);
        float width = dialogWidthPx(c,580) / c.getResources().getDisplayMetrics().density;
        if (preview != null) {
            int size = width < 365 || c.getResources().getConfiguration().fontScale > 1.3f ? 78 :
                    width < 490 ? 104 : 134;
            ImageView cover = new ImageView(c);
            cover.setBackground(roundRect(c, p.inputBg, p.cardBorder, 11));
            cover.setClipToOutline(true);
            cover.setScaleType(ImageView.ScaleType.FIT_CENTER);
            cover.setImageBitmap(preview);
            heading.addView(cover, new LinearLayout.LayoutParams(dp(c,size),dp(c,size*.625f)));
            heading.addView(hGap(c,12));
        }
        LinearLayout identity = new LinearLayout(c);
        identity.setOrientation(LinearLayout.VERTICAL);
        identity.addView(text(c, mod.name, width < 365 ? 16 : 18, p.label, true));
        if (mod.author != null && !mod.author.isEmpty()) {
            TextView author = text(c, "作者  " + mod.author, 12, p.secondary, false);
            author.setPadding(0,dp(c,5),0,0);
            identity.addView(author);
        }
        heading.addView(identity,new LinearLayout.LayoutParams(0,-2,1));
        sheet.addView(heading);
        HorizontalScrollView badgeScroll = new HorizontalScrollView(c);
        badgeScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout badges = row(c);
        badges.setPadding(0, dp(c, 12), 0, dp(c, 6));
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
        badges.addView(tag(c, mod.supportedVersions == null || mod.supportedVersions.trim().isEmpty() ? "版本未声明" :
            sup17 ? "支持 1.7" : "未声明 1.7",
            sup17 ? p.inputBg : p.orangeTint, sup17 ? p.secondary : p.orange));
        badges.addView(hGap(c, 6));
        if (mod.dllCount > 0)
        {
            badges.addView(tag(c, mod.preppedV16 ? ("已预编译 · " + mod.dllCount + " DLL") : ("待预编译 · " + mod.dllCount + " DLL"),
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

    static void binding(Context c, Palette p, LinearLayout body, String binding, Runnable manage) {
        LinearLayout bar = row(c);
        bar.setMinimumHeight(dp(c,44));
        bar.setBackground(tapBg(c,0,p.rowPressed,0,10));
        bar.addView(text(c,"更新来源",13,p.secondary,false));
        TextView target = text(c,binding + "  ›",13,p.accent,true);
        target.setGravity(Gravity.END);
        bar.addView(target,new LinearLayout.LayoutParams(0,-2,1));
        bar.setFocusable(true);
        bar.setOnClickListener(v -> manage.run());
        attachPressMotion(bar);
        body.addView(bar);
    }

    private static void field(LinearLayout box, Palette p, String label, String value) {
        if (value == null || value.trim().isEmpty()) return;
        Context c = box.getContext();
        if (box.getChildCount() > 0) box.addView(vGap(c,12));
        if (!label.isEmpty()) box.addView(text(c,label,12,p.secondary,true));
        TextView content = text(c,value,13,p.label,false);
        content.setTextIsSelectable(true);
        content.setLineSpacing(dp(c,2),1f);
        content.setPadding(0,dp(c,3),0,0);
        box.addView(content);
    }

    private static void dependencies(LinearLayout box, Palette p, LauncherBackend.ModDetailInfo detail) {
        if (detail.dependencyRows.size() != detail.dependencies.size()) {
            field(box,p,"",String.join("\n",detail.dependencies));
            return;
        }
        Context c = box.getContext();
        for (ModWorkshop.Dependency dep : detail.dependencyRows) {
            if (box.getChildCount() > 0) box.addView(vGap(c,12));
            LinearLayout line = row(c);
            TextView title = text(c,dep.name.isEmpty() ? dep.id : dep.name,14,p.label,true);
            if (dep.name.isEmpty()) title.setTextIsSelectable(true);
            boolean active = dep.state == ModWorkshop.Dependency.State.ACTIVE;
            TextView state = tag(c,dep.state.text,active ? p.greenTint : p.orangeTint,p.label);
            if (screenWidthDp(c) < 380 || c.getResources().getConfiguration().fontScale > 1.25f) {
                line.setOrientation(LinearLayout.VERTICAL);
                line.addView(title);
                line.addView(vGap(c,4));
            } else {
                line.addView(title,new LinearLayout.LayoutParams(0,-2,1));
                line.addView(hGap(c,8));
            }
            line.addView(state);
            box.addView(line);
            if (!dep.name.isEmpty()) {
                TextView id = text(c,dep.id,12,p.secondary,false);
                id.setTextIsSelectable(true);
                box.addView(id);
            }
            if (dep.alternative != null) box.addView(text(c,"替代项  " + dep.alternative,12,p.secondary,false));
        }
    }

    static void addSummary(Context c, Palette p, LinearLayout body, LauncherBackend.ModInspectItem mod,
            LauncherBackend.ModDetailInfo detail, String path, int missing, Runnable steam, Runnable source, Runnable dismiss) {
        if (missing > 0) {
            body.addView(text(c, "缺少 " + missing + " 个前置模组", 14, p.red, true));
            LinearLayout row = row(c);
            if (steam != null) addButton(c,row,tintedButton(c,p,"工坊搜前置",v->{dismiss.run(); steam.run();}));
            if (source != null) addButton(c,row,tintedButton(c,p,"模组源搜前置",v->{dismiss.run(); source.run();}));
            body.addView(row);
        }
        if (detail != null && !detail.incompatibleWith.isEmpty())
            body.addView(text(c, "声明冲突 · " + String.join("、", detail.incompatibleWith), 13, p.orange, true));
        if (detail != null) {
            InspectorSection.introduction(body,p,detail.description,detail.descriptionTruncated);
            int required = detail.dependencies.size();
            if (required > 0)
                InspectorSection.add(body,p,"前置依赖",required,box -> dependencies(box,p,detail));
            int rules = detail.loadAfter.size() + detail.loadBefore.size();
            if (rules > 0)
                InspectorSection.add(body,p,"加载顺序",rules,box -> {
                    field(box,p,"这些模组先加载",String.join("\n",detail.loadAfter));
                    field(box,p,"这些模组后加载",String.join("\n",detail.loadBefore));
                });
        }
        InspectorSection.add(body,p,"ID 与文件位置",0,box -> {
            field(box,p,"模组 ID",mod.packageId == null || mod.packageId.isEmpty() ? "未声明" : mod.packageId);
            field(box,p,"支持版本",mod.supportedVersions);
            field(box,p,"目录名称",mod.folderName);
            field(box,p,"存放路径",path);
        });
    }

    static LinearLayout footer(Context c, Palette p, Runnable dismiss, Runnable workshop, Runnable source,
            Runnable dir, Runnable about, Runnable copy, Runnable history) {
        LinearLayout buttons = row(c);
        java.util.List<String> labels = new java.util.ArrayList<>();
        java.util.List<Runnable> actions = new java.util.ArrayList<>();
        if (history != null) { labels.add("历史版本"); actions.add(history); }
        if (copy != null) { labels.add("复制 ID"); actions.add(copy); }
        if (about != null) { labels.add("查看 About.xml"); actions.add(about); }
        if (dir != null) { labels.add("进入目录"); actions.add(() -> { dismiss.run(); dir.run(); }); }
        if (workshop != null) addButton(c,buttons,tintedButton(c,p,"工坊搜索",v->{dismiss.run();workshop.run();}));
        if (source != null) addButton(c,buttons,tintedButton(c,p,"模组源",v->{dismiss.run();source.run();}));
        if (!labels.isEmpty()) addButton(c,buttons,neutralButton(c,p,"更多",v ->
                showAppleChoiceListDialog(c,"模组操作","",labels,-1,index -> actions.get(index).run())));
        addButton(c,buttons,primaryButton(c,p,"关闭",v->dismiss.run()));
        return buttons;
    }

    private static void addButton(Context c, LinearLayout row, TextView button) {
        if (row.getChildCount() > 0) row.addView(hGap(c,6));
        button.setMinHeight(dp(c,44));
        button.setTextSize(screenWidthDp(c) < 380 ? 12 : 13);
        button.setPadding(dp(c,2),dp(c,10),dp(c,2),dp(c,10));
        row.addView(button,new LinearLayout.LayoutParams(0,-2,1f));
    }
}
