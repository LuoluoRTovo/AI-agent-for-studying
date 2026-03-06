package com.example.demo;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ai")
@CrossOrigin(origins = "*") // 允许前端跨域请求（开发阶段）
public class AiAgentController {

    private final AiService aiService;

    public AiAgentController(AiService aiService) {
        this.aiService = aiService;
    }

    @PostMapping("/chat")
    public AiResponse chat(@RequestBody AiRequest request) {
        String reply = aiService.getAiReply(request.getMessage());
        AiResponse response = new AiResponse();
        response.setReply(reply);
        return response;
    }
}