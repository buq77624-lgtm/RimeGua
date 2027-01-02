package com.local.waylith.port;

import android.content.Context;
import android.net.Credentials;
import android.net.LocalServerSocket;
import android.net.LocalSocket;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import java.io.*;
import java.nio.file.*;
import java.security.KeyStore;
import java.util.Arrays;
import java.util.UUID;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Private to the workshop process. Never pass authentication data through the external command directory. */
final class SteamVault implements AutoCloseable {
    private static final String ALIAS = "rimegua.steam.v1";
    private final File dir, encrypted, legacy, endpoint;
    private LocalServerSocket server;

    SteamVault(Context context) {
        dir = new File(context.getFilesDir(), "steam");
        encrypted = new File(dir, "account.gcm");
        legacy = new File(dir, "login");
        endpoint = new File(dir, "vault.endpoint");
        try {
            dir.mkdirs();
            String name = UUID.randomUUID().toString().replace("-", "");
            server = new LocalServerSocket("rg." + name);
            Files.write(endpoint.toPath(), name.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            Thread worker = new Thread(this::serve, "steam-private-vault");
            worker.setDaemon(true);
            worker.start();
        } catch (Exception unavailable) { close(); }
    }

    private SecretKey key() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(ALIAS)) return (SecretKey)store.getKey(ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance("AES", "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return generator.generateKey();
    }

    static byte[] seal(SecretKey key, byte[] data) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        byte[] iv = cipher.getIV(), body = cipher.doFinal(data);
        if (iv.length != 12) throw new IOException();
        byte[] file = Arrays.copyOf(iv, 12 + body.length);
        System.arraycopy(body, 0, file, 12, body.length);
        return file;
    }

    static byte[] open(SecretKey key, byte[] file) throws Exception {
        if (file.length < 28) throw new IOException();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, file, 0, 12));
        return cipher.doFinal(file, 12, file.length - 12);
    }

    private static void verify(Path file, SecretKey key, byte[] expected) throws Exception {
        byte[] verified = open(key, Files.readAllBytes(file));
        try {
            if (!Arrays.equals(expected, verified)) throw new IOException("Vault verification failed");
        } finally {
            Arrays.fill(verified, (byte)0);
        }
    }

    private void save(byte[] data) throws Exception {
        if (data.length == 0 || data.length > 16384) throw new IOException();
        SecretKey secret = key();
        Path pending = Files.createTempFile(dir.toPath(), "vault-", ".part");
        try {
            Files.write(pending, seal(secret, data));
            verify(pending, secret, data);
            Files.move(pending, encrypted.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            verify(encrypted.toPath(), secret, data);
            Files.deleteIfExists(legacy.toPath());
        } finally { Files.deleteIfExists(pending); }
    }

    private void serve() {
        // Never remove the legacy file unless its replacement was verified.
        try {
            if (legacy.isFile() && !encrypted.exists() && legacy.length() <= 16384)
                save(Files.readAllBytes(legacy.toPath()));
        } catch (Exception unavailable) { /* no plaintext fallback */ }
        while (true) {
            LocalSocket socket;
            try { socket = server.accept(); } catch (IOException stopped) { return; }
            try (LocalSocket client = socket) {
                Credentials peer = client.getPeerCredentials();
                if (peer.getUid() != android.os.Process.myUid() || peer.getPid() != android.os.Process.myPid()) continue;
                client.setSoTimeout(3000);
                DataOutputStream out = new DataOutputStream(client.getOutputStream());
                out.writeByte(1);
                DataInputStream in = new DataInputStream(client.getInputStream());
                int op = in.readUnsignedByte(), n = in.readUnsignedShort();
                if (n > 16384) continue;
                byte[] data = new byte[n];
                in.readFully(data);
                byte[] reply = {1};
                if (op == 1) {
                    if (!encrypted.isFile() || encrypted.length() > 16412) continue;
                    reply = open(key(), Files.readAllBytes(encrypted.toPath()));
                } else if (op == 2) save(data);
                else if (op == 3) {
                    Files.deleteIfExists(legacy.toPath());
                    Files.deleteIfExists(encrypted.toPath());
                } else if (op == 4 && n == 32) {
                    reply = SteamGuardBridge.consume(new String(data, java.nio.charset.StandardCharsets.US_ASCII));
                    if (reply == null) continue;
                } else continue;
                try {
                    out.writeShort(reply.length);
                    out.write(reply);
                } finally {
                    Arrays.fill(reply, (byte)0);
                    Arrays.fill(data, (byte)0);
                }
            } catch (Exception unavailable) { /* fail closed */ }
        }
    }

    @Override public void close() {
        if (server != null) try { server.close(); } catch (IOException ignored) {}
        endpoint.delete();
    }
}
