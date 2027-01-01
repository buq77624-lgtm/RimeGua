package com.local.waylith.port;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/** Read-only public releases. Never follow URLs from release text or install an APK. */
final class LauncherRelease {
    private static final String REPO = "buq77624-lgtm/RimeGua";
    static final String PAGE = "https://github.com/" + REPO + "/releases";
    final String tag;
    final String notes;
    final boolean newer;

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
    }

    static LauncherRelease latest(String local) throws Exception {
        URL url = new URL("https://api.github.com/repos/" + REPO + "/releases/latest");
        HttpURLConnection c = (HttpURLConnection) url.openConnection();
        try {
            c.setConnectTimeout(6000);
            c.setReadTimeout(8000);
            c.setInstanceFollowRedirects(false);
            c.setUseCaches(false);
            c.setRequestProperty("User-Agent", "RimeGua-Update");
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
