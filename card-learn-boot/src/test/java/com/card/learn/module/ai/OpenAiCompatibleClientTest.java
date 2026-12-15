package com.card.learn.module.ai;

import com.card.learn.common.exception.BusinessException;
import com.card.learn.infrastructure.ai.LlmChatRequest;
import com.card.learn.infrastructure.ai.LlmChatResponse;
import com.card.learn.infrastructure.ai.LlmRuntimeConfig;
import com.card.learn.infrastructure.ai.OpenAiCompatibleClient;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * OpenAiCompatibleClient 单元测试：
 * Mock HTTP 响应解析、Markdown 代码块包裹剥离、429/5xx 与超时指数退避重试。
 */
class OpenAiCompatibleClientTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String API_URL = "https://api.example.com/v1/chat/completions";

    private static class TestableClient extends OpenAiCompatibleClient {

        private final RestTemplate restTemplate;
        private int backoffCount = 0;

        TestableClient(ObjectMapper mapper, RestTemplate restTemplate) {
            super(mapper);
            this.restTemplate = restTemplate;
        }

        @Override
        protected RestTemplate newRestTemplate(int timeoutMs) {
            return restTemplate;
        }

        @Override
        protected void backoff(int attempt) {
            backoffCount++;
        }

        int getBackoffCount() {
            return backoffCount;
        }
    }

    /** 始终抛出 ResourceAccessException 的请求工厂，用于模拟读取超时 */
    private static class TimeoutRequestFactory implements ClientHttpRequestFactory {

        private int attempts = 0;

        @Override
        public ClientHttpRequest createRequest(URI uri, HttpMethod httpMethod) {
            attempts++;
            throw new ResourceAccessException("Read timed out");
        }
    }

    private LlmRuntimeConfig config() {
        return LlmRuntimeConfig.builder()
                .enabled(true)
                .baseUrl("https://api.example.com/v1")
                .apiKey("sk-test-123456")
                .model("gpt-4o-mini")
                .timeoutSeconds(30)
                .maxTokens(1024)
                .dailyUserQuota(20)
                .build();
    }

    @Test
    void chat_success_parsesContentTokensAndStripsCodeFence() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        String body = "{\"model\":\"gpt-4o-mini\",\"choices\":[{\"message\":{\"role\":\"assistant\","
                + "\"content\":\"```json\\n[{\\\"frontContent\\\":\\\"TCP 三次握手的作用\\\"}]\\n```\"}}],"
                + "\"usage\":{\"prompt_tokens\":12,\"completion_tokens\":8,\"total_tokens\":20}}";
        server.expect(requestTo(API_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer sk-test-123456"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        TestableClient client = new TestableClient(objectMapper, restTemplate);
        LlmChatResponse response = client.chat(config(),
                LlmChatRequest.of("gpt-4o-mini", "system", "user", 128));

        assertEquals("[{\"frontContent\":\"TCP 三次握手的作用\"}]", response.getContent());
        assertFalse(response.getContent().contains("```"));
        assertEquals("gpt-4o-mini", response.getModel());
        assertEquals(12, response.getPromptTokens());
        assertEquals(8, response.getCompletionTokens());
        assertEquals(20, response.getTotalTokens());
        assertEquals(0, client.getBackoffCount());
        server.verify();
    }

    @Test
    void chat_retriesOn500ThenSucceeds() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        server.expect(requestTo(API_URL))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR)
                        .body("{\"error\":\"upstream busy\"}")
                        .contentType(MediaType.APPLICATION_JSON));
        String okBody = "{\"model\":\"gpt-4o-mini\",\"choices\":[{\"message\":{\"content\":\"ok\"}}],"
                + "\"usage\":{\"prompt_tokens\":3,\"completion_tokens\":2,\"total_tokens\":5}}";
        server.expect(requestTo(API_URL))
                .andRespond(withSuccess(okBody, MediaType.APPLICATION_JSON));

        TestableClient client = new TestableClient(objectMapper, restTemplate);
        LlmChatResponse response = client.chat(config(),
                LlmChatRequest.of("gpt-4o-mini", "system", "user", 128));

        assertEquals("ok", response.getContent());
        assertEquals(1, client.getBackoffCount());
        server.verify();
    }

    @Test
    void chat_retriesOn429AndFailsAfterMaxRetries() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        for (int i = 0; i < 3; i++) {
            server.expect(requestTo(API_URL))
                    .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                            .body("{\"error\":\"rate limit\"}")
                            .contentType(MediaType.APPLICATION_JSON));
        }

        TestableClient client = new TestableClient(objectMapper, restTemplate);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> client.chat(config(), LlmChatRequest.of("gpt-4o-mini", "system", "user", 128)));

        assertTrue(ex.getMessage().contains("AI 接口调用失败(429)"));
        assertEquals(2, client.getBackoffCount());
        server.verify();
    }

    @Test
    void chat_retriesOnTimeoutThenThrows() {
        TimeoutRequestFactory factory = new TimeoutRequestFactory();
        RestTemplate restTemplate = new RestTemplate(factory);
        TestableClient client = new TestableClient(objectMapper, restTemplate);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> client.chat(config(), LlmChatRequest.of("gpt-4o-mini", "system", "user", 128)));

        assertEquals("AI 接口请求超时或网络异常", ex.getMessage());
        assertEquals(3, factory.attempts);
        assertEquals(2, client.getBackoffCount());
    }

    @Test
    void chat_missingApiKey_throwsBusinessException() {
        LlmRuntimeConfig noKey = config();
        noKey.setApiKey("  ");
        TestableClient client = new TestableClient(objectMapper, new RestTemplate());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> client.chat(noKey, LlmChatRequest.of("gpt-4o-mini", "system", "user", 128)));
        assertEquals("AI API Key 未配置", ex.getMessage());
    }

    @Test
    void stripMarkdownCodeFence_handlesVariousWrappers() {
        TestableClient client = new TestableClient(objectMapper, new RestTemplate());

        assertEquals("{\"a\":1}", client.stripMarkdownCodeFence("```json\n{\"a\":1}\n```"));
        assertEquals("hello", client.stripMarkdownCodeFence("```\nhello\n```"));
        assertEquals("plain text", client.stripMarkdownCodeFence("  plain text  "));
        assertEquals("[1,2]", client.stripMarkdownCodeFence("```json [1,2] ```"));
        assertEquals("", client.stripMarkdownCodeFence(null));
    }

    @Test
    void chatContent_returnsStrippedText() {
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer server = MockRestServiceServer.bindTo(restTemplate).build();
        String body = "{\"choices\":[{\"message\":{\"content\":\"```json\\n{\\\"ok\\\":true}\\n```\"}}]}";
        server.expect(requestTo(API_URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));

        TestableClient client = new TestableClient(objectMapper, restTemplate);
        String content = client.chatContent(config(), LlmChatRequest.of("gpt-4o-mini", "system", "user", 64));

        assertEquals("{\"ok\":true}", content);
        server.verify();
    }
}
