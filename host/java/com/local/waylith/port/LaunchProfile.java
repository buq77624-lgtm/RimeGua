package com.local.waylith.port;

import android.content.Context;
import java.io.*;
import java.util.*;

final class LaunchProfile {
    static String build(Context c) {
        return LauncherBackend.readShortGameVersion(new File(LauncherBackend.gameDir(c),"Version.txt"));
    }
    static File checkpoint(Context c) {
        String v=build(c);
        if(!v.matches("1\\.7\\.\\d+")) v="unknown";
        return new File(LauncherBackend.extDir(c),"launcher/environments/last-"+v+".env");
    }
    static File previous(Context c) {
        return new File(LauncherBackend.extDir(c),"launcher/workshop-previous");
    }
    static final class Entry {
        String id,folder;
        File current,backup;
        final List<String[]> files=new ArrayList<>();
        boolean matches(File dir) throws IOException {
            if (!dir.isDirectory() || files.isEmpty()) return false;
            for (String[] fields:files) {
                File f=new File(dir,fields[1]);
                if(!f.getCanonicalPath().startsWith(dir.getCanonicalPath()+File.separator)
                        || !f.isFile() || f.length()!=Long.parseLong(fields[2])
                        || f.lastModified()!=Long.parseLong(fields[3])) return false;
            }
            return true;
        }
    }
    static final class Plan {
        File save;
        String version,slot="",report="",ticket,saveStamp;
        List<String> priorIds;
        String activeSlot;
        LauncherBackend.GameVersionInfo switchTo;
        final List<String> ids=new ArrayList<>();
        final List<Entry> replacements=new ArrayList<>();
        boolean canRestore,recorded;
        String action() {
            if(switchTo!=null) return "切换至 "+switchTo.name;
            if(canRestore) return "恢复环境";
            return ticket!=null?"启动并读档":null;
        }
    }

    // Match the save itself before using its sidecar. Older saves provide only version and package IDs.
    static Plan inspect(Context c,File save,boolean forRestore) throws Exception {
        Plan plan=new Plan();
        plan.save=save;
        plan.saveStamp=save==null?"":SaveOrder.stamp(save);
        String live=build(c);
        File env=save==null?checkpoint(c):new File(LauncherBackend.extDir(c),"launcher/environments/"+save.getName()+".env");
        String[] lines=LauncherBackend.readUtf8(env).split("\\r?\\n");
        SaveOrder header=save==null?null:SaveOrder.read(save);
        boolean recorded=lines.length>=3 && (save==null || lines[0].equals(save.length()+"\t"+save.lastModified()));
        if(!recorded && header==null) throw new IOException("没有可用的环境记录");
        List<Entry> entries=new ArrayList<>();
        if(recorded) {
            String[] top=lines[1].split("\t",-1);
            plan.version=top[0];
            plan.slot=top.length>1?top[1]:"";
            Entry entry=null;
            for(int i=2;i<lines.length;i++) {
                String[] f=lines[i].split("\t",-1);
                if(f.length==4 && f[0].isEmpty() && entry!=null) {entry.files.add(f);continue;}
                if(f.length!=3 || (!f[1].equals("Data") && !f[1].equals("Mods")) || f[2].startsWith(".")
                    || f[2].isEmpty() || !new File(f[2]).getName().equals(f[2])) throw new IOException("环境记录不完整");
                entry=new Entry();
                entry.folder=f[2];
                entry.current=new File(new File(LauncherBackend.gameDir(c),f[1]),f[2]);
                entry.id=f[0];
                entries.add(entry);
                plan.ids.add(entry.id);
            }
            if(header!=null && !header.matches(plan.ids,plan.version)) {
                // A different build or altered mod list must not inherit another session's backups.
                entries.clear(); plan.ids.clear(); plan.slot=""; recorded=false;
            }
        }
        if(!recorded) {plan.ids.addAll(header.ids()); plan.version=header.gameBuild();}
        plan.recorded=recorded;
        if(save!=null && !plan.saveStamp.equals(SaveOrder.stamp(save))) throw new IOException("存档已更改，请重新核对");
        List<String> active=LauncherBackend.readActiveModIds(LauncherBackend.modsConfigFile(c));
        List<LauncherBackend.GameVersionInfo> versions=LauncherBackend.listGameVersions(c);
        String activeSlot="";
        for(LauncherBackend.GameVersionInfo v:versions) if(v.active) activeSlot=v.id;
        plan.priorIds=new ArrayList<>(active);
        plan.activeSlot=activeSlot;
        if(!live.equals(plan.version) || (!plan.slot.isEmpty() && !plan.slot.equals(activeSlot))) {
            int matches=0;
            for(LauncherBackend.GameVersionInfo v:versions) {
                String build=v.versionText==null?"":v.versionText.trim().split(" ",2)[0];
                if(!v.active && build.equals(plan.version) && (plan.slot.isEmpty() || v.id.equals(plan.slot))) {
                    matches++; plan.switchTo=v;
                }
            }
            if(matches!=1) plan.switchTo=null;
            plan.report="存档需要 "+plan.version+"，当前为 "+live+"。"+(matches==1?"切换后再核对存档环境。":"请先在版本管理选择匹配的本体。");
            return plan;
        }
        Set<String> unique=new HashSet<>();
        for(String id:plan.ids) {
            String key=LauncherBackend.normalizePkgId(id);
            if(key.isEmpty() || !unique.add(key)) throw new IOException("重复或空的模组标识");
        }
        if(!unique.contains("ludeon.rimworld")) throw new IOException("缺少游戏核心记录");
        boolean different=active.size()!=plan.ids.size();
        if(!different) for(int i=0;i<active.size();i++)
            if(!LauncherBackend.normalizePkgId(active.get(i)).equals(LauncherBackend.normalizePkgId(plan.ids.get(i)))) {different=true;break;}
        StringBuilder info=new StringBuilder("游戏 "+live+" · "+plan.ids.size()+" 项\n");
        info.append(recorded?"已记录进图环境，按目录、文件大小与修改时间核对。":"旧存档，仅核对版本和模组 ID，无法确认历史文件版本。");
        boolean missing=false;
        File prior=previous(c);
        Map<String,List<File>> backups=null;
        for(Entry e:entries) {
            if(e.matches(e.current)) continue;
            if(backups==null) {
                backups=new HashMap<>();
                File[] all=prior.listFiles((dir,n)->n.matches("[a-f0-9]{32}\\.info"));
                if(all!=null) for(File f:all) {
                    String[] parts=LauncherBackend.readUtf8(f).split("\\r?\\n");
                    if(parts.length>=2 && f.getName().equals(parts[0]+".info"))
                        backups.computeIfAbsent(parts[1],k->new ArrayList<>()).add(new File(prior,parts[0]+".old"));
                }
            }
            if(e.current.getParentFile().equals(LauncherBackend.modsDir(c))) {
                for(File old:backups.getOrDefault(e.folder,Collections.emptyList())) if(e.matches(old) && ModIdentity.matches(old,e.id)) {
                    e.backup=old; plan.replacements.add(e); break;
                }
            }
            if(e.backup==null) missing=true;
            info.append(e.backup==null?"\n缺失或已变动 · ":"\n可恢复旧文件 · ").append(e.id);
        }
        if(different || !recorded) {
            Set<String> available=new HashSet<>();
            for(String id:LauncherBackend.scanInstalledMods(c).keySet()) available.add(LauncherBackend.normalizePkgId(id));
            for(Entry e:plan.replacements) available.add(LauncherBackend.normalizePkgId(e.id));
            for(String id:unique) if(!available.contains(id)) { missing=true; info.append("\n缺少 · ").append(id); }
        }
        if(different) info.append("\n启用列表与当前环境不同。");
        if(!missing && (different || !plan.replacements.isEmpty())) {
            plan.canRestore=true;
            info.append("\n恢复前会备份当前配置与被替换的模组。存档内容不变。");
        } else if(!missing) {
            info.append("\n当前环境匹配。");
            if(!forRestore && save!=null && !LauncherBackend.isGameProcessRunning(c))
                plan.ticket=ticket(c,save,active,plan.saveStamp,activeSlot);
        } else info.append("\n未自动改动文件，补齐后可重新核对。");
        if(different && header!=null) info.append("\n\n").append(header.describe(active));
        plan.report=info.toString();
        return plan;
    }
    // Keep names out of exported activity extras. Consume a private, one-shot ticket on cold start.
    static String ticket(Context c,File save,List<String> ids,String stamp,String slot) throws IOException {
        String id=UUID.randomUUID().toString();
        String name=save.getName();
        if(!name.toLowerCase(Locale.ROOT).endsWith(".rws") || name.contains("\n") || name.contains("\r")
           || !save.getCanonicalFile().getParentFile().equals(LauncherBackend.savesDir(c).getCanonicalFile()))
            throw new IOException("存档路径无效");
        if(!stamp.equals(SaveOrder.stamp(save))) throw new IOException("存档已更改，请重新核对");
        String data=name+"\n"+build(c)+"\n"+stamp+"\n"+slot+"\n"+String.join("\n",ids);
        if(!LauncherBackend.writeUtf8Atomic(new File(c.getFilesDir(),"read-save"),id+"\n"+data))
            throw new IOException("无法创建读档请求");
        return id;
    }
    static void consume(Context c,String id) {
        File pending=new File(c.getFilesDir(),"read-save");
        File out=new File(LauncherBackend.extDir(c),"launcher/resume-"+android.os.Process.myPid()+".txt");
        out.delete();
        if(id==null || !id.matches("[0-9a-f-]{36}")) return;
        String request=LauncherBackend.readUtf8(pending);
        if(!request.startsWith(id+"\n") || !pending.delete()) return;
        LauncherBackend.writeUtf8Atomic(out,request.substring(id.length()+1));
    }
    static void restore(Context c,Plan approved) throws Exception {
        try (GameFiles guard=new GameFiles(c)) {
            Plan p=inspect(c,approved.save,true);
            if(!p.canRestore || !p.report.equals(approved.report) || !p.ids.equals(approved.ids)
                || !p.priorIds.equals(approved.priorIds) || !p.saveStamp.equals(approved.saveStamp)
                || !p.activeSlot.equals(approved.activeSlot) || p.replacements.size()!=approved.replacements.size())
                throw new IOException("环境已变化，请重新核对");
            for(int i=0;i<p.replacements.size();i++) {
                Entry entry=p.replacements.get(i);
                if(!entry.backup.equals(approved.replacements.get(i).backup) ||
                   (entry.current.exists() && !ModIdentity.matches(entry.current,entry.id)))
                    throw new IOException("备份或模组目录已变化，请重新核对");
            }
            File config=LauncherBackend.modsConfigFile(c);
            if(config.isFile() && !LauncherBackend.saveCurrentAsModpack(c,"恢复前-"+System.currentTimeMillis()))
                throw new IOException("未能备份当前配置");
            VersionMoves tx=new VersionMoves(LauncherBackend.extDir(c),LauncherBackend.versionsDir(c));
            tx.begin();
            try {
                tx.snapshot(config);
                for (Entry e:p.replacements) {
                    if(e.current.exists()) archive(tx,c,e.current);
                    ModHistory.promote(tx,e.backup,e.current);
                }
                if (!LauncherBackend.writeModsConfigXml(c,config,p.version,p.ids,LauncherBackend.readKnownExpansions(config)))
                    throw new IOException("保存配置失败");
                tx.finish();
            } catch(Exception e) { tx.recover(); throw e; }
            LauncherBackend.invalidateModIndexCache(c);
        }
    }
    static String historyContext(Context c) throws IOException {
        File versions=LauncherBackend.versionsDir(c);
        if(new File(versions,".switch-pending").exists()) throw new IOException("请先完成版本切换");
        File registry=new File(versions,"registry.json");
        String slot="";
        if(registry.exists()) {
            try {slot=new org.json.JSONObject(LauncherBackend.readUtf8(registry)).optString("activeId","");}
            catch(Exception e) {throw new IOException("无法核对当前游戏版本",e);}
        }
        return build(c)+"\n"+slot;
    }
    static void rollback(Context c,File current,ModHistory.Item item,String context) throws IOException {
        try(GameFiles guard=new GameFiles(c)) {
            if(!historyContext(c).equals(context)) throw new IOException("游戏版本已变化，请重新选择备份");
            ModHistory.verify(previous(c),LauncherBackend.modsDir(c),current,item);
            VersionMoves tx=new VersionMoves(LauncherBackend.extDir(c),LauncherBackend.versionsDir(c));
            tx.begin();
            try {
                archive(tx,c,current);
                ModHistory.promote(tx,item.backup,current);
                tx.finish();
            } catch(Exception ex) {tx.recover();throw ex;}
            LauncherBackend.invalidateModIndexCache(c);
        }
    }
    static void archive(VersionMoves tx,Context c,File dir) throws IOException {
        if(dir.getName().contains("\n") || dir.getName().contains("\r")) throw new IOException("模组目录名称无效");
        String token=UUID.randomUUID().toString().replace("-","");
        File info=new File(previous(c),token+".info");
        tx.snapshot(info);
        if (!LauncherBackend.writeUtf8Atomic(info,token+"\n"+dir.getName()+"\n")) throw new IOException("无法写入备份记录");
        tx.move(dir,new File(previous(c),token+".old"));
    }
}
