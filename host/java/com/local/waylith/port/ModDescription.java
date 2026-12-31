package com.local.waylith.port;

import java.util.regex.Pattern;

/** Bound the UI work for unusually large mod metadata. Excerpts are a view concern. */
final class ModDescription {
    static final int LIMIT = 64 * 1024;
    private static final Pattern TAG = Pattern.compile("<[^<>]*>");
    private static final Pattern BLANK = Pattern.compile("\\n(?:[ \\t]*\\n){2,}");

    private ModDescription() {}

    static void set(LauncherBackend.ModDetailInfo info, String raw) {
        String text = raw == null ? "" : TAG.matcher(raw).replaceAll("");
        text = BLANK.matcher(text.replace("\r\n", "\n").replace('\r', '\n').trim()).replaceAll("\n\n");
        info.descriptionTruncated = text.length() > LIMIT;
        if (info.descriptionTruncated) {
            int end = Character.isHighSurrogate(text.charAt(LIMIT - 1)) ? LIMIT - 1 : LIMIT;
            text = text.substring(0, end) + "…";
        }
        info.description = text;
    }
}
