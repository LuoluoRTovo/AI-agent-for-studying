package com.example.demo;

import ch.qos.logback.core.util.StringUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Slf4j
@Service
public class AiService {

    private static final Logger logger = LoggerFactory.getLogger(AiService.class);



    @Value("${ai.qwen.api-key}")
    private String apiKey;

    @Value("${ai.qwen.model:qwen-max}")
    private String model;

    @Value("${ai.qwen.temperature:0.7}")
    private double temperature;

    @Value("${ai.qwen.max-tokens:2048}")
    private int maxTokens;

    private static final String QWEN_API_URL = "https://dashscope.aliyuncs.com/api/v1/services/aigc/text-generation/generation";
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AiService() {
        // 配置 RestTemplate 超时设置
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000); // 连接超时 10 秒
        factory.setReadTimeout(30000); // 读取超时 30 秒
        this.restTemplate = new RestTemplate(factory);
    }

    public String getAiReply(String userMessage) {
        if(!StringUtils.hasText(userMessage)) {
            throw new IllegalArgumentException("userMessage is empty");
        }
        logger.info("收到的信息：{}", userMessage);
        // 构造请求 JSON
        String requestBody = """
            {
              "model": "%s",
              "parameters": {
                "temperature": %s,
                "max_tokens": %d
              },
              "input": {
                "messages": [
                  {
                    "role": "user",
                    "content": "%s"
                  }
                ]
              }
            }
            """.formatted(model, temperature, maxTokens, userMessage);

        // 设置请求头
        org.springframework.http.HttpHeaders headers = new org.springframework.http.HttpHeaders();
        headers.set("Authorization", "Bearer " + apiKey);
        headers.set("Content-Type", "application/json");

        org.springframework.http.HttpEntity<String> entity = new org.springframework.http.HttpEntity<>(requestBody, headers);

        int maxRetries = 3;
        int retryCount = 0;
        long backoffTime = 1000; // 初始退避时间 1 秒

        while (retryCount < maxRetries) {
            try {
                logger.info("调用 AI API (尝试 {} / {})", retryCount + 1, maxRetries);
                String response = restTemplate.postForObject(QWEN_API_URL, entity, String.class);
                if (response == null) {
                    logger.warn("AI 服务返回空响应");
                    return "AI 服务无响应";
                }

                // 解析 JSON 响应
                JsonNode root = objectMapper.readTree(response);
                
                // 检查响应是否包含错误信息
                if (root.has("error")) {
                    JsonNode errorNode = root.path("error");
                    String errorCode = errorNode.path("code").asText();
                    String errorMessage = errorNode.path("message").asText();
                    logger.error("AI API 返回错误 - 代码: {}, 消息: {}", errorCode, errorMessage);
                    return "AI 服务返回错误: " + errorMessage;
                }
                
                // 验证响应结构
                JsonNode output = root.path("output");
                if (!output.isObject()) {
                    logger.error("AI API 响应格式错误: 缺少 output 字段");
                    return "AI 服务响应格式错误";
                }
                
                // 提取 AI 回复内容
                JsonNode text = output.path("text");
                if (!text.isTextual()) {
                    logger.error("AI API 响应格式错误: 缺少 text 字段");
                    return "AI 服务响应格式错误";
                }
                
                // 获取回复文本并记录日志
                String reply = text.asText();
                logger.info("AI 返回回复: {}", reply.substring(0, Math.min(30, reply.length())));
                return reply;

            } catch (org.springframework.web.client.RestClientException e) {
                retryCount++;
                if (retryCount >= maxRetries) {
                    logger.error("网络请求失败，已达到最大重试次数", e);
                    return "网络请求失败：" + e.getMessage();
                }
                // 指数退避策略
                try {
                    long waitTime = backoffTime * (1L << (retryCount - 1));
                    logger.warn("网络请求失败，{} 秒后重试: {}", waitTime / 1000.0, e.getMessage());
                    Thread.sleep(waitTime);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    logger.error("线程被中断", ie);
                    return "操作被中断：" + ie.getMessage();
                }
            } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
                logger.error("JSON 解析失败", e);
                return "AI 响应解析失败：" + e.getMessage();
            } catch (Exception e) {
                logger.error("调用 AI 时发生未知错误", e);
                return "调用 AI 时发生未知错误：" + e.getMessage();
            }
        }
        return "抱歉，调用 AI 时出错了：达到最大重试次数";
    }
}