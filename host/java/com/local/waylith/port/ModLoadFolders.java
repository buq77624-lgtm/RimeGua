package com.local.waylith.port;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.w3c.dom.*;
import javax.xml.parsers.DocumentBuilderFactory;

/** Read-only dashboard projection of the game's load folders. Preparation is owned by PortHooks. */
final class ModLoadFolders {
    private ModLoadFolders() {}
    static int version(String name) {
        if (name.startsWith("v") || name.startsWith("V")) name=name.substring(1);
        int dot=name.indexOf('.');
        if (name.length()>5 || dot<=0 || dot==name.length()-1) return -1;
        try {
            int major=Integer.parseInt(name.substring(0,dot)),minor=Integer.parseInt(name.substring(dot+1));
            return major<0 || minor<0 ? -1 : major*10000+minor;
        } catch (NumberFormatException e) { return -1; }
    }
    static File child(File dir,String name) {
        if (dir==null || name.isEmpty() || name.equals(".") || name.equals("..") || name.contains(":")
                || name.contains("/") || name.contains("\\")) return null;
        File f=new File(dir,name);
        if (!f.exists()) {
            String[] names=dir.list();
            if (names==null) return null;
            for (String s:names) if (s.equalsIgnoreCase(name)) { f=new File(dir,s); break; }
        }
        return f.exists() && !Files.isSymbolicLink(f.toPath()) ? f : null;
    }
    private static File game(File root) {
        for(File d=root;d!=null;d=d.getParentFile())
            if ("game".equalsIgnoreCase(d.getName()) && new File(d,"Mods").isDirectory()) return d;
        return null;
    }
    static int target(File root) {
        File g=game(root);
        if(g!=null) try(BufferedReader r=new BufferedReader(new FileReader(new File(g,"Version.txt")))) {
            String[] parts=r.readLine().trim().split("[. ]");
            if (parts.length>=2) {
                int v=version(parts[0]+"."+parts[1]);
                if (v>=0) return v;
            }
        } catch(Exception ignored) {}
        return 10007;
    }
    private static Element xml(File f) {
        if (f==null || !f.isFile() || f.length()>2097152) return null;
        try {
            String text=new String(Files.readAllBytes(f.toPath()),"UTF-8");
            if (text.contains("<!DOCTYPE") || text.indexOf('\0')>=0) return null;
            DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();
            factory.setExpandEntityReferences(false);
            return factory.newDocumentBuilder().parse(new org.xml.sax.InputSource(
                new StringReader(text.replace("\ufeff","")))).getDocumentElement();
        } catch(Exception bad) { return null; }
    }
    private static String pkg(String s) {
        String id=s.trim().toLowerCase(Locale.ROOT);
        return id.endsWith("_steam") ? id.substring(0,id.length()-6) : id;
    }
    private static Set<String> active(File root) {
        Set<String> ids=new HashSet<>();
        File g=game(root);
        if (g==null) return ids;
        Element doc=xml(new File(g.getParentFile(),"home/unity3d/Ludeon Studios/RimWorld by Ludeon Studios/Config/ModsConfig.xml"));
        if (doc==null) return ids;
        Element list=(Element)doc.getElementsByTagName("activeMods").item(0);
        if (list!=null) {
            NodeList items=list.getElementsByTagName("li");
            for(int i=0;i<items.getLength();i++) ids.add(pkg(items.item(i).getTextContent()));
        }
        return ids;
    }
    private static boolean allowed(Element li,Set<String> ids) {
        boolean any=false,required=false;
        for(String item:li.getAttribute("IfModActive").split(",")) if(!pkg(item).isEmpty()) {
            required=true;
            any|=ids.contains(pkg(item));
        }
        for(String item:li.getAttribute("IfModActiveAll").split(","))
            if(!pkg(item).isEmpty() && !ids.contains(pkg(item))) return false;
        for(String item:li.getAttribute("IfModNotActive").split(","))
            if(!pkg(item).isEmpty() && ids.contains(pkg(item))) return false;
        return !required || any;
    }
    static List<File> roots(File root) {
        List<File> roots=new ArrayList<>();
        int current=target(root),best=-1;
        Element doc=xml(child(root,"LoadFolders.xml")),selected=null;
        if(doc!=null) for(Node n=doc.getFirstChild();n!=null;n=n.getNextSibling()) {
            if (!(n instanceof Element) || ((Element)n).getElementsByTagName("li").getLength()==0) continue;
            int v=version(n.getNodeName());
            if(v>best && v<=current || selected==null && "default".equalsIgnoreCase(n.getNodeName())) {
                selected=(Element)n;
                best=v;
            }
        }
        if(selected!=null) {
            Set<String> active=null;
            for(Node n=selected.getLastChild();n!=null;n=n.getPreviousSibling()) {
                if(!(n instanceof Element)) continue;
                if(n.hasAttributes()) {
                    if(active==null) active=active(root);
                    if(!allowed((Element)n,active)) continue;
                }
                String name=n.getTextContent().trim().replace('\\','/');
                File f=root;
                if(!name.equals("/") && !name.equals(".")) {
                    if(name.isEmpty() || name.startsWith("/")) continue;
                    for(String part:name.split("/")) f=child(f,part);
                }
                if(f!=null && f.isDirectory()) roots.add(f);
            }
            return roots;
        }
        File chosen=null;
        File[] dirs=root.listFiles();
        if(dirs!=null) for(File d:dirs) {
            int v=version(d.getName());
            if(v>=0 && v<=current && (v>best || v==best && Character.isDigit(d.getName().charAt(0)))
                && d.isDirectory() && !Files.isSymbolicLink(d.toPath())) { best=v; chosen=d; }
        }
        if(chosen!=null) roots.add(chosen);
        File common=child(root,"Common");
        if(common!=null && common.isDirectory()) roots.add(common);
        roots.add(root);
        return roots;
    }
}
