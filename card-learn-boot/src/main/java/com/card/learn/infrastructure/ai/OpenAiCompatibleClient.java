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
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RequestCallback;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.ResponseExtractor;
import org.springframework.web.client.RestTemplate;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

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
     * v7.0 SSE 流式对话补全（实时回调增量文本块，返回聚合后的完整响应）
     * <p>若中转服务忽略 stream=true 并返回常规 JSON，自动无缝解析并触发一次 onDelta 回调。</p>
     */
    public LlmChatResponse streamChat(final LlmRuntimeConfig config,
                                      final LlmChatRequest request,
                                      final Consumer<String> onDelta) {
        if (config == null) {
            throw new BusinessException("AI 配置缺失");
        }
        if (config.getBaseUrl() == null || config.getBaseUrl().trim().isEmpty()) {
            throw new BusinessException("AI 接口地址未配置");
        }
        if (config.getApiKey() == null || config.getApiKey().trim().isEmpty()) {
            throw new BusinessException("AI API Key 未配置");
        }

        final String url = buildCompletionsUrl(config.getBaseUrl());
        final int timeoutMs = Math.max(1, config.getTimeoutSeconds()) * 1000;
        final RestTemplate restTemplate = newRestTemplate(timeoutMs);

        LlmChatRequest streamReq = LlmChatRequest.builder()
                .model(request.getModel() != null ? request.getModel() : config.getModel())
                .messages(request.getMessages())
                .temperature(request.getTemperature())
                .maxTokens(request.getMaxTokens())
                .stream(Boolean.TRUE)
                .build();
        final String body = serialize(streamReq);

        RequestCallback requestCallback = new RequestCallback() {
            @Override
            public void doWithRequest(org.springframework.http.client.ClientHttpRequest clientRequest) throws IOException {
                clientRequest.getHeaders().setContentType(MediaType.APPLICATION_JSON);
                clientRequest.getHeaders().set(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE);
                clientRequest.getHeaders().set(HttpHeaders.AUTHORIZATION, "Bearer " + config.getApiKey().trim());
                OutputStream os = clientRequest.getBody();
                os.write(body.getBytes(StandardCharsets.UTF_8));
                os.flush();
            }
        };

        ResponseExtractor<LlmChatResponse> responseExtractor = new ResponseExtractor<LlmChatResponse>() {
            @Override
            public LlmChatResponse extractData(ClientHttpResponse response) throws IOException {
                MediaType contentType = response.getHeaders().getContentType();
                BufferedReader reader = new BufferedReader(
                        new InputStreamReader(response.getBody(), StandardCharsets.UTF_8));
                if (contentType != null && MediaType.APPLICATION_JSON.isCompatibleWith(contentType)) {
                    StringBuilder rawJson = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) {
                        rawJson.append(line).append('\n');
                    }
                    LlmChatResponse parsed = parseResponse(rawJson.toString(), config.getModel());
                    if (onDelta != null && parsed.getContent() != null && !parsed.getContent().isEmpty()) {
                        onDelta.accept(parsed.getContent());
                    }
                    return parsed;
                }

                StringBuilder fullText = new StringBuilder();
                String actualModel = config.getModel();
                int promptTokens = 0;
                int completionTokens = 0;
                int totalTokens = 0;

                String line;
                while ((line = reader.readLine()) != null) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith(":")) {
                        continue;
                    }
                    if (!trimmed.startsWith("data:")) {
                        continue;
                    }
                    String payload = trimmed.substring(5).trim();
                    if ("[DONE]".equals(payload) || payload.isEmpty()) {
                        if ("[DONE]".equals(payload)) {
                            break;
                        }
                        continue;
                    }
                    try {
                        JsonNode root = objectMapper.readTree(payload);
                        if (root.has("model") && !root.path("model").asText("").isEmpty()) {
                            actualModel = root.path("model").asText(actualModel);
                        }
                        JsonNode usage = root.path("usage");
                        if (!usage.isMissingNode() && !usage.isNull()) {
                            promptTokens = usage.path("prompt_tokens").asInt(promptTokens);
                            completionTokens = usage.path("completion_tokens").asInt(completionTokens);
                            totalTokens = usage.path("total_tokens").asInt(promptTokens + completionTokens);
                        }
                        JsonNode choices = root.path("choices");
                        if (choices.isArray() && choices.size() > 0) {
                            JsonNode first = choices.get(0);
                            String delta = first.path("delta").path("content").asText("");
                            if (delta.isEmpty()) {
                                delta = first.path("message").path("content").asText("");
                            }
                            if (!delta.isEmpty()) {
                                fullText.append(delta);
                                if (onDelta != null) {
                                    onDelta.accept(delta);
                                }
                            }
                        }
                    } catch (Exception ignored) {
                        // 忽略单个心跳块或非标准事件片段
                    }
                }
                String finalContent = fullText.toString();
                if (totalTokens <= 0 && !finalContent.isEmpty()) {
                    // 部分 OpenAI 兼容端点流式返回不携带 usage，按字符做保守估算供监控统计
                    completionTokens = Math.max(1, finalContent.length() / 2);
                    promptTokens = Math.max(1, body.length() / 4);
                    totalTokens = promptTokens + completionTokens;
                }
                return LlmChatResponse.builder()
                        .content(finalContent)
                        .model(actualModel)
                        .promptTokens(promptTokens)
                        .completionTokens(completionTokens)
                        .totalTokens(totalTokens)
                        .build();
            }
        };

        try {
            LlmChatResponse resp = restTemplate.execute(url, HttpMethod.POST, requestCallback, responseExtractor);
            if (resp == null) {
                throw new BusinessException("AI 流式接口返回为空");
            }
            return resp;
        } catch (HttpStatusCodeException e) {
            throw new BusinessException(buildErrorMessage("AI 接口调用失败(" + e.getRawStatusCode() + ")", e.getResponseBodyAsString()));
        } catch (ResourceAccessException e) {
            throw new BusinessException("AI 接口请求超时或网络异常");
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException("AI 流式调用异常: " + e.getClass().getSimpleName());
        }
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
