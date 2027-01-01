package com.local.waylith.port;
import android.content.SharedPreferences;
import java.util.Arrays;

final class HomeLayout {
    static final String CARDS = "dashboard.cards.v1";
    static final String[] NAMES = {"启动与常用操作","性能档位","概览","启动工具","翻译与资源","工坊与诊断","外观与动画","主题横幅","Steam 云存档"};
    DashboardOrder sections, cards;
    int hidden, wide;

    HomeLayout(SharedPreferences prefs) {
        sections = new DashboardOrder(NAMES.length, prefs.getString("home.sections","0,1,2,7,3,4,5,6"));
        cards = new DashboardOrder(6, prefs.getString(CARDS,""));
        hidden = prefs.getInt("home.hidden",120) & 254;
        if (!prefs.getBoolean("home.cloudVisible",false)) hidden |= 1<<8;
        wide = prefs.getInt("home.span",128);
    }
    boolean shown(int id) { return (hidden & (1<<id)) == 0; }
    boolean full(int id) { return (wide & (1<<id)) != 0; }
    int[] visible(boolean banner) {
        int[] ids = new int[NAMES.length];
        int n=0;
        for(int i=0;i<NAMES.length;i++) {
            int id=sections.idAt(i);
            if (shown(id) && (id!=7 || banner)) ids[n++]=id;
        }
        return Arrays.copyOf(ids,n);
    }
    void reset() {
        sections=new DashboardOrder(NAMES.length,"0,1,2,7,3,4,5,6");
        cards=new DashboardOrder(6,"");
        hidden=120 | (1<<8);
        wide=128;
    }
    void save(SharedPreferences prefs) {
        prefs.edit().putString("home.sections",sections.encode()).putString(CARDS,cards.encode())
            .putBoolean("home.cloudVisible",shown(8)).putInt("home.hidden",hidden & 254).putInt("home.span",wide).apply();
    }
}
