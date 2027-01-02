package com.local.waylith.port;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONArray;
import org.json.JSONObject;

/** Read-only public releases. Never follow URLs from release text or install an APK. */
final class LauncherRelease {
    private static final String REPO = "buq77624-lgtm/RimeGua";
    static final String PAGE = "https://github.com/" + REPO + "/releases";
    final String tag;
    final String notes;
    final boolean newer;
    final String apkUrl;
    final long apkBytes;

    private static String[] parts(String version) throws IOException {
        if (version == null || !version.matches("v?[0-9]{1,9}([.][0-9]{1,9}){1,3}"))
            throw new IOException("未知版本格式");
        return version.replaceFirst("^v", "").split("[.]");
    }

    static boolean isNewer(String remote, String local) throws IOException {
        String[] a = parts(remote), b = parts(local);
        for (int i = 0; i < Math.max(a.length, b.length); i++) {
            int x = i < a.length ? Integer.parseInt(a[i]) : 0;
            int y = i < b.length ? Integer.parseInt(b[i]) : 0;
            if (x != y) return x > y;
        }
        return false;
    }

    LauncherRelease(String json, String local) throws Exception {
        JSONObject obj = new JSONObject(json);
        if (obj.optBoolean("draft", true) || obj.optBoolean("prerelease", true))
            throw new IOException("非正式版");
        tag = obj.getString("tag_name");
        newer = isNewer(tag, local);
        String body = obj.optString("body", "").trim();
        notes = body.length() > 500 ? body.substring(0, 500) + "…" : body;
        String name = "RimeGua-" + tag.replaceFirst("^v", "") + ".apk";
        String expected = PAGE + "/download/" + tag + "/" + name;
        JSONArray assets = obj.optJSONArray("assets");
        long size = 0;
        for (int i = 0; assets != null && i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset != null && name.equals(asset.optString("name"))
                    && "uploaded".equals(asset.optString("state"))
                    && expected.equals(asset.optString("browser_download_url"))
                    && asset.optLong("size") > 0) {
                size = asset.optLong("size");
                break;
            }
        }
        apkBytes = size;
        apkUrl = size > 0 ? expected : null;
    }

    // GitHub's latest stable release redirects to its tag. Never follow an arbitrary Location.
    static LauncherRelease fromRedirect(String location, String local) throws Exception {
        String prefix = PAGE + "/tag/";
        if (location == null || !location.startsWith(prefix)) throw new IOException("发布页地址异常");
        String tag = location.substring(prefix.length());
        parts(tag);
        JSONObject info = new JSONObject().put("tag_name", tag)
                .put("draft", false).put("prerelease", false);
        return new LauncherRelease(info.toString(), local);
    }

    static LauncherRelease latest(String local) throws Exception {
        parts(local);
        try {
            return queryApi(local);
        } catch (IOException unavailable) {
            HttpURLConnection page = open(PAGE + "/latest");
            try {
                int code = page.getResponseCode();
                if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308)
                    return fromRedirect(page.getHeaderField("Location"), local);
                throw unavailable;
            } finally { page.disconnect(); }
        }
    }

    private static HttpURLConnection open(String address) throws IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        c.setConnectTimeout(4500);
        c.setReadTimeout(5000);
        c.setInstanceFollowRedirects(false);
        c.setUseCaches(false);
        c.setRequestProperty("User-Agent", "RimeGua-Update");
        return c;
    }

    private static LauncherRelease queryApi(String local) throws Exception {
        HttpURLConnection c = open("https://api.github.com/repos/" + REPO + "/releases/latest");
        try {
            c.setRequestProperty("Accept", "application/vnd.github+json");
            if (c.getResponseCode() != 200) throw new IOException("GitHub 请求失败");
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                for (int n; (n = in.read(chunk)) != -1;) {
                    if (out.size() + n > 524288) throw new IOException("响应过大");
                    out.write(chunk, 0, n);
                }
                return new LauncherRelease(out.toString("UTF-8"), local);
            }
        } finally { c.disconnect(); }
    }
}
