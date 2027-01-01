package com.local.waylith.port;

public class LauncherReleaseTest {
    public static void main(String[] args) throws Exception {
        if (!LauncherRelease.isNewer("v1.3", "1.2.4") || LauncherRelease.isNewer("v1.3.0", "1.3")
                || !LauncherRelease.isNewer("v1.3.1", "1.3")) throw new AssertionError();
        if (!LauncherRelease.isNewer("v1.10.0", "1.9.9") || LauncherRelease.isNewer("v1.2.0", "1.2.3")
                || LauncherRelease.isNewer("v1.2.0", "1.2") || !LauncherRelease.isNewer("1.2.0.1", "1.2.0"))
            throw new AssertionError();
        String json = "{'tag_name':'v1.2.4','draft':false,'prerelease':false,'body':'hello'}".replace((char)39, (char)34);
        if (!new LauncherRelease(json, "1.2.3").newer) throw new AssertionError();
        for (String bad : new String[]{"{}",json.replace("false","true"),json.replace("v1.2.4","v1.2.4-beta"),json.replace("v1.2.4","../bad")}) {
            try { new LauncherRelease(bad, "1.2.3"); throw new AssertionError(bad); }
            catch (java.io.IOException expected) {}
        }
        System.out.println("PASS version order, invalid release, older public version");
    }
}
