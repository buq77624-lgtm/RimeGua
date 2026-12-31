package com.local.waylith.port;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.util.Arrays;

public final class SteamVaultTest {
    public static void main(String[] args) throws Exception {
        KeyGenerator generator = KeyGenerator.getInstance("AES");
        SecretKey key = generator.generateKey();
        byte[] fake = "test-account\\nexample-token".getBytes("UTF-8");
        byte[] blob = SteamVault.seal(key, fake);
        if (Arrays.equals(blob, SteamVault.seal(key, fake)) || !Arrays.equals(fake, SteamVault.open(key,blob)))
            throw new AssertionError("vault round trip");
        blob[blob.length-1] ^= 1;
        try { SteamVault.open(key,blob); throw new AssertionError("accepted corrupt file"); }
        catch (javax.crypto.AEADBadTagException ok) {}
        System.out.println("PASS synthetic vault round trip, unique IV and corrupt data rejection");
    }
}
