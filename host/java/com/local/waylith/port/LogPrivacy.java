package com.local.waylith.port;

import java.util.regex.Pattern;

/** Best-effort text filtering. Binary crash traces still require user review. */
final class LogPrivacy {
    private LogPrivacy() {}
    private static final Pattern SECRET = Pattern.compile(
        "(?i)(sk-|bearer[ \\t]+|(?:api[_-]?key|key|(?:access|refresh|id)[_-]?token|token|password|passwd|"
        + "steamLoginSecure|guard[_-]?code|qr[_-]?url|qrBits|x-amz-signature|signature|account)"
        + "[\"']?[ \\t]*[:=][ \\t]*[\"']?)(?:[^\\s\"'&,;<>}]+)");
    private static final Pattern QR = Pattern.compile("(?i)https?://s\\.team/q/[^\\s\"'<>]+");
    private static final Pattern QUOTED = Pattern.compile(
        "(?i)(\"(?:password|passwd|account|guard[_-]?code|qr[_-]?url)\"\\s*:\\s*\")"
        + "(?:[^\"\\\\]++|\\\\.)*+\"");
    static String mask(String text) {
        String clean = QUOTED.matcher(text).replaceAll("$1***\"");
        return SECRET.matcher(QR.matcher(clean).replaceAll("[Steam QR]")).replaceAll("$1***");
    }
}
