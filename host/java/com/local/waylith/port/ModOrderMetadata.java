package com.local.waylith.port;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserFactory;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Read About.xml once per inspection. Both the index and details use the selected lists. */
final class ModOrderMetadata {
    private static final int MAJOR = 1, MINOR = 7;
    private static final String TARGET = "/v" + MAJOR + "." + MINOR;
    private static final String BY_VERSION = "byversion";

    private static final class Entry {
        String id = "", name = "", workshop = "";
        List<String> alternatives;
    }

    private final Map<String, List<Entry>> lists = new HashMap<>();
    final List<String> versions = new ArrayList<>();
    private String name = "", author = "", packageId = "", description = "";
    private String workshop = "";
    private String fallback;

    static ModOrderMetadata parse(String raw) {
        ModOrderMetadata data = new ModOrderMetadata();
        try {
            XmlPullParser p = XmlPullParserFactory.newInstance().newPullParser();
            p.setInput(new StringReader(raw));
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                if (p.getEventType() != XmlPullParser.START_TAG || p.getDepth() != 2) continue;
                String tag = p.getName().toLowerCase(Locale.US);
                switch (tag) {
                    case "steamworkshopurl": data.workshop = text(p); break;
                    case "name": data.name = text(p); break;
                    case "author": data.author = text(p); break;
                    case "packageid": data.packageId = text(p); break;
                    case "description": data.description = text(p); break;
                    case "supportedversions":
                        while (nextChild(p, 2)) {
                            if (!"li".equalsIgnoreCase(p.getName())) continue;
                            String version = text(p);
                            if (!version.isEmpty()) data.versions.add(version);
                        }
                        break;
                    case "moddependencies": case "loadafter": case "loadbefore":
                    case "incompatiblewith": case "forceloadafter": case "forceloadbefore":
                        data.readList(p, tag);
                        break;
                    case "moddependenciesbyversion": case "loadafterbyversion":
                    case "loadbeforebyversion": case "incompatiblewithbyversion":
                        String field = tag.substring(0, tag.length() - BY_VERSION.length());
                        while (nextChild(p, 2))
                            data.readList(p, field + "/" + p.getName().toLowerCase(Locale.US));
                        break;
                }
            }
        } catch (Exception ignored) {
            // Keep successfully read fields. LauncherBackend can still recover a malformed header.
        }
        data.fallback = data.olderVersion();
        return data;
    }

    // Stop at the parent's closing tag. Ignore descendants of unrecognized children.
    private static boolean nextChild(XmlPullParser p, int parent) throws Exception {
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.getEventType() == XmlPullParser.END_TAG && p.getDepth() == parent) return false;
            if (p.getEventType() == XmlPullParser.START_TAG && p.getDepth() == parent + 1) return true;
        }
        return false;
    }

    // Rich text in a label must not stop the parser before it reaches the order rules.
    private static String text(XmlPullParser p) throws Exception {
        int depth = p.getDepth();
        StringBuilder out = new StringBuilder();
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.getEventType() == XmlPullParser.END_TAG && p.getDepth() == depth) break;
            if (p.getEventType() == XmlPullParser.TEXT) out.append(p.getText());
        }
        return out.toString().trim();
    }

    private void readList(XmlPullParser p, String key) throws Exception {
        int depth = p.getDepth();
        List<Entry> entries = lists.get(key);
        if (entries == null) {
            entries = new ArrayList<>();
            lists.put(key, entries); // An explicit <v1.7/> suppresses the general list.
        }
        while (nextChild(p, depth)) {
            if (!"li".equalsIgnoreCase(p.getName())) continue;
            Entry entry = new Entry();
            if (key.startsWith("moddependencies")) readDependency(p, entry);
            else entry.id = text(p);
            if (!entry.id.isEmpty()) entries.add(entry);
        }
    }

    private static void readDependency(XmlPullParser p, Entry entry) throws Exception {
        int depth = p.getDepth();
        String plain = "";
        while (p.next() != XmlPullParser.END_DOCUMENT) {
            if (p.getEventType() == XmlPullParser.END_TAG && p.getDepth() == depth) break;
            if (p.getEventType() == XmlPullParser.TEXT && p.getDepth() == depth)
                plain = p.getText().trim();
            if (p.getEventType() != XmlPullParser.START_TAG || p.getDepth() != depth + 1) continue;
            String tag = p.getName();
            if ("packageId".equalsIgnoreCase(tag)) entry.id = text(p);
            else if ("steamWorkshopUrl".equalsIgnoreCase(tag)) entry.workshop = text(p);
            else if ("displayName".equalsIgnoreCase(tag)) entry.name = text(p);
            else if ("alternativePackageIds".equalsIgnoreCase(tag)) {
                entry.alternatives = new ArrayList<>();
                while (nextChild(p, depth + 1)) {
                    if ("li".equalsIgnoreCase(p.getName())) addId(entry.alternatives, text(p));
                }
            }
        }
        if (entry.id.isEmpty()) entry.id = plain;
    }

    // RimArcho #76: choose the newest older supported version once, not the nearest
    // available rule per field. A declaration of the current major.minor blocks fallback.
    private String olderVersion() {
        int bestMajor = -1, bestMinor = -1;
        for (String version : versions) {
            String[] parts = version.split("\\.", 3);
            if (parts.length < 2) continue;
            try {
                int major = Integer.parseInt(parts[0]), minor = Integer.parseInt(parts[1]);
                if (major == MAJOR && minor == MINOR) return null;
                if (major < 0 || minor < 0 || major > MAJOR || (major == MAJOR && minor > MINOR)) continue;
                if (major > bestMajor || (major == bestMajor && minor > bestMinor)) {
                    bestMajor = major;
                    bestMinor = minor;
                }
            } catch (NumberFormatException ignored) { }
        }
        return bestMajor < 0 ? null : "/v" + bestMajor + "." + bestMinor;
    }

    private List<Entry> selected(String field) {
        List<Entry> result = lists.get(field + TARGET);
        if (result == null && fallback != null) result = lists.get(field + fallback);
        if (result == null) result = lists.get(field);
        return result != null ? result : Collections.<Entry>emptyList();
    }

    private static String addId(List<String> target, String raw) {
        String id = LauncherBackend.normalizePkgId(raw);
        if (id.isEmpty() || id.contains(" ")) return "";
        if (!target.contains(id)) target.add(id);
        return id;
    }

    private void copyIds(String field, List<String> target) {
        for (Entry entry : selected(field)) addId(target, entry.id);
    }

    void applyTo(LauncherBackend.ModInspectItem item) {
        if (!workshop.isEmpty()) item.steamId = WorkshopCatalog.itemId(workshop);
        if (!name.isEmpty()) item.name = name;
        if (!author.isEmpty()) item.author = author;
        if (!packageId.isEmpty()) item.packageId = packageId;
        for (Entry entry : selected("moddependencies")) {
            String id = addId(item.dependencies, entry.id);
            if (!id.isEmpty() && (!entry.name.isEmpty() || !entry.workshop.isEmpty()))
                ModWorkshop.merge(item.dependencyHints, new ModWorkshop.Target(id, entry.name, entry.workshop));
            if (id.isEmpty() || entry.alternatives == null || entry.alternatives.isEmpty()) continue;
            List<String> alts = item.depAlternatives.get(id);
            if (alts == null) {
                alts = new ArrayList<>();
                item.depAlternatives.put(id, alts);
            }
            for (String alt : entry.alternatives) if (!alts.contains(alt)) alts.add(alt);
        }
        copyIds("loadafter", item.loadAfter);
        copyIds("loadbefore", item.loadBefore);
        copyIds("forceloadafter", item.forceLoadAfter);
        copyIds("forceloadbefore", item.forceLoadBefore);
        copyIds("incompatiblewith", item.incompatibleWith);
    }

    private void labels(String field, List<String> out, int limit) {
        for (Entry entry : selected(field)) {
            String label = entry.name.isEmpty() ? entry.id : entry.name + " (" + entry.id + ")";
            if (!out.contains(label)) out.add(label);
            if (out.size() == limit) break;
        }
    }

    void applyDescription(LauncherBackend.ModDetailInfo info) {
        String desc = description.replaceAll("<[^>]+>", "").trim();
        info.description = desc.length() > 900 ? desc.substring(0, 900) + "…" : desc;
    }

    void applyTo(LauncherBackend.ModDetailInfo info) {
        applyDescription(info);
        labels("moddependencies", info.dependencies, 20);
        labels("loadafter", info.loadAfter, 16);
        labels("loadbefore", info.loadBefore, 16);
        labels("incompatiblewith", info.incompatibleWith, 16);
    }
}
