package com.local.waylith.port;

import com.local.waylith.port.LauncherBackend.FileEntry;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TimeZone;

public final class FileSelectionTest {
    private static int checks;
    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }

    private static FileEntry entry(String parent, String name) {
        FileEntry file = new FileEntry();
        file.file = new File(parent, name);
        file.name = name;
        return file;
    }

    private static String key(FileEntry e) { return e.file.getAbsolutePath(); }

    public static void main(String[] args) {
        FileEntry hidden = entry("old", "A.zip");
        List<FileEntry> files = Arrays.asList(entry("mods","A.zip"), entry("mods","protected"),
                entry("mods","403"), entry("mods","4"), entry("mods","b.ZIP"));
        FileSelection model = new FileSelection(f -> f.equals(files.get(1).file));
        List<FileEntry> view = new ArrayList<>();
        FileSelection.filter(files, view, "  ZIP ", null);
        check(view.equals(Arrays.asList(files.get(0),files.get(4))), "case and whitespace");
        Set<String> selected = new LinkedHashSet<>();
        selected.add(key(files.get(2)));
        model.toggleAll(view,selected);
        check(selected.size()==3 && selected.contains(key(files.get(2))), "toggle preserves hidden selection");
        check(model.collect(files, selected).equals(Arrays.asList(files.get(0),files.get(2),files.get(4))),
                "batch uses directory order including hidden selection");
        model.toggleAll(view, selected);
        check(selected.equals(Collections.singleton(key(files.get(2)))), "deselect visible only");
        FileSelection.filter(files,view,"测试",Collections.singletonMap("403","测试 MOD"));
        check(view.equals(Collections.singletonList(files.get(2))), "mod name at root");
        FileSelection.filter(files,view,"测试",null);
        check(view.isEmpty(), "no mod aliases elsewhere");
        FileSelection.filter(null,view,"",null);
        check(view.isEmpty(), "no cached list");
        FileSelection.filter(files,view,"",null);
        check(view.equals(files), "no filter");
        check(FileSelection.position(view,key(hidden))==-1, "anchor uses path");
        check(FileSelection.position(view,key(files.get(2)))==2, "anchor position");
        check(FileSelection.position(view,null)==-1, "anchor cleared");
        selected.add(key(hidden));
        selected.add(key(files.get(1)));
        check(model.collect(files,selected).equals(Collections.singletonList(files.get(2))), "stale and protected");
        check(model.collect(null,selected).isEmpty(), "batch during refresh");
        check(model.state(files.subList(1,2),selected)==FileSelection.Visible.NONE_SELECTABLE, "protected only");

        int spans = 0;
        for (int mask=0; mask<32; mask++) {
            Set<String> original = new LinkedHashSet<>();
            original.add(key(hidden));
            for (int i=0;i<5;i++) if (i!=1 && (mask & (1<<i))!=0) original.add(key(files.get(i)));
            selected.clear();
            selected.addAll(original);
            model.invert(files,selected);
            model.invert(files,selected);
            check(selected.equals(original), "invert twice");
            model.toggleAll(files,selected);
            check(model.state(files,selected)==(original.size()==5 ? FileSelection.Visible.PARTIAL_OR_EMPTY
                    : FileSelection.Visible.ALL), "all selectable");
            for (int anchor=0;anchor<5;anchor++) {
                for (boolean add : new boolean[]{false,true}) {
                    for (int end : new int[]{0,4,2,1,3,0,5,-1,anchor}) {
                        Set<String> expected = new LinkedHashSet<>(original);
                        for (int i=0;i<5;i++) {
                            if (i==1 || i<Math.min(anchor,end) || i>Math.max(anchor,end)) continue;
                            if (add) expected.add(key(files.get(i)));
                            else expected.remove(key(files.get(i)));
                        }
                        model.swipe(files,selected,original,anchor,end,add);
                        check(new ArrayList<>(selected).equals(new ArrayList<>(expected)), "swipe span and order");
                        spans++;
                    }
                }
            }
        }

        SimpleDateFormat dates = new SimpleDateFormat("MM/dd HH:mm", Locale.US);
        dates.setTimeZone(TimeZone.getTimeZone("UTC"));
        FileEntry e = files.get(2);
        e.displayLocation = "Downloads";
        check(FileRows.title(e,"Mod").equals("Mod  (403)"), "mod label");
        check(FileRows.title(e,"403").equals("403"), "same label");
        check(FileRows.subtitle(e,dates,true).equals("0 B · 01/01 00:00 · Downloads"), "export location");
        check(FileRows.subtitle(e,dates,false).equals("0 B · 01/01 00:00"), "alternate layout");
        e.isDir = true;
        e.childCount = -1;
        check(FileRows.subtitle(e,dates,true).equals("文件夹 · 01/01 00:00"), "unknown folder count");
        e.childCount = 0;
        check(FileRows.subtitle(e,dates,true).contains("0 项"), "empty directory");
        check(FileBatchBar.message(true,true,true,2).contains("后台"), "busy takes priority");
        check(FileBatchBar.message(false,true,false,2).contains("起点"), "hidden anchor");
        check(FileBatchBar.message(false,true,true,2).contains("已选 2"), "visible anchor");
        check(FileBatchBar.inlineMessage(true,2,6).equals("正在执行批量操作…"), "inline busy takes priority");
        check(FileBatchBar.inlineMessage(false,0,0).startsWith("已选 0 / 0 项"), "no selectable entries");
        check(FileBatchBar.inlineMessage(false,2,6).startsWith("已选 2 / 6 项"), "filtered selection");
        check(FileBatchBar.inlineMessage(false,400,400).startsWith("已选 400 / 400 项"), "expanded selection");
        System.out.println("PASS file selection " + checks + " checks, " + spans + " swipe cases");
    }
}
