package com.card.learn.module.content;

import com.card.learn.common.constant.CardIssueType;
import com.card.learn.common.constant.TransferFormat;
import com.card.learn.common.exception.BusinessException;
import com.card.learn.module.ai.support.AiPromptTemplates;
import com.card.learn.module.ai.support.ContentHashUtil;
import com.card.learn.module.content.model.dto.CardResourceDTO;
import com.card.learn.module.content.model.vo.ImportCardItem;
import com.card.learn.module.content.transfer.CardFileExporter;
import com.card.learn.module.content.transfer.CardFileParser;
import com.card.learn.module.content.util.CardResourceUrlUtil;
import com.card.learn.module.content.util.SafeUrlFetcher;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * v6.7 卡片扩展资料（文章/视频 URL）、SSRF 防护、摘要解析与导入导出单元测试
 */
class CardResourceAndOptimizeTest {

    @Test
    void urlValidationRejectsUnsafeProtocolsAndMalformedInput() {
        assertEquals("https://www.bilibili.com/video/BV1xx411c7mD?t=125",
                CardResourceUrlUtil.validateAndNormalizeUrl("  https://www.bilibili.com/video/BV1xx411c7mD?t=125  "));
        assertThrows(BusinessException.class, () -> CardResourceUrlUtil.validateAndNormalizeUrl("javascript:alert(1)"));
        assertThrows(BusinessException.class, () -> CardResourceUrlUtil.validateAndNormalizeUrl("file:///etc/passwd"));
        assertThrows(BusinessException.class, () -> CardResourceUrlUtil.validateAndNormalizeUrl("ftp://example.com/a"));
        assertThrows(BusinessException.class, () -> CardResourceUrlUtil.validateAndNormalizeUrl("https://user:pass@example.com"));
        assertThrows(BusinessException.class, () -> CardResourceUrlUtil.validateAndNormalizeUrl("https://example.com/a b"));
    }

    @Test
    void ssrfGuardBlocksPrivateLoopbackAndMetadataAddresses() throws Exception {
        assertTrue(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("127.0.0.1")));
        assertTrue(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("10.0.0.5")));
        assertTrue(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("172.16.12.8")));
        assertTrue(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("192.168.1.10")));
        assertTrue(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("169.254.169.254")));
        assertTrue(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("100.64.0.1")));
        assertTrue(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("::1")));
        assertFalse(CardResourceUrlUtil.isPrivateOrReservedAddress(InetAddress.getByName("93.184.216.34")));
    }

    @Test
    void detectsPlatformTypeTimestampAndBuildsJumpAndEmbedUrls() {
        String bili = "https://www.bilibili.com/video/BV1xx411c7mD?t=2m15s";
        assertEquals("BILIBILI", CardResourceUrlUtil.detectPlatform(bili));
        assertEquals("VIDEO", CardResourceUrlUtil.inferResourceType(bili, "BILIBILI"));
        assertEquals(Integer.valueOf(135), CardResourceUrlUtil.extractStartSeconds(bili));
        assertEquals("02:15", CardResourceUrlUtil.formatTimestamp(135));
        assertTrue(CardResourceUrlUtil.buildEmbedUrl(bili, "BILIBILI", 135)
                .startsWith("https://player.bilibili.com/player.html?bvid=BV1xx411c7mD"));

        String biliPaged = "https://www.bilibili.com/video/BV1b7411N798?p=12&t=45";
        assertEquals("https://player.bilibili.com/player.html?bvid=BV1b7411N798&high_quality=1&danmaku=0&autoplay=0&p=12&t=45",
                CardResourceUrlUtil.buildEmbedUrl(biliPaged, "BILIBILI", 45));

        String yt = "https://youtu.be/dQw4w9WgXcQ";
        assertEquals("YOUTUBE", CardResourceUrlUtil.detectPlatform(yt));
        assertEquals("https://youtu.be/dQw4w9WgXcQ?t=90", CardResourceUrlUtil.buildJumpUrl(yt, "YOUTUBE", 90));
        assertEquals("https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?start=90",
                CardResourceUrlUtil.buildEmbedUrl(yt, "YOUTUBE", 90));

        String mdn = "https://developer.mozilla.org/zh-CN/docs/Web/HTTP/Overview";
        assertEquals("MDN", CardResourceUrlUtil.detectPlatform(mdn));
        assertEquals("DOC", CardResourceUrlUtil.inferResourceType(mdn, "MDN"));
        assertNull(CardResourceUrlUtil.buildEmbedUrl(mdn, "MDN", null));
    }

    @Test
    void htmlParserExtractsTitleMetaDescriptionAndStripsScripts() {
        String html = "<html><head><title>TCP 三次握手详解</title>"
                + "<meta name=\"description\" content=\"图解 TCP 三次握手与 SYN 队列核心考点，避免半连接泛洪。\"/>"
                + "<script>alert('xss')</script></head>"
                + "<body><h1>TCP 握手</h1><p>客户端发送 SYN=1, seq=x。</p></body></html>";
        SafeUrlFetcher.FetchResult res = new SafeUrlFetcher.FetchResult();
        SafeUrlFetcher.parseHtmlIntoResult(html, res);

        assertEquals("TCP 三次握手详解", res.getTitle());
        assertNotNull(res.getExtractedSummary());
        assertTrue(res.getExtractedSummary().contains("TCP 三次握手"));
        assertFalse(res.getExtractedText().contains("alert('xss')"));
    }

    @Test
    void contentHashWithResourcesRemainsBackwardCompatibleWhenEmpty() {
        String base = ContentHashUtil.hashCard("什么是死锁？", "四个必要条件");
        assertEquals(base, ContentHashUtil.hashCardWithResources("什么是死锁？", "四个必要条件", ""));
        assertNotEquals(base, ContentHashUtil.hashCardWithResources("什么是死锁？", "四个必要条件", "https://example.com|摘要"));
    }

    @Test
    void transferJsonRoundTripPreservesCardResources() {
        ObjectMapper mapper = new ObjectMapper();
        CardFileExporter exporter = new CardFileExporter(mapper);
        CardFileParser parser = new CardFileParser(mapper);

        CardResourceDTO r = new CardResourceDTO();
        r.setTitle("B站死锁银行家算法精讲");
        r.setUrl("https://www.bilibili.com/video/BV1xx411c7mD");
        r.setResourceType("VIDEO");
        r.setPlatform("BILIBILI");
        r.setStartSeconds(180);
        r.setExtractedSummary("讲解安全序列判断步骤");

        ImportCardItem item = new ImportCardItem();
        item.setFrontContent("银行家算法如何判断系统处于安全状态？");
        item.setBackContent("寻找至少一个安全序列使所有进程依次完成。");
        item.setCardType("QA");
        item.setDifficultyLevel(4);
        item.setTags(Collections.singletonList("操作系统"));
        item.setResources(Collections.singletonList(r));

        CardFileExporter.ExportPayload payload = exporter.export("os", Collections.singletonList(item), TransferFormat.JSON);
        CardFileParser.ParseResult parsed = parser.parse(payload.getBytes(), payload.getFileName(), TransferFormat.JSON);
        assertEquals(1, parsed.getItems().size());
        ImportCardItem restored = parsed.getItems().get(0);
        assertNotNull(restored.getResources());
        assertEquals(1, restored.getResources().size());
        assertEquals("https://www.bilibili.com/video/BV1xx411c7mD", restored.getResources().get(0).getUrl());
        assertEquals(Integer.valueOf(180), restored.getResources().get(0).getStartSeconds());
        assertEquals(CardIssueType.BROKEN_RESOURCE_LINK, CardIssueType.fromCode("BROKEN_RESOURCE_LINK"));
    }

    @Test
    void optimizePromptWrapsCardAndResourcesInXmlIsolationTags() {
        String prompt = AiPromptTemplates.cardOptimizeUserPrompt("Q", "A", "[1] 视频摘要", "补充易错点");
        assertTrue(prompt.contains("<card>"));
        assertTrue(prompt.contains("<resources>"));
        assertTrue(prompt.contains("<focus_hint>补充易错点</focus_hint>"));
    }
}
