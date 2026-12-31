package com.local.waylith.port;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.Supplier;
import com.local.waylith.port.LauncherUi.Palette;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/** Shared toolbar for all orientations. Only the toolbar itself is a guide target. */
final class LauncherHeader {
    final LinearLayout bar;
    private final Context context;
    private final Palette pal;
    private final LauncherViewport screen;
    private final TextView version;
    private TextView launch;
    private final int side;

    LauncherHeader(Context context, Palette pal, LauncherViewport screen, Supplier<Bitmap> avatar,
                   Runnable home, Runnable versions) {
        this.context = context;
        this.pal = pal;
        this.screen = screen;
        side = dp(screen.sideMargin);
        bar = LauncherUi.row(context);
        bar.setPadding(side, dp(screen.landscape ? 3 : 7), side, dp(5));
        boolean small = screen.phone || screen.narrow;
        bar.addView(icon(small, home));
        bar.addView(LauncherUi.hGap(context, 7));

        LinearLayout title = new LinearLayout(context);
        title.setOrientation(LinearLayout.VERTICAL);
        LinearLayout line = LauncherUi.row(context);
        TextView name = LauncherUi.text(context, "环世界", small ? 15.5f : 18f, pal.label, true);
        if (pal.ba) {
            LauncherUi.attachLeadingBitmap(context, name, small ? 20f : 24f, avatar.get(), pal.dark);
        } else if (pal.gemini) {
            LauncherUi.attachLeadingSparkle(context, name, small ? 13f : 15f, true, false, pal.accent);
        }
        name.setSingleLine(true);
        click(name, home);
        line.addView(name);
        line.addView(LauncherUi.hGap(context, small ? 5 : 8));
        version = LauncherUi.goldTag(context, pal, "");
        version.setSingleLine(true);
        if (screen.portrait) {
            version.setTextSize(10.5f);
            version.setPadding(dp(7), dp(3), dp(7), dp(3));
        }
        click(version, versions);
        line.addView(version);
        title.addView(line);
        if (!small && !screen.shortHeight) {
            title.addView(LauncherUi.kicker(context, pal, pal.ba
                    ? "夏莱 // " + (pal.dark ? "S.C.H.A.L.E 普拉娜" : "S.C.H.A.L.E 阿罗娜")
                    : "RIMEGUA // SPATIAL LAUNCHER"));
        }
        bar.addView(title, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
    }

    private int dp(float value) { return LauncherUi.dp(context, value); }

    private void click(View view, Runnable action) {
        view.setClickable(true);
        view.setOnClickListener(v -> action.run());
        LauncherUi.attachPressMotion(view);
    }

    private View icon(boolean small, Runnable home) {
        FrameLayout wrap = new FrameLayout(context);
        wrap.setBackground(LauncherUi.roundRect(context, pal.card, pal.cardBorder, 10f));
        wrap.setElevation(dp(pal.dark ? 0 : 2));
        int pad = dp(small ? 3 : 4);
        wrap.setPadding(pad, pad, pad, pad);
        ImageView image = new ImageView(context);
        try { image.setImageDrawable(context.getApplicationInfo().loadIcon(context.getPackageManager())); }
        catch (Throwable ignored) {}
        int size = dp(small ? 24 : 30);
        wrap.addView(image, new FrameLayout.LayoutParams(size, size));
        click(wrap, home);
        return wrap;
    }

    void attach(LinearLayout shell, View progress, Runnable appearance, Runnable settings, Runnable start) {
        if (!screen.separateProgress) {
            bar.addView(progress);
            bar.addView(LauncherUi.hGap(context, 8));
        }
        TextView theme = LauncherUi.neutralButton(context, pal, "外观", v -> appearance.run());
        TextView tools = LauncherUi.tintedButton(context, pal, "设置", v -> settings.run());
        launch = LauncherUi.primaryButton(context, pal, "启动", v -> start.run());
        if (screen.actionIcons) {
            theme.setCompoundDrawables(new PanelIcon(PanelIcon.SUN, pal.label, dp(15)), null, null, null);
            tools.setCompoundDrawables(new PanelIcon(PanelIcon.SETTINGS, pal.accent, dp(15)), null, null, null);
        }
        int horizontal = dp(screen.portrait ? 10 : 14);
        for (TextView button : new TextView[]{theme, tools, launch}) {
            button.setPadding(horizontal, 0, horizontal, 0);
            button.setSingleLine(true);
            button.setTextSize(screen.phone ? 13 : 14);
            button.setMinimumHeight(dp(screen.landscape ? 34 : 39));
            button.setCompoundDrawablePadding(dp(4));
            bar.addView(LauncherUi.hGap(context, 5));
            bar.addView(button);
        }
        shell.addView(bar);
        if (screen.separateProgress) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            lp.leftMargin = lp.rightMargin = side;
            lp.bottomMargin = dp(4);
            shell.addView(progress, lp);
        }
    }

    void bind(Palette colors, LauncherBackend.DashboardStats stats, boolean home, boolean shortLaunch) {
        if (stats.gameProcessRunning) {
            version.setText("运行中 · " + HomeViews.shortVersion(stats.gameVersion));
            version.setBackground(LauncherUi.roundRect(context, colors.greenTint, 0, 99f));
            version.setTextColor(colors.green);
        } else if (stats.gameReady) {
            version.setText(HomeViews.shortVersion(stats.gameVersion));
            version.setBackground(LauncherUi.roundRect(context, colors.accentTint, 0, 99f));
            version.setTextColor(colors.accent);
        } else {
            version.setText("未导入");
            version.setBackground(LauncherUi.roundRect(context, colors.orangeTint, 0, 99f));
            version.setTextColor(colors.orange);
        }
        if (launch == null) return;
        launch.setText(stats.gameProcessRunning ? (shortLaunch ? "回游戏" : "回到游戏")
                : (shortLaunch ? "启动" : "开始游戏"));
        launch.setVisibility(home || (!stats.gameReady && !stats.gameProcessRunning) ? View.GONE : View.VISIBLE);
    }
}
