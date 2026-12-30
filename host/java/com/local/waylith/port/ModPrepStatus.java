package com.local.waylith.port;

import java.io.File;
import java.util.*;

final class ModPrepStatus {
    private ModPrepStatus() {}
    static boolean current(String stamp) {
        if (stamp == null) return false;
        int end = stamp.indexOf('\n');
        String version = (end < 0 ? stamp : stamp.substring(0, end)).trim();
        return "v16".equals(version) || "v16+deps".equals(version);
    }
    static boolean assembly(String name) {
        String lower = name.toLowerCase(Locale.US);
        return lower.endsWith(".dll") || lower.endsWith(".rimunity");
    }

    static final class Inventory {
        final Set<File> files = new HashSet<>();
        boolean readable = true;
        boolean prepared;
    }

    // Full prechecks and freshly indexed mods use one directory walk for both
    // counts and validation. Include sibling version folders not in the old stamp.
    static Inventory inspect(File root, String stamp) {
        Inventory result = new Inventory();
        visit(root, 0, result);
        result.prepared = result.readable && !result.files.isEmpty() && verified(root, stamp, result.files);
        return result;
    }

    private static void visit(File dir, int depth, Inventory inventory) {
        if (depth > 6) return;
        File[] children = dir.listFiles();
        if (children == null) { inventory.readable = false; return; }
        for (File f : children) {
            String name = f.getName().toLowerCase(Locale.ROOT);
            if (name.startsWith(".") || name.equals("textures") || name.equals("languages") ||
                    name.equals("sounds") || name.equals("defs") || name.equals("patches") ||
                    name.equals("source") || name.equals("about") ||
                    (name.equals("rimunityruntime") && new File(f, "runtime.json").isFile())) continue;
            if (f.isDirectory()) visit(f, depth+1, inventory);
            else if (assembly(name)) inventory.files.add(f);
        }
    }

    /** Cached dashboard refresh checks known folders without a new tree traversal. */
    static boolean verified(File root, String stamp) {
        return verified(root, stamp, null);
    }

    private static boolean verified(File root, String stamp, Set<File> inventory) {
        if (!current(stamp)) return false;
        try {
            String[] lines=stamp.split("\\r?\\n");
            if (lines.length<2) return false;
            boolean checkedDependencies="v16+deps".equals(lines[0].trim());
            HashMap<File,Integer> folders=new HashMap<>();
            HashSet<File> listed=new HashSet<>();
            long written=new File(root,".port17-prepared").lastModified();
            for (int i=1;i<lines.length;i++) {
                String entry=lines[i];
                int sep=entry.lastIndexOf('\t');
                if (sep<=0) return false;
                String path=entry.substring(0,sep).replace('\\','/');
                if (path.startsWith("/") || ("/"+path+"/").contains("/../") || !assembly(path)
                        || !listed.add(new File(root,path))) return false;
                File f=new File(root,path);
                // Same one-time migration as ModPrep.ReadStamp, including imported archives.
                if (!checkedDependencies && ("UIRethemedMainBar.dll".equalsIgnoreCase(f.getName()) ||
                        "UIRethemedSchedule.dll".equalsIgnoreCase(f.getName()))) return false;
                if (!f.isFile() || f.length()!=Long.parseLong(entry.substring(sep+1))
                        || (written>0 && f.lastModified()>written+2000L)) return false;
                File parent=f.getParentFile();
                for (File d=parent;d!=null && !d.equals(root);d=d.getParentFile())
                    if ("RimUnityRuntime".equalsIgnoreCase(d.getName()) && new File(d,"runtime.json").isFile())
                        return false;
                folders.put(parent,folders.getOrDefault(parent,0)+1);
            }
            if (inventory != null) {
                if (!listed.containsAll(inventory)) return false;
                if (listed.size() == inventory.size()) return true;
            }
            for (Map.Entry<File,Integer> e:folders.entrySet()) {
                String[] files=e.getKey().list();
                if (files==null) return false;
                int n=0;
                for (String name:files) if (assembly(name) && new File(e.getKey(),name).isFile()) n++;
                if (n!=e.getValue()) return false;
            }
            return true;
        } catch (RuntimeException e) {return false;}
    }
    static String owner(String name, Set<String> roots) {
        for (int pos=name.lastIndexOf('/');pos>=0;pos=name.lastIndexOf('/',pos-1)) {
            String candidate=name.substring(0,pos+1);
            if(roots.contains(candidate)) return candidate;
        }
        return roots.contains("")?"":null;
    }
    static boolean internalVersion(String prefix,Set<String> roots) {
        if(prefix.isEmpty()) return false;
        String parent=owner(prefix.substring(0,prefix.length()-1),roots);
        return parent!=null && prefix.substring(parent.length()).matches("(?i)v?1\\.[0-9]+/.*");
    }
}
