package com.card.learn.module.content.util;

import com.card.learn.common.exception.BusinessException;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 带 SSRF 防护的外链安全抓取与连通性探测组件（v6.7，纯 JDK 8，无外部爬虫依赖）
 */
@Slf4j
@Component
public class SafeUrlFetcher {

    private static final int CONNECT_TIMEOUT_MS = 5000;
    private static final int READ_TIMEOUT_MS = 8000;
    private static final int MAX_REDIRECTS = 3;
    private static final int MAX_BODY_BYTES = 512 * 1024;
    private static final int MAX_EXTRACTED_TEXT_CHARS = 6000;
    private static final int MAX_SUMMARY_CHARS = 600;
    private static final String USER_AGENT =
            "Mozilla/5.0 (compatible; CardLearnBot/1.0; +https://github.com/ruy9527/card_learn)";

    private static final Pattern TITLE_PATTERN =
            Pattern.compile("<title[^>]*>([\\s\\S]*?)</title>", Pattern.CASE_INSENSITIVE);
    private static final Pattern META_TAG_PATTERN =
            Pattern.compile("<meta\\s+[^>]*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern ATTR_CONTENT_PATTERN =
            Pattern.compile("content\\s*=\\s*[\"']([^\"']*)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOISE_BLOCK_PATTERN = Pattern.compile(
            "<(script|style|noscript|svg|iframe|header|footer|nav)[^>]*>[\\s\\S]*?</\\1>",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern HTML_COMMENT_PATTERN = Pattern.compile("<!--[\\s\\S]*?-->");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern CHARSET_PATTERN =
            Pattern.compile("charset\\s*=\\s*([A-Za-z0-9_\\-]+)", Pattern.CASE_INSENSITIVE);

    @Data
    public static class FetchResult {
        private String url;
        private String platform;
        private String resourceType;
        private Integer startSeconds;
        private String title;
        private String extractedText;
        private String extractedSummary;
        /** OK / BROKEN / DEGRADED */
        private String status;
        private String message;
        private int httpStatus;
    }

    @Data
    public static class LinkCheckResult {
        /** OK / BROKEN / UNKNOWN */
        private String linkStatus;
        private int httpStatus;
        private String message;
    }

    /**
     * 安全抓取外链标题、元信息与清洗后的正文片段
     */
    public FetchResult fetchContent(String rawUrl) {
        String normalizedUrl = CardResourceUrlUtil.validateAndNormalizeUrl(rawUrl);
        FetchResult result = new FetchResult();
        result.setUrl(normalizedUrl);
        String platform = CardResourceUrlUtil.detectPlatform(normalizedUrl);
        result.setPlatform(platform);
        result.setResourceType(CardResourceUrlUtil.inferResourceType(normalizedUrl, platform));
        result.setStartSeconds(CardResourceUrlUtil.extractStartSeconds(normalizedUrl));

        // 严格 SSRF 校验（违规直接抛 BusinessException；DNS 暂时无法解析时允许降级保存）
        try {
            assertHostSafe(normalizedUrl);
        } catch (IOException dnsEx) {
            result.setTitle(defaultTitleFromUrl(normalizedUrl));
            result.setStatus("DEGRADED");
            result.setMessage("域名暂时无法解析，已降级保存链接，可手动填写摘要");
            return result;
        }

        try {
            HttpResponsePayload resp = executeRequest(normalizedUrl, "GET", true);
            result.setHttpStatus(resp.statusCode);
            if (resp.statusCode >= 200 && resp.statusCode < 400) {
                parseHtmlIntoResult(resp.body, result);
                if (result.getTitle() == null || result.getTitle().isEmpty()) {
                    result.setTitle(defaultTitleFromUrl(normalizedUrl));
                }
                if (result.getExtractedSummary() != null && !result.getExtractedSummary().isEmpty()) {
                    result.setStatus("OK");
                    result.setMessage("抓取成功");
                } else {
                    result.setStatus("DEGRADED");
                    result.setMessage("页面已访问，但正文受限（可能是动态渲染或视频页），建议补充摘要");
                }
            } else if (resp.statusCode == 404 || resp.statusCode == 410) {
                result.setTitle(defaultTitleFromUrl(normalizedUrl));
                result.setStatus("BROKEN");
                result.setMessage("目标页面不存在 (HTTP " + resp.statusCode + ")");
            } else {
                result.setTitle(defaultTitleFromUrl(normalizedUrl));
                result.setStatus("DEGRADED");
                result.setMessage("站点返回 HTTP " + resp.statusCode + "，已降级保存链接，可手动补充摘要");
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            log.debug("Fetch url degraded: {} -> {}", normalizedUrl, e.getMessage());
            result.setTitle(defaultTitleFromUrl(normalizedUrl));
            result.setStatus("DEGRADED");
            result.setMessage("外链抓取受限或超时，已降级保存链接，可手动填写摘要");
        }
        return result;
    }

    /**
     * 轻量外链连通性巡检（HEAD 优先，405/403 自动尝试 Range GET）
     */
    public LinkCheckResult checkLink(String rawUrl) {
        LinkCheckResult res = new LinkCheckResult();
        String normalizedUrl;
        try {
            normalizedUrl = CardResourceUrlUtil.validateAndNormalizeUrl(rawUrl);
            assertHostSafe(normalizedUrl);
        } catch (BusinessException e) {
            res.setLinkStatus(CardResourceUrlUtil.STATUS_BROKEN);
            res.setMessage(e.getMessage());
            return res;
        } catch (IOException e) {
            res.setLinkStatus(CardResourceUrlUtil.STATUS_BROKEN);
            res.setMessage("域名解析失败: " + e.getMessage());
            return res;
        }

        try {
            HttpResponsePayload head = executeRequest(normalizedUrl, "HEAD", false);
            int code = head.statusCode;
            if (code == 405 || code == 501 || code == 400) {
                HttpResponsePayload get = executeRequest(normalizedUrl, "GET", false);
                code = get.statusCode;
            }
            res.setHttpStatus(code);
            if (code >= 200 && code < 400) {
                res.setLinkStatus(CardResourceUrlUtil.STATUS_OK);
                res.setMessage("HTTP " + code);
            } else if (code == 403 || code == 429) {
                res.setLinkStatus(CardResourceUrlUtil.STATUS_UNKNOWN);
                res.setMessage("站点限制自动探测 (HTTP " + code + ")");
            } else {
                res.setLinkStatus(CardResourceUrlUtil.STATUS_BROKEN);
                res.setMessage("链接不可达 (HTTP " + code + ")");
            }
        } catch (BusinessException e) {
            res.setLinkStatus(CardResourceUrlUtil.STATUS_BROKEN);
            res.setMessage(e.getMessage());
        } catch (Exception e) {
            res.setLinkStatus(CardResourceUrlUtil.STATUS_BROKEN);
            res.setMessage("连接失败: " + (e.getMessage() == null ? "timeout" : e.getMessage()));
        }
        return res;
    }

    /**
     * 解析 HTML 文档标题、Meta 摘要与清洗正文（包级可见便于单测）
     */
    public static void parseHtmlIntoResult(String html, FetchResult result) {
        if (html == null || html.trim().isEmpty()) {
            return;
        }
        String ogTitle = extractMetaContent(html, "og:title");
        String htmlTitle = extractTagTitle(html);
        String title = (ogTitle != null && !ogTitle.isEmpty()) ? ogTitle : htmlTitle;
        if (title != null && title.length() > 180) {
            title = title.substring(0, 180);
        }
        result.setTitle(title);

        String ogDesc = extractMetaContent(html, "og:description");
        String metaDesc = extractMetaContent(html, "description");
        String bestMeta = (ogDesc != null && ogDesc.length() >= (metaDesc == null ? 0 : metaDesc.length()))
                ? ogDesc : metaDesc;

        String cleanedBody = extractPlainTextFromHtml(html);
        StringBuilder full = new StringBuilder();
        if (title != null && !title.isEmpty()) {
            full.append("标题：").append(title).append("\n");
        }
        if (bestMeta != null && !bestMeta.isEmpty()) {
            full.append("简介：").append(bestMeta).append("\n");
        }
        if (!cleanedBody.isEmpty()) {
            full.append(cleanedBody);
        }
        String combined = full.toString().trim();
        if (combined.length() > MAX_EXTRACTED_TEXT_CHARS) {
            combined = combined.substring(0, MAX_EXTRACTED_TEXT_CHARS);
        }
        result.setExtractedText(combined);

        String summarySource = (bestMeta != null && bestMeta.length() >= 40) ? bestMeta : cleanedBody;
        if (bestMeta != null && !bestMeta.isEmpty() && cleanedBody.length() > bestMeta.length() + 60) {
            summarySource = bestMeta + "\n" + cleanedBody;
        }
        String summary = summarySource == null ? "" : summarySource.trim();
        if (summary.length() > MAX_SUMMARY_CHARS) {
            summary = summary.substring(0, MAX_SUMMARY_CHARS) + "...";
        }
        result.setExtractedSummary(summary);
    }

    public static String extractPlainTextFromHtml(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        String s = HTML_COMMENT_PATTERN.matcher(html).replaceAll(" ");
        s = NOISE_BLOCK_PATTERN.matcher(s).replaceAll(" ");
        s = HTML_TAG_PATTERN.matcher(s).replaceAll(" ");
        s = decodeHtmlEntities(s);
        s = s.replaceAll("[ \\t\\x0B\\f\\r]+", " ");
        s = s.replaceAll("\\n{3,}", "\n\n").trim();
        if (s.length() > MAX_EXTRACTED_TEXT_CHARS) {
            return s.substring(0, MAX_EXTRACTED_TEXT_CHARS);
        }
        return s;
    }

    private void assertHostSafe(String url) throws IOException {
        URI uri = URI.create(url);
        String host = uri.getHost();
        if (host == null || host.trim().isEmpty()) {
            throw new BusinessException("外链域名无效");
        }
        String lowerHost = host.toLowerCase(Locale.ROOT);
        if ("localhost".equals(lowerHost) || lowerHost.endsWith(".localhost") || lowerHost.endsWith(".local")
                || lowerHost.endsWith(".internal")) {
            throw new BusinessException("出于安全限制，禁止访问本地或内网地址");
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(host);
            if (addresses == null || addresses.length == 0) {
                throw new IOException("无法解析目标域名: " + host);
            }
            for (InetAddress addr : addresses) {
                if (CardResourceUrlUtil.isPrivateOrReservedAddress(addr)) {
                    throw new BusinessException("出于安全限制，禁止访问内网或保留 IP 地址");
                }
            }
        } catch (BusinessException e) {
            throw e;
        } catch (IOException e) {
            throw e;
        } catch (Exception e) {
            throw new IOException("域名解析失败: " + host, e);
        }
    }

    private HttpResponsePayload executeRequest(String startUrl, String method, boolean readBody) throws IOException {
        String currentUrl = startUrl;
        for (int redirect = 0; redirect <= MAX_REDIRECTS; redirect++) {
            assertHostSafe(currentUrl);
            HttpURLConnection conn = (HttpURLConnection) new URL(currentUrl).openConnection();
            conn.setRequestMethod(method);
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,text/plain;q=0.9,*/*;q=0.8");
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9,en;q=0.8");
            if (!readBody && "GET".equals(method)) {
                conn.setRequestProperty("Range", "bytes=0-1023");
            }

            try {
                int status = conn.getResponseCode();
                if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                    String location = conn.getHeaderField("Location");
                    if (location == null || location.trim().isEmpty()) {
                        return new HttpResponsePayload(status, "");
                    }
                    URI resolved = URI.create(currentUrl).resolve(location.trim());
                    currentUrl = CardResourceUrlUtil.validateAndNormalizeUrl(resolved.toString());
                    continue;
                }
                String body = "";
                if (readBody && status >= 200 && status < 400) {
                    String contentType = conn.getContentType();
                    if (contentType == null || isTextLike(contentType)) {
                        body = readLimitedBody(conn.getInputStream(), resolveCharset(contentType));
                    }
                }
                return new HttpResponsePayload(status, body);
            } finally {
                conn.disconnect();
            }
        }
        throw new IOException("重定向次数过多");
    }

    private boolean isTextLike(String contentType) {
        String lower = contentType.toLowerCase(Locale.ROOT);
        return lower.contains("text/") || lower.contains("html") || lower.contains("json") || lower.contains("xml");
    }

    private Charset resolveCharset(String contentType) {
        if (contentType != null) {
            Matcher m = CHARSET_PATTERN.matcher(contentType);
            if (m.find()) {
                try {
                    return Charset.forName(m.group(1));
                } catch (Exception ignored) {
                    return StandardCharsets.UTF_8;
                }
            }
        }
        return StandardCharsets.UTF_8;
    }

    private String readLimitedBody(InputStream in, Charset charset) throws IOException {
        if (in == null) {
            return "";
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int total = 0;
        int n;
        try {
            while ((n = in.read(buf)) != -1) {
                int remain = MAX_BODY_BYTES - total;
                if (remain <= 0) {
                    break;
                }
                int toWrite = Math.min(n, remain);
                out.write(buf, 0, toWrite);
                total += toWrite;
            }
        } finally {
            in.close();
        }
        return new String(out.toByteArray(), charset);
    }

    private static String extractTagTitle(String html) {
        Matcher m = TITLE_PATTERN.matcher(html);
        if (m.find()) {
            return decodeHtmlEntities(m.group(1).replaceAll("\\s+", " ").trim());
        }
        return "";
    }

    private static String extractMetaContent(String html, String targetKey) {
        Matcher m = META_TAG_PATTERN.matcher(html);
        String lowerKey = targetKey.toLowerCase(Locale.ROOT);
        while (m.find()) {
            String tag = m.group();
            String lowerTag = tag.toLowerCase(Locale.ROOT);
            if (lowerTag.contains("name=\"" + lowerKey + "\"")
                    || lowerTag.contains("name='" + lowerKey + "'")
                    || lowerTag.contains("property=\"" + lowerKey + "\"")
                    || lowerTag.contains("property='" + lowerKey + "'")) {
                Matcher c = ATTR_CONTENT_PATTERN.matcher(tag);
                if (c.find()) {
                    return decodeHtmlEntities(c.group(1).replaceAll("\\s+", " ").trim());
                }
            }
        }
        return "";
    }

    private static String decodeHtmlEntities(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        return text.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&#x27;", "'");
    }

    private static String defaultTitleFromUrl(String url) {
        try {
            URI uri = URI.create(url);
            String host = uri.getHost() == null ? "参考资料" : uri.getHost();
            String path = uri.getPath();
            if (path != null && path.length() > 1) {
                String clean = path.endsWith("/") ? path.substring(0, path.length() - 1) : path;
                int slash = clean.lastIndexOf('/');
                String tail = slash >= 0 ? clean.substring(slash + 1) : clean;
                if (!tail.isEmpty() && tail.length() <= 60) {
                    return host + " / " + tail;
                }
            }
            return host;
        } catch (Exception e) {
            return "参考资料";
        }
    }

    private static final class HttpResponsePayload {
        private final int statusCode;
        private final String body;

        private HttpResponsePayload(int statusCode, String body) {
            this.statusCode = statusCode;
            this.body = body;
        }
    }
}
