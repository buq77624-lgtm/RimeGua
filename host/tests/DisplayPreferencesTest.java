package com.local.waylith.port;

import android.content.SharedPreferences;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

public final class DisplayPreferencesTest {
    private static void require(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        Map<String,Object> data=new HashMap<>();
        ClassLoader cl=DisplayPreferencesTest.class.getClassLoader();
        Object editor=Proxy.newProxyInstance(cl,new Class[]{SharedPreferences.Editor.class},(p,m,a)->{
            if (m.getName().startsWith("put")) data.put((String)a[0],a[1]);
            if ("remove".equals(m.getName())) data.remove(a[0]);
            return p;
        });
        SharedPreferences prefs=(SharedPreferences)Proxy.newProxyInstance(cl,new Class[]{SharedPreferences.class},
            (p,m,a)->m.getName().equals("edit")?editor:data.getOrDefault(a[0],a[1]));
        data.put("ui_style","ba");
        data.put("dark_theme",true);
        require(ThemeMode.read(prefs));
        ThemeMode.select(prefs,"default");
        require(!ThemeMode.read(prefs));
        ThemeMode.select(prefs,"ba");
        require(ThemeMode.read(prefs));
        ThemeMode.select(prefs,"gemini");
        require(!ThemeMode.read(prefs));
        ThemeMode.save(prefs,"gemini",true);
        ThemeMode.select(prefs,"default");
        require(!ThemeMode.read(prefs));
        ThemeMode.select(prefs,"gemini");
        require(ThemeMode.read(prefs));
        require(GameArea.parse("broken").full());
        require(GameArea.parse("-1,999").encode().equals("0,24"));
        require(GameArea.inner(1600,8)==1472 && GameArea.inner(720,12)==634);
        for(int i=0;i<=GameArea.MAX;i++) {
            GameArea area=new GameArea(i,GameArea.MAX-i);
            require(GameArea.parse(area.encode()).encode().equals(area.encode()));
            for(int size:new int[]{320,720,1081,1440,2400}) {
                int inner=GameArea.inner(size,i);
                require(inner>0 && inner<=size && (size-inner)%2==0);
            }
        }
        GameArea asymmetric = GameArea.parse("120,230,340,450");
        require(asymmetric.flip().encode().equals("340,450,120,230"));
        require(asymmetric.flip().flip().encode().equals(asymmetric.encode()));
        require(asymmetric.edge(0,9999).left==4660 && asymmetric.edge(0,9999).right==340);
        require(asymmetric.move(-900,1000).encode().equals("0,680,460,0"));
        require(GameArea.select(9200,9400,400,1000).encode().equals("400,1000,800,600"));
        for(int x=0;x<=10000;x+=500) for(int y=0;y<=10000;y+=500) {
            GameArea r=GameArea.select(x,y,10000-x,10000-y);
            require(r.left+r.right<=5000 && r.top+r.bottom<=5000);
            require(GameArea.parse(r.encode()).encode().equals(r.encode()));
            require(r.flip().flip().encode().equals(r.encode()));
            require(r.move(x-5000,y-5000).left+r.move(x-5000,y-5000).right==r.left+r.right);
        }
        System.out.println("PASS independent style preferences, legacy migration and game window bounds");
    }
}
