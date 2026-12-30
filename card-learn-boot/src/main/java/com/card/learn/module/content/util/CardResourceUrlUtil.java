package com.card.learn.module.content.util;

import com.card.learn.common.exception.BusinessException;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 卡片扩展资料 URL 规范化、平台识别、时间戳解析与 SSRF IP 校验工具（v6.7，纯 JDK 8）
 */
public final class CardResourceUrlUtil {

    public static final int MAX_URL_LENGTH = 1024;
    public static final String TYPE_ARTICLE = "ARTICLE";
    public static final String TYPE_VIDEO = "VIDEO";
    public static final String TYPE_DOC = "DOC";

    public static final String SCOPE_PUBLIC = "PUBLIC";
    public static final String SCOPE_PRIVATE = "PRIVATE";

    public static final String STATUS_OK = "OK";
    public static final String STATUS_BROKEN = "BROKEN";
    public static final String STATUS_UNKNOWN = "UNKNOWN";

    private static final Pattern BILIBILI_BV_PATTERN = Pattern.compile("(BV[0-9A-Za-z]{8,14})");
    private static final Pattern BILIBILI_PAGE_PATTERN = Pattern.compile("[?&](?:p|page)=(\\d+)", Pattern.CASE_INSENSITIVE);
    private static final Pattern YOUTUBE_V_PATTERN = Pattern.compile("[?&]v=([0-9A-Za-z_-]{11})");
    private static final Pattern YOUTUBE_SHORT_PATTERN = Pattern.compile("(?:youtu\\.be/|youtube\\.com/(?:shorts|embed)/)([0-9A-Za-z_-]{11})");
    private static final Pattern TIME_PARAM_PATTERN = Pattern.compile("[?&#](?:t|start)=([0-9hmsHMS]+)");
    private static final Pattern HMS_PATTERN = Pattern.compile("(?:(\\d+)h)?(?:(\\d+)m)?(?:(\\d+)s?)?", Pattern.CASE_INSENSITIVE);

    private CardResourceUrlUtil() {
    }

    /**
     * 校验并规范化 URL：仅允许 http / https，且必须包含合法 host
     */
    public static String validateAndNormalizeUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            throw new BusinessException("外链 URL 不能为空");
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > MAX_URL_LENGTH) {
            throw new BusinessException("外链 URL 长度不能超过 " + MAX_URL_LENGTH + " 字符");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (Character.isWhitespace(c) || c < 0x20 || c == 0x7F) {
                throw new BusinessException("外链 URL 不能包含空格或控制字符");
            }
        }
        URI uri;
        try {
            uri = URI.create(trimmed);
        } catch (IllegalArgumentException e) {
            throw new BusinessException("外链 URL 格式不合法");
        }
        String scheme = uri.getScheme();
        if (scheme == null || (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))) {
            throw new BusinessException("外链仅支持 http:// 或 https:// 协议");
        }
        String host = uri.getHost();
        if (host == null || host.trim().isEmpty()) {
            throw new BusinessException("外链 URL 缺少有效域名");
        }
        if (uri.getUserInfo() != null && !uri.getUserInfo().isEmpty()) {
            throw new BusinessException("外链 URL 不允许携带用户名密码");
        }
        return trimmed;
    }

    /**
     * 判断 IP 地址是否为内网/回环/链路本地/保留地址（防 SSRF）
     */
    public static boolean isPrivateOrReservedAddress(InetAddress addr) {
        if (addr == null) {
            return true;
        }
        if (addr.isAnyLocalAddress()
                || addr.isLoopbackAddress()
                || addr.isLinkLocalAddress()
                || addr.isSiteLocalAddress()
                || addr.isMulticastAddress()) {
            return true;
        }
        if (addr instanceof Inet4Address) {
            byte[] b = addr.getAddress();
            int b0 = b[0] & 0xFF;
            int b1 = b[1] & 0xFF;
            // 0.0.0.0/8
            if (b0 == 0) {
                return true;
            }
            // 100.64.0.0/10 (Carrier-grade NAT)
            if (b0 == 100 && b1 >= 64 && b1 <= 127) {
                return true;
            }
            // 169.254.0.0/16 (Link-local / Cloud metadata)
            if (b0 == 169 && b1 == 254) {
                return true;
            }
            // 198.18.0.0/15 (Benchmarking)
            if (b0 == 198 && (b1 == 18 || b1 == 19)) {
                return true;
            }
            // 224.0.0.0/4 & 240.0.0.0/4 (Multicast / Reserved)
            if (b0 >= 224) {
                return true;
            }
        } else if (addr instanceof Inet6Address) {
            byte[] b = addr.getAddress();
            int b0 = b[0] & 0xFF;
            // fc00::/7 (Unique local address)
            if ((b0 & 0xFE) == 0xFC) {
                return true;
            }
        }
        return false;
    }

    /**
     * 自动识别平台标识
     */
    public static String detectPlatform(String url) {
        if (url == null || url.trim().isEmpty()) {
            return "WEB";
        }
        String host = extractHostLower(url);
        if (host.contains("bilibili.com") || host.contains("b23.tv")) {
            return "BILIBILI";
        }
        if (host.contains("youtube.com") || host.contains("youtu.be")) {
            return "YOUTUBE";
        }
        if (host.contains("zhihu.com")) {
            return "ZHIHU";
        }
        if (host.contains("juejin.cn")) {
            return "JUEJIN";
        }
        if (host.contains("csdn.net")) {
            return "CSDN";
        }
        if (host.contains("github.com") || host.contains("github.io")) {
            return "GITHUB";
        }
        if (host.contains("developer.mozilla.org")) {
            return "MDN";
        }
        if (host.startsWith("docs.") || host.contains("arxiv.org") || host.contains("wikipedia.org")
                || host.contains("oi-wiki.org") || url.toLowerCase(Locale.ROOT).contains("/docs/")) {
            return "DOCS";
        }
        return "WEB";
    }

    /**
     * 按 URL 和平台推断资料类型
     */
    public static String inferResourceType(String url, String platform) {
        String p = platform == null ? detectPlatform(url) : platform.trim().toUpperCase(Locale.ROOT);
        if ("BILIBILI".equals(p) || "YOUTUBE".equals(p)) {
            return TYPE_VIDEO;
        }
        String host = extractHostLower(url);
        if (host.contains("vimeo.com") || host.contains("youku.com") || host.contains("iqiyi.com")
                || host.contains("icourse163.org")) {
            return TYPE_VIDEO;
        }
        if ("MDN".equals(p) || "DOCS".equals(p) || "GITHUB".equals(p)) {
            return TYPE_DOC;
        }
        if (url != null && url.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            return TYPE_DOC;
        }
        return TYPE_ARTICLE;
    }

    /**
     * 规范化资料类型
     */
    public static String normalizeResourceType(String rawType, String url, String platform) {
        if (rawType == null || rawType.trim().isEmpty()) {
            return inferResourceType(url, platform);
        }
        String upper = rawType.trim().toUpperCase(Locale.ROOT);
        if (TYPE_ARTICLE.equals(upper) || TYPE_VIDEO.equals(upper) || TYPE_DOC.equals(upper)) {
            return upper;
        }
        return inferResourceType(url, platform);
    }

    /**
     * 从 URL 中提取视频起始时间戳（秒），支持 ?t=125 / ?t=2m5s / ?start=90 / #t=60
     */
    public static Integer extractStartSeconds(String url) {
        if (url == null || url.trim().isEmpty()) {
            return null;
        }
        Matcher m = TIME_PARAM_PATTERN.matcher(url);
        if (!m.find()) {
            return null;
        }
        String token = m.group(1);
        if (token == null || token.isEmpty()) {
            return null;
        }
        if (token.matches("^\\d+$")) {
            int sec = parseSafeInt(token);
            return sec > 0 ? sec : null;
        }
        Matcher hms = HMS_PATTERN.matcher(token);
        if (hms.matches()) {
            int h = parseSafeInt(hms.group(1));
            int min = parseSafeInt(hms.group(2));
            int s = parseSafeInt(hms.group(3));
            int total = h * 3600 + min * 60 + s;
            return total > 0 ? total : null;
        }
        return null;
    }

    /**
     * 生成带时间戳参数的直达链接
     */
    public static String buildJumpUrl(String url, String platform, Integer startSeconds) {
        if (url == null || url.trim().isEmpty()) {
            return "";
        }
        if (startSeconds == null || startSeconds <= 0) {
            return url;
        }
        if (TIME_PARAM_PATTERN.matcher(url).find()) {
            return url;
        }
        String sep = url.contains("?") ? "&" : "?";
        int hashIdx = url.indexOf('#');
        if (hashIdx >= 0) {
            String base = url.substring(0, hashIdx);
            String frag = url.substring(hashIdx);
            String s = base.contains("?") ? "&" : "?";
            return base + s + "t=" + startSeconds + frag;
        }
        return url + sep + "t=" + startSeconds;
    }

    /**
     * 为受信任的视频平台（B站 / YouTube）构造安全的 Web 内嵌播放器地址
     */
    public static String buildEmbedUrl(String url, String platform, Integer startSeconds) {
        if (url == null || url.trim().isEmpty()) {
            return null;
        }
        String p = platform == null ? detectPlatform(url) : platform.trim().toUpperCase(Locale.ROOT);
        if ("BILIBILI".equals(p)) {
            Matcher bv = BILIBILI_BV_PATTERN.matcher(url);
            if (bv.find()) {
                StringBuilder sb = new StringBuilder("https://player.bilibili.com/player.html?bvid=");
                sb.append(bv.group(1)).append("&high_quality=1&danmaku=0&autoplay=0");
                Integer page = extractBilibiliPage(url);
                if (page != null && page > 0) {
                    sb.append("&p=").append(page);
                }
                if (startSeconds != null && startSeconds > 0) {
                    sb.append("&t=").append(startSeconds);
                }
                return sb.toString();
            }
        } else if ("YOUTUBE".equals(p)) {
            String vid = extractYoutubeId(url);
            if (vid != null) {
                StringBuilder sb = new StringBuilder("https://www.youtube-nocookie.com/embed/");
                sb.append(vid);
                if (startSeconds != null && startSeconds > 0) {
                    sb.append("?start=").append(startSeconds);
                }
                return sb.toString();
            }
        }
        return null;
    }

    /**
     * 将秒数格式化为 mm:ss 或 hh:mm:ss
     */
    public static String formatTimestamp(Integer seconds) {
        if (seconds == null || seconds <= 0) {
            return "";
        }
        int total = seconds.intValue();
        int h = total / 3600;
        int m = (total % 3600) / 60;
        int s = total % 60;
        if (h > 0) {
            return String.format("%d:%02d:%02d", h, m, s);
        }
        return String.format("%02d:%02d", m, s);
    }

    private static Integer extractBilibiliPage(String url) {
        if (url == null || url.isEmpty()) {
            return null;
        }
        Matcher m = BILIBILI_PAGE_PATTERN.matcher(url);
        if (!m.find()) {
            return null;
        }
        int page = parseSafeInt(m.group(1));
        return (page > 0 && page <= 9999) ? page : null;
    }

    private static String extractYoutubeId(String url) {
        Matcher m1 = YOUTUBE_V_PATTERN.matcher(url);
        if (m1.find()) {
            return m1.group(1);
        }
        Matcher m2 = YOUTUBE_SHORT_PATTERN.matcher(url);
        if (m2.find()) {
            return m2.group(1);
        }
        return null;
    }

    private static String extractHostLower(String url) {
        try {
            URI uri = URI.create(url.trim());
            return uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        } catch (Exception e) {
            return "";
        }
    }

    private static int parseSafeInt(String s) {
        if (s == null || s.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
