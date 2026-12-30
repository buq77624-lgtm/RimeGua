package com.local.waylith.port;

import java.io.*;
import java.nio.file.*;

/** Host-only tests with temporary files. No Android runtime or game files required. */
public final class RG1011Checks {
    private static File put(File root, String path, String content) throws Exception {
        return RG106Checks.put(root, path, content);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void expect(File file, String value) throws IOException {
        check(Files.readAllLines(file.toPath()).get(0).equals(value), file.toString());
    }

    private static void exercise(boolean archive, boolean commit) throws Exception {
        File root = Files.createTempDirectory(Paths.get("."), "import-").toFile();
        File versions = new File(root, "versions");
        File source = new File(root, "import");
        put(source, "Assembly-CSharp.dll", "new");
        put(source, "NewOnly.dll", "new");
        put(source, "PortHooks.dll", "skip");
        File old = put(root, "game/Assembly-CSharp.dll", "old");
        File data = put(root, "game/Data/Core/about", "old");
        File original = put(root, "setup/original/Assembly-CSharp.dll", "old");
        File host = put(root, "game/PortHooks.dll", "host");
        File mod = put(root, "game/Mods/Test/About/About.xml", "mod");
        File save = put(root, "home/Saves/test.rws", "save");
        File registry = put(versions, "registry.json", "before");
        File config = put(root, "home/Config/ModsConfig.xml", "sort");
        VersionMoves journal = new VersionMoves(root, versions);
        journal.begin();
        File slot = archive ? new File(versions, "v_old") : journal.temporarySlot();
        journal.snapshot(registry);
        journal.snapshot(config);
        journal.move(old, new File(slot, "core/Assembly-CSharp.dll"));
        journal.move(new File(root, "game/Data"), new File(slot, "core/Data"));
        journal.move(new File(root, "setup/original"), new File(slot, "original"));
        if (archive) journal.move(new File(root, "game/Mods"), new File(slot, "Mods"));
        journal.prepareImport(source);
        put(root, "game/Assembly-CSharp.dll", "new");
        put(root, "game/Data/Core/about", "new");
        put(root, "setup/original/Assembly-CSharp.dll", "new");
        File extra = put(root, "game/NewOnly.dll", "new");
        File marker = put(root, "game/port-setup.txt", "new");
        File rendering = put(root, "game/Rendering/extra", "new");
        put(versions, "registry.json", "after");
        put(root, "home/Config/ModsConfig.xml", "changed");
        if (commit) journal.finish();
        else new VersionMoves(root, versions).recover();
        new VersionMoves(root, versions).recover();
        expect(host, "host");
        expect(save, "save");
        expect(archive && commit ? new File(slot,"Mods/Test/About/About.xml") : mod, "mod");
        for (File live : new File[]{old, data, original}) expect(live, commit ? "new" : "old");
        expect(registry, commit ? "after" : "before");
        expect(config, commit ? "changed" : "sort");
        for (File created : new File[]{extra, marker, rendering}) check(created.exists() == commit, created.getName());
        if (commit && archive) expect(new File(slot, "core/Assembly-CSharp.dll"), "old");
        check(versions.list((d,n) -> n.startsWith(".switch-")).length == 0, "orphan journal");
    }

    public static void main(String[] args) throws Exception {
        for (boolean archive : new boolean[]{false, true})
            for (boolean commit : new boolean[]{false, true}) exercise(archive, commit);

        File root = Files.createTempDirectory(Paths.get("."), "journal-").toFile();
        File versions = new File(root, "versions");
        File archived = put(versions, "v_target/core/old.dll", "old");
        File registry = put(versions, "registry.json", "before");
        VersionMoves tx = new VersionMoves(root, versions);
        tx.begin();
        tx.snapshot(registry);
        tx.move(new File(versions, "v_target"), tx.temporarySlot());
        put(versions, "registry.json", "changed");
        new VersionMoves(root,versions).recover();
        expect(archived,"old");
        expect(registry,"before");

        tx = new VersionMoves(root, versions);
        tx.begin();
        tx.snapshot(registry);
        File order = new File(root, "home/ModsConfig.xml");
        tx.snapshot(order);
        put(root, "home/ModsConfig.xml", "new");
        put(versions,"registry.json","changed");
        new VersionMoves(root,versions).recover();
        check(!order.exists(), "order was originally absent");
        expect(registry,"before");
        System.out.println("RG1011 OK: overwrite/archive x commit/recover, delete rollback, first binding rollback");
    }
}
