package com.ragai.controller;

import com.ragai.dto.ApiResponse;
import com.ragai.dto.ChatMessageDTO;
import com.ragai.dto.ChatSessionDTO;
import com.ragai.service.ChatService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 聊天控制器
 * 
 * 提供多轮对话API接口
 * 支持基于已上传文档的智能问答，返回引用的原文件链接
 */
@Slf4j
@RestController
@RequestMapping("/api/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    /**
     * 创建新会话
     * 
     * @return 会话信息
     */
    @PostMapping("/session")
    public ApiResponse<Map<String, Object>> createSession() {
        log.info("创建新会话");
        
        try {
            var session = chatService.createSession();
            Map<String, Object> result = new HashMap<>();
            result.put("id", session.getId());
            result.put("title", session.getTitle());
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("创建会话失败", e);
            return ApiResponse.error("创建会话失败: " + e.getMessage());
        }
    }

    /**
     * 获取所有会话列表
     * 
     * @return 会话列表
     */
    @GetMapping("/sessions")
    public ApiResponse<List<ChatSessionDTO>> getSessionList() {
        log.info("获取会话列表");
        
        try {
            List<ChatSessionDTO> sessions = chatService.getSessionList();
            return ApiResponse.success(sessions);
        } catch (Exception e) {
            log.error("获取会话列表失败", e);
            return ApiResponse.error("获取会话列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取会话历史消息
     * 
     * @param sessionId 会话ID
     * @return 消息列表
     */
    @GetMapping("/session/{sessionId}")
    public ApiResponse<List<ChatMessageDTO>> getSessionHistory(@PathVariable String sessionId) {
        log.info("获取会话历史，会话ID: {}", sessionId);
        
        try {
            List<ChatMessageDTO> messages = chatService.getSessionHistory(sessionId);
            return ApiResponse.success(messages);
        } catch (Exception e) {
            log.error("获取会话历史失败", e);
            return ApiResponse.error("获取会话历史失败: " + e.getMessage());
        }
    }

    /**
     * 删除会话
     * 
     * @param sessionId 会话ID
     * @return 操作结果
     */
    @DeleteMapping("/session/{sessionId}")
    public ApiResponse<Void> deleteSession(@PathVariable String sessionId) {
        log.info("删除会话，ID: {}", sessionId);
        
        try {
            chatService.deleteSession(sessionId);
            return ApiResponse.success();
        } catch (Exception e) {
            log.error("删除会话失败", e);
            return ApiResponse.error("删除会话失败: " + e.getMessage());
        }
    }

    /**
     * 发送消息
     * 核心RAG接口：
     * 1. 检索相关文档
     * 2. 构建上下文调用LLM
     * 3. 返回回答和引用的原文件链接
     * 
     * @param request 请求体
     * @return 回答消息和会话ID
     */
    @PostMapping("/send")
    public ApiResponse<Map<String, Object>> sendMessage(@RequestBody Map<String, String> request) {
        String sessionId = request.get("sessionId");
        String message = request.get("message");
        
        log.info("发送消息，会话ID: {}, 消息: {}", sessionId, 
            message != null && message.length() > 50 ? message.substring(0, 50) + "..." : message);
        
        if (message == null || message.trim().isEmpty()) {
            return ApiResponse.error("消息不能为空");
        }
        
        try {
            ChatMessageDTO responseMessage = chatService.sendMessage(sessionId, message.trim());
            
            Map<String, Object> result = new HashMap<>();
            result.put("sessionId", sessionId != null ? sessionId : responseMessage.getId());
            result.put("message", responseMessage);
            
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("发送消息失败", e);
            return ApiResponse.error("发送消息失败: " + e.getMessage());
        }
    }
}
