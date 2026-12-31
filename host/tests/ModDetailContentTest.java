package com.local.waylith.port;

import java.util.*;
import com.local.waylith.port.LauncherBackend.ModDetailInfo;
import com.local.waylith.port.LauncherBackend.ModInspectItem;
import com.local.waylith.port.ModWorkshop.Dependency;

public final class ModDetailContentTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) {
        ModDetailInfo info = new ModDetailInfo();
        char[] chars = new char[ModDescription.LIMIT + 20];
        Arrays.fill(chars, '字');
        String longText = new String(chars);
        for (int n : new int[]{0,1,599,600,601,899,900,901,4096,ModDescription.LIMIT}) {
            String value = longText.substring(0,n);
            ModOrderMetadata.parse("<ModMetaData><description>" + value + "</description></ModMetaData>").applyDescription(info);
            check(info.description.equals(value) && !info.descriptionTruncated);
        }
        ModDescription.set(info,longText.substring(0,ModDescription.LIMIT-1) + "\ud83c\udf1f");
        check(info.descriptionTruncated && info.description.endsWith("字…"));
        ModDescription.set(info,"<b>一</b>\r\n\r\n  \n\n二\n三");
        check(info.description.equals("一\n\n二\n三") && !info.descriptionTruncated);
        ModDescription.set(info,null);
        check(info.description.isEmpty());
        ModInspectItem m = new ModInspectItem();
        m.dependencyHints.put("a",new ModWorkshop.Target("a","A · X",""));
        m.depAlternatives.put("a",Collections.singletonList("b"));
        Map<String,ModInspectItem> local = new HashMap<>();
        for (int mask=0;mask<16;mask++) {
            local.clear();
            Set<String> enabled = new HashSet<>();
            for (int i=0;i<2;i++) {
                String id = i==0 ? "a" : "b";
                ModInspectItem dep = new ModInspectItem();
                dep.name = id;
                if ((mask & (1<<i))!=0) local.put(id,dep);
                if ((mask & (4<<i))!=0) enabled.add(id);
            }
            Dependency row = ModWorkshop.dependency(m,"a",local,enabled);
            boolean active = (mask & 5)==5 || (mask & 10)==10;
            check(row.name.equals("A · X") && row.id.equals("a"));
            check(row.state==(active ? Dependency.State.ACTIVE :
                    local.isEmpty() ? Dependency.State.MISSING : Dependency.State.DISABLED));
            check((row.alternative!=null)==(local.containsKey("b") && (!local.containsKey("a") ||
                    !enabled.contains("a") && enabled.contains("b"))));
        }
        check(ModWorkshop.dependency(m,"ludeon.rimworld",local,Collections.emptySet()).state==Dependency.State.OFFICIAL);
        System.out.println("PASS description length, surrogate pair, paragraphs and alternative dependencies");
    }
}
