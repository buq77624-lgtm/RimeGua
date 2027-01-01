package com.local.waylith.port;

public class LogPrivacyTest {
    public static void main(String[] args) {
        for (String text : new String[] {
            "Bearer private.abc", "refresh_token=private", "X-Amz-Signature=private&ok=1",
            "{\"account\":\"user private\",\"password\":\"a \\\"private\"}",
            "https://s.team/q/private", "sk-private", "SteamLoginSecure=private",
            "{\"accessToken\":\"private\",\"qrBits\":\"private\"}", "guardCode: private"
        }) if (LogPrivacy.mask(text).contains("private")) throw new AssertionError("sensitive field");
        String safe = "ModPrep: SteamID 123, tick 447, 60 FPS";
        if (!safe.equals(LogPrivacy.mask(safe))) throw new AssertionError("diagnostics");
        System.out.println("PASS Steam, QR, authorization, signed URL and JSON log masking");
    }
}
