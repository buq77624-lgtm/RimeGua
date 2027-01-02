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
        String page = LauncherRelease.PAGE;
        String url = page + "/download/v1.3.4/RimeGua-1.3.4.apk";
        String data = json.replace("v1.2.4", "v1.3.4").replace("}",
            ",'assets':[{'state':'uploaded','name':'RimeGua-1.3.4.apk','size':123,'browser_download_url':'"
            + url + "'}]}").replace((char)39, (char)34);
        LauncherRelease result = new LauncherRelease(data, "1.3.3");
        if (!result.newer || !url.equals(result.apkUrl) || result.apkBytes != 123) throw new AssertionError();
        for (String bad : new String[]{data.replace(page,"https://example.com"), data.replace("uploaded","new"),
                data.replace("1.3.4.apk","1.3.4-test.apk"), data.replace("123","0")}) {
            if (new LauncherRelease(bad, "1.3.3").apkUrl != null) throw new AssertionError(bad);
        }
        LauncherRelease fallback = LauncherRelease.fromRedirect(page + "/tag/v1.3.4", "1.3.3");
        if (!fallback.newer || fallback.apkUrl != null) throw new AssertionError();
        for (String bad : new String[]{null, "https://example.com/tag/v1.3.4", page + "/tag/v1.3.4?url=x",
                page + "/tag/v1.3.4-beta", page + "/tag/../../bad"}) {
            try { LauncherRelease.fromRedirect(bad, "1.3.3"); throw new AssertionError(bad); }
            catch (java.io.IOException expected) {}
        }
        System.out.println("PASS version order, invalid release, older public version");
    }
}
