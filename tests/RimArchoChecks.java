package com.local.waylith.port;

import java.util.Arrays;
import java.util.List;

import com.local.waylith.port.LauncherBackend.ModDetailInfo;
import com.local.waylith.port.LauncherBackend.ModInspectItem;

/** Host JVM test. Put kxml2-2.3.0.jar before the Android SDK stub jar on the runtime classpath. */
public final class RimArchoChecks {
    private static int checks;

    private static void eq(Object expected, Object actual) {
        if (!expected.equals(actual))
            throw new AssertionError("Expected " + expected + ", got " + actual);
        checks++;
    }

    private static ModOrderMetadata xml(String fragment) {
        return ModOrderMetadata.parse("<ModMetaData><packageId>test.owner</packageId>" +
                fragment + "</ModMetaData>");
    }

    private static ModInspectItem item(ModOrderMetadata data) {
        ModInspectItem m = new ModInspectItem();
        data.applyTo(m);
        return m;
    }

    private static ModInspectItem stub(String id) {
        return item(ModOrderMetadata.parse("<ModMetaData><packageId>" + id + "</packageId></ModMetaData>"));
    }

    private static void explicitEmpty() {
        ModOrderMetadata data = xml(
                "<modDependencies><li><packageId>unlimitedhugs.hugslib</packageId>" +
                "<alternativePackageIds><li>old.alt</li></alternativePackageIds></li></modDependencies>" +
                "<modDependenciesByVersion><v1.6><li>old.dep</li></v1.6><v1.7/></modDependenciesByVersion>" +
                "<loadAfter><li>test.valid</li></loadAfter>" +
                "<loadBeforeByVersion><v1.7/></loadBeforeByVersion><loadBefore><li>old.before</li></loadBefore>" +
                "<incompatibleWith><li>test.valid</li></incompatibleWith>" +
                "<incompatibleWithByVersion><v1.7/></incompatibleWithByVersion>" +
                "<forceLoadAfter><li>test.force</li></forceLoadAfter>" +
                "<forceLoadAfterByVersion><v1.7/></forceLoadAfterByVersion>" +
                "<forceLoadBefore><li>test.end</li></forceLoadBefore>");
        ModInspectItem m = item(data);
        eq(true, m.dependencies.isEmpty());
        eq(true, m.depAlternatives.isEmpty());
        eq(Arrays.asList("test.valid"), m.loadAfter);
        eq(true, m.loadBefore.isEmpty());
        eq(true, m.incompatibleWith.isEmpty());
        eq(Arrays.asList("test.force"), m.forceLoadAfter);
        eq(Arrays.asList("test.end"), m.forceLoadBefore);
        ModDetailInfo detail = new ModDetailInfo();
        data.applyTo(detail);
        eq(true, detail.dependencies.isEmpty());
        eq(m.loadAfter, detail.loadAfter);
        eq(m.loadBefore, detail.loadBefore);
        eq(m.incompatibleWith, detail.incompatibleWith);
        eq(0, RimArchoOrderEngine.diagnose(null, Arrays.asList("test.valid", "test.owner"),
                Arrays.asList(m, stub("test.valid"))).errorCount);
    }

    private static void fallback() {
        String fields = "<loadAfterByVersion><v1.5><li>a.five</li></v1.5>" +
                "<v1.6><li>a.six</li></v1.6></loadAfterByVersion>" +
                "<loadAfter><li>a.general</li></loadAfter>" +
                "<loadBefore><li>b.general</li></loadBefore>" +
                "<loadBeforeByVersion><v1.5><li>b.five</li></v1.5></loadBeforeByVersion>" +
                "<incompatibleWith><li>c.general</li></incompatibleWith>" +
                "<incompatibleWithByVersion><v1.6/></incompatibleWithByVersion>";
        ModInspectItem older = item(xml(fields + "<supportedVersions><li>1.6</li>" +
                "<li>1.5</li><li>1.10</li><li>bad</li><li>1.4</li></supportedVersions>"));
        eq(Arrays.asList("a.six"), older.loadAfter);
        eq(Arrays.asList("b.general"), older.loadBefore);
        eq(true, older.incompatibleWith.isEmpty());
        eq(Arrays.asList("a.general"), item(xml(fields)).loadAfter);
        eq(Arrays.asList("a.five"), item(xml(fields +
                "<supportedVersions><li>1.5</li></supportedVersions>")).loadAfter);
        ModInspectItem current = item(xml(fields +
                "<supportedVersions><li>1.7.5041</li><li>1.6</li></supportedVersions>"));
        eq(Arrays.asList("a.general"), current.loadAfter);
        eq(Arrays.asList("c.general"), current.incompatibleWith);
    }

    private static void currentConflict() {
        ModOrderMetadata data = xml("<name>Test <b>Mod</b></name>" +
                "<incompatibleWith><li>old.conflict</li></incompatibleWith>" +
                "<incompatibleWithByVersion><v1.7><li>new.conflict</li></v1.7></incompatibleWithByVersion>" +
                "<loadBeforeByVersion><v1.7><li>test.other</li></v1.7></loadBeforeByVersion>" +
                "<supportedVersions><li>1.6</li></supportedVersions>");
        ModInspectItem m = item(data);
        eq("Test Mod", m.name);
        eq(Arrays.asList("new.conflict"), m.incompatibleWith);
        eq(Arrays.asList("test.other"), m.loadBefore);
        List<ModInspectItem> index = Arrays.asList(m, stub("old.conflict"), stub("new.conflict"));
        eq(1, RimArchoOrderEngine.diagnose(null, Arrays.asList("test.owner", "new.conflict"), index).errorCount);
        eq(0, RimArchoOrderEngine.diagnose(null, Arrays.asList("test.owner", "old.conflict"), index).errorCount);
    }

    private static void substitute() {
        ModOrderMetadata data = xml("<modDependencies><li><packageId>test.main</packageId>" +
                "<alternativePackageIds><li>old.alt</li></alternativePackageIds></li></modDependencies>" +
                "<modDependenciesByVersion><v1.7><li><packageId>Test.Main</packageId>" +
                "<displayName>Test &amp; Co</displayName><alternativePackageIds>" +
                "<li>Test.Alt_steam</li></alternativePackageIds></li></v1.7></modDependenciesByVersion>" +
                "<description>&lt;b&gt;Hello&lt;/b&gt;</description>");
        ModInspectItem m = item(data);
        eq(Arrays.asList("test.main"), m.dependencies);
        eq(Arrays.asList("test.alt"), m.depAlternatives.get("test.main"));
        ModDetailInfo detail = new ModDetailInfo();
        data.applyTo(detail);
        eq(Arrays.asList("Test & Co (Test.Main)"), detail.dependencies);
        eq("Hello", detail.description);
        List<ModInspectItem> index = Arrays.asList(m, stub("test.alt"), stub("old.alt"), stub("test.main"));
        List<String> active = Arrays.asList("test.owner", "Test.Alt_steam");
        eq(1, RimArchoOrderEngine.diagnose(null, Arrays.asList("old.alt", "test.owner"), index).errorCount);
        eq(0, RimArchoOrderEngine.diagnose(null, active, index).errorCount);
        List<String> sorted = RimArchoOrderEngine.sort(null, active, index).sortedIds;
        eq(Arrays.asList("test.alt_steam", "test.owner"), sorted);
        eq(Arrays.asList("test.owner", "Test.Alt_steam"), active);
        eq(sorted, RimArchoOrderEngine.sort(null, sorted, index).sortedIds);
        eq(0, RimArchoOrderEngine.diagnose(null, sorted, index).suggestedMoveCount);
        List<String> direct = Arrays.asList("test.main", "test.owner", "test.alt");
        eq(direct, RimArchoOrderEngine.sort(null, direct, index).sortedIds);
    }

    private static void workshopHints() {
        String link = "https://steamcommunity.com/sharedfiles/filedetails/?id=";
        ModInspectItem m = item(xml("<steamWorkshopUrl>" + link + "2012345678</steamWorkshopUrl>"
                + "<modDependencies><li><packageId>old.dep</packageId></li></modDependencies>"
                + "<modDependenciesByVersion><v1.7><li><packageId>Test.Main</packageId>"
                + "<displayName>Selected</displayName><steamWorkshopUrl>" + link + "2009463077</steamWorkshopUrl>"
                + "<alternativePackageIds><li>Test.Alt</li></alternativePackageIds>"
                + "</li></v1.7></modDependenciesByVersion>"));
        eq("2012345678", ModWorkshop.mod(m).query());
        java.util.Map<String, ModInspectItem> local = LauncherBackend.buildModLookupMap(Arrays.asList(m));
        List<ModWorkshop.Target> missing = ModWorkshop.missingForMod(m, local);
        eq(1, missing.size());
        eq("Selected", missing.get(0).label());
        eq("2009463077", missing.get(0).query());
        local.put("test.alt", stub("test.alt"));
        eq(0, ModWorkshop.missingForMod(m, local).size());
    }

    public static void main(String[] args) {
        workshopHints();
        explicitEmpty();
        fallback();
        currentConflict();
        substitute();
        System.out.println("RimArchoChecks passed " + checks + " checks");
    }
}
