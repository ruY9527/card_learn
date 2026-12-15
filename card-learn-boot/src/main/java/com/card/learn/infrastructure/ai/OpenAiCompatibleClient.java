package com.card.learn.infrastructure.ai;

import com.card.learn.common.exception.BusinessException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

/**
 * OpenAI 兼容协议 LLM 客户端。
 * <p>基于 Spring RestTemplate + Jackson ObjectMapper（JDK8 兼容），
 * 支持自定义连接/读取超时、429/5xx/超时最多 2 次指数退避重试，
 * 并自动剥离模型返回的 Markdown 代码块包裹。</p>
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OpenAiCompatibleClient {

    /** 最大重试次数（不含首次请求） */
    private static final int MAX_RETRIES = 2;

    /** 基础退避毫秒数 */
    private static final long BASE_BACKOFF_MILLIS = 500L;

    private final ObjectMapper objectMapper;

    /**
     * 发起一次对话补全请求（含重试）
     */
    public LlmChatResponse chat(LlmRuntimeConfig config, LlmChatRequest request) {
        if (config == null) {
            throw new BusinessException("AI 配置缺失");
        }
        if (config.getBaseUrl() == null || config.getBaseUrl().trim().isEmpty()) {
            throw new BusinessException("AI 接口地址未配置");
        }
        if (config.getApiKey() == null || config.getApiKey().trim().isEmpty()) {
            throw new BusinessException("AI API Key 未配置");
        }

        String url = buildCompletionsUrl(config.getBaseUrl());
        int timeoutMs = Math.max(1, config.getTimeoutSeconds()) * 1000;
        RestTemplate restTemplate = newRestTemplate(timeoutMs);
        String body = serialize(request);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(HttpHeaders.AUTHORIZATION, "Bearer " + config.getApiKey().trim());
        HttpEntity<String> entity = new HttpEntity<>(body, headers);

        RuntimeException lastError = null;
        for (int attempt = 0; attempt <= MAX_RETRIES; attempt++) {
            try {
                ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
                return parseResponse(response.getBody(), config.getModel());
            } catch (HttpStatusCodeException e) {
                int status = e.getRawStatusCode();
                lastError = new BusinessException(buildErrorMessage("AI 接口调用失败(" + status + ")", e.getResponseBodyAsString()));
                if (!isRetryableStatus(status) || attempt == MAX_RETRIES) {
                    throw lastError;
                }
                log.warn("AI 接口返回 {}，第 {} 次重试", status, attempt + 1);
            } catch (ResourceAccessException e) {
                lastError = new BusinessException("AI 接口请求超时或网络异常");
                if (attempt == MAX_RETRIES) {
                    throw lastError;
                }
                log.warn("AI 接口请求超时，第 {} 次重试", attempt + 1);
            } catch (BusinessException e) {
                throw e;
            } catch (Exception e) {
                lastError = new BusinessException("AI 接口调用异常");
                if (attempt == MAX_RETRIES) {
                    throw lastError;
                }
                log.warn("AI 接口调用异常，第 {} 次重试: {}", attempt + 1, e.getClass().getSimpleName());
            }
            backoff(attempt);
        }
        throw lastError != null ? lastError : new BusinessException("AI 接口调用失败");
    }

    /**
     * 直接返回模型回复文本（已剥离 Markdown 代码块包裹）
     */
    public String chatContent(LlmRuntimeConfig config, LlmChatRequest request) {
        LlmChatResponse response = chat(config, request);
        return stripMarkdownCodeFence(response.getContent());
    }

    /**
     * 构建 RestTemplate（子类/测试可覆盖注入 Mock）
     */
    protected RestTemplate newRestTemplate(int timeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);
        return new RestTemplate(factory);
    }

    /**
     * 重试退避（可覆盖以便单测加速）
     */
    protected void backoff(int attempt) {
        long millis = BASE_BACKOFF_MILLIS * (1L << attempt);
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private String buildCompletionsUrl(String baseUrl) {
        String trimmed = baseUrl.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        if (trimmed.endsWith("/chat/completions")) {
            return trimmed;
        }
        return trimmed + "/chat/completions";
    }

    private String serialize(LlmChatRequest request) {
        try {
            return objectMapper.writeValueAsString(request);
        } catch (Exception e) {
            throw new BusinessException("AI 请求序列化失败");
        }
    }

    private LlmChatResponse parseResponse(String body, String fallbackModel) {
        if (body == null || body.trim().isEmpty()) {
            throw new BusinessException("AI 接口返回为空");
        }
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode choices = root.path("choices");
            if (!choices.isArray() || choices.size() == 0) {
                throw new BusinessException("AI 接口返回格式异常");
            }
            JsonNode message = choices.get(0).path("message");
            String content = message.path("content").asText("");
            JsonNode usage = root.path("usage");
            int promptTokens = usage.path("prompt_tokens").asInt(0);
            int completionTokens = usage.path("completion_tokens").asInt(0);
            int totalTokens = usage.path("total_tokens").asInt(promptTokens + completionTokens);
            String model = root.path("model").asText(fallbackModel);
            return LlmChatResponse.builder()
                    .content(stripMarkdownCodeFence(content))
                    .model(model)
                    .promptTokens(promptTokens)
                    .completionTokens(completionTokens)
                    .totalTokens(totalTokens)
                    .build();
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("AI 接口响应解析失败");
        }
    }

    private boolean isRetryableStatus(int status) {
        return status == 429 || status >= 500;
    }

    private String buildErrorMessage(String prefix, String responseBody) {
        if (responseBody == null || responseBody.trim().isEmpty()) {
            return prefix;
        }
        String snippet = responseBody.length() > 120 ? responseBody.substring(0, 120) : responseBody;
        return prefix + ": " + snippet;
    }

    /**
     * 剥离 Markdown 代码块包裹：```json ... ``` / ``` ... ```
     */
    public String stripMarkdownCodeFence(String content) {
        if (content == null) {
            return "";
        }
        String trimmed = content.trim();
        if (!trimmed.startsWith("```")) {
            return trimmed;
        }
        int firstLineEnd = trimmed.indexOf('\n');
        if (firstLineEnd < 0) {
            String singleLine = trimmed.substring(3);
            if (singleLine.endsWith("```")) {
                singleLine = singleLine.substring(0, singleLine.length() - 3);
            }
            singleLine = singleLine.trim();
            if (singleLine.startsWith("json")) {
                singleLine = singleLine.substring(4).trim();
            }
            return singleLine;
        }
        String inner = trimmed.substring(firstLineEnd + 1).trim();
        if (inner.endsWith("```")) {
            inner = inner.substring(0, inner.length() - 3).trim();
        }
        return inner;
    }
}
