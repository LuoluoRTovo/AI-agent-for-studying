package com.example.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiServiceTest {

    @Mock
    private RestTemplate restTemplate;

    @Mock
    private ObjectMapper objectMapper;

    private AiService aiService;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        // 使用测试构造函数创建实例
        aiService = new AiService(restTemplate, objectMapper);
        // 设置测试所需的属性
        aiService.apiKey = "test-api-key";
        aiService.model = "qwen-max";
        aiService.temperature = 0.7;
        aiService.maxTokens = 2048;
    }

    @Test
    void testGetAiReply_EmptyMessage() {
        // 测试空消息参数
        assertThrows(IllegalArgumentException.class, () -> {
            aiService.getAiReply("");
        });
    }

    @Test
    void testGetAiReply_NullMessage() {
        // 测试 null 消息参数
        assertThrows(IllegalArgumentException.class, () -> {
            aiService.getAiReply(null);
        });
    }

    @Test
    void testGetAiReply_Success() throws Exception {
        // 模拟成功响应
        String mockResponse = "{\"output\": {\"text\": \"Hello, this is a test response\"}}";
        ObjectMapper realObjectMapper = new ObjectMapper();
        JsonNode mockJsonNode = realObjectMapper.readTree(mockResponse);
        
        when(restTemplate.postForObject(anyString(), any(), eq(String.class)))
                .thenReturn(mockResponse);
        when(objectMapper.readTree(anyString())).thenReturn(mockJsonNode);

        String result = aiService.getAiReply("Hello, test");
        assertEquals("Hello, this is a test response", result);
    }

    @Test
    void testGetAiReply_NullResponse() {
        // 模拟返回 null 响应
        when(restTemplate.postForObject(anyString(), any(), eq(String.class)))
                .thenReturn(null);

        String result = aiService.getAiReply("Hello, test");
        assertEquals("AI 服务无响应", result);
    }

    @Test
    void testGetAiReply_ApiError() throws Exception {
        // 模拟 API 返回错误
        String mockResponse = "{\"error\": {\"code\": \"401\", \"message\": \"Unauthorized\"}}";
        ObjectMapper realObjectMapper = new ObjectMapper();
        JsonNode mockJsonNode = realObjectMapper.readTree(mockResponse);
        
        when(restTemplate.postForObject(anyString(), any(), eq(String.class)))
                .thenReturn(mockResponse);
        when(objectMapper.readTree(anyString())).thenReturn(mockJsonNode);

        String result = aiService.getAiReply("Hello, test");
        assertEquals("AI 服务返回错误: Unauthorized", result);
    }

    @Test
    void testGetAiReply_InvalidResponseFormat() throws Exception {
        // 模拟响应格式错误（缺少 output 字段）
        String mockResponse = "{\"invalid\": \"response\"}";
        ObjectMapper realObjectMapper = new ObjectMapper();
        JsonNode mockJsonNode = realObjectMapper.readTree(mockResponse);
        
        when(restTemplate.postForObject(anyString(), any(), eq(String.class)))
                .thenReturn(mockResponse);
        when(objectMapper.readTree(anyString())).thenReturn(mockJsonNode);

        String result = aiService.getAiReply("Hello, test");
        assertEquals("AI 服务响应格式错误", result);
    }

    @Test
    void testGetAiReply_NetworkError() {
        // 模拟网络错误
        when(restTemplate.postForObject(anyString(), any(), eq(String.class)))
                .thenThrow(new RestClientException("Network error"));

        String result = aiService.getAiReply("Hello, test");
        assertTrue(result.startsWith("网络请求失败："));
    }

    @Test
    void testGetAiReply_JsonParsingError() throws Exception {
        // 模拟 JSON 解析错误
        when(restTemplate.postForObject(anyString(), any(), eq(String.class)))
                .thenReturn("invalid json");
        when(objectMapper.readTree(anyString()))
                .thenThrow(new com.fasterxml.jackson.core.JsonProcessingException("JSON parsing error") {});

        String result = aiService.getAiReply("Hello, test");
        assertTrue(result.startsWith("AI 响应解析失败："));
    }
}
