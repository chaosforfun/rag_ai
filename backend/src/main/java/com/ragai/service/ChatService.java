package com.ragai.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.ragai.config.OllamaConfig;
import com.ragai.dto.ChatMessageDTO;
import com.ragai.dto.ChatSessionDTO;
import com.ragai.dto.DocumentReferenceDTO;
import com.ragai.entity.ChatMessage;
import com.ragai.entity.ChatSession;
import com.ragai.entity.Document;
import com.ragai.repository.ChatMessageRepository;
import com.ragai.repository.ChatSessionRepository;
import com.ragai.service.VectorService.SearchResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 聊天服务
 * 
 * 负责多轮对话、RAG检索和回答生成
 * 支持基于已上传文档的智能问答
 */
@Slf4j
@Service
public class ChatService {

    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final DocumentService documentService;
    private final VectorService vectorService;
    private final OllamaConfig ollamaConfig;
    private final OllamaApi ollamaApi;
    private final ObjectMapper objectMapper;

    public ChatService(ChatSessionRepository sessionRepository,
                      ChatMessageRepository messageRepository,
                      DocumentService documentService,
                      VectorService vectorService,
                      OllamaConfig ollamaConfig,
                      OllamaApi ollamaApi,
                      ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.messageRepository = messageRepository;
        this.documentService = documentService;
        this.vectorService = vectorService;
        this.ollamaConfig = ollamaConfig;
        this.ollamaApi = ollamaApi;
        this.objectMapper = objectMapper;
    }

    /**
     * 创建新会话
     */
    @Transactional
    public ChatSession createSession() {
        ChatSession session = new ChatSession();
        session.setTitle("新对话");
        session.setLastMessageTime(LocalDateTime.now());
        return sessionRepository.save(session);
    }

    /**
     * 获取所有会话列表
     */
    public List<ChatSessionDTO> getSessionList() {
        List<ChatSession> sessions = sessionRepository.findAllByOrderByLastMessageTimeDesc();
        return sessions.stream()
            .map(this::toSessionDTO)
            .collect(Collectors.toList());
    }

    /**
     * 获取会话历史消息
     */
    public List<ChatMessageDTO> getSessionHistory(String sessionId) {
        List<ChatMessage> messages = messageRepository.findBySessionIdOrderByCreatedAtAsc(sessionId);
        return messages.stream()
            .map(this::toMessageDTO)
            .collect(Collectors.toList());
    }

    /**
     * 删除会话
     */
    @Transactional
    public void deleteSession(String sessionId) {
        messageRepository.deleteBySessionId(sessionId);
        sessionRepository.deleteById(sessionId);
        log.info("会话已删除，ID: {}", sessionId);
    }

    /**
     * 发送消息
     * 核心RAG流程：
     * 1. 检索相关文档
     * 2. 构建上下文
     * 3. 调用LLM生成回答
     * 4. 存储消息和引用
     */
    @Transactional
    public ChatMessageDTO sendMessage(String sessionId, String userMessage) {
        log.info("发送消息，会话ID: {}, 消息: {}", sessionId, userMessage.substring(0, Math.min(50, userMessage.length())));
        
        // 获取或创建会话
        ChatSession session;
        if (sessionId == null || sessionId.isEmpty()) {
            session = createSession();
            sessionId = session.getId();
        } else {
            Optional<ChatSession> optionalSession = sessionRepository.findById(sessionId);
            if (optionalSession.isEmpty()) {
                session = createSession();
                sessionId = session.getId();
            } else {
                session = optionalSession.get();
            }
        }
        
        // 存储用户消息
        ChatMessage userChatMessage = new ChatMessage();
        userChatMessage.setSession(session);
        userChatMessage.setRole(ChatMessage.MessageRole.USER.getValue());
        userChatMessage.setContent(userMessage);
        userChatMessage = messageRepository.save(userChatMessage);
        
        // 更新会话标题（如果是第一条消息）
        if (session.getMessages().size() <= 1) {
            String title = userMessage.length() > 50 ? userMessage.substring(0, 50) + "..." : userMessage;
            session.setTitle(title);
        }
        
        // RAG检索相关文档
        List<DocumentReferenceDTO> references = retrieveRelevantDocuments(userMessage);
        
        // 构建提示词并调用LLM
        String assistantContent = generateAnswer(userMessage, session, references);
        
        // 存储助手消息
        ChatMessage assistantMessage = new ChatMessage();
        assistantMessage.setSession(session);
        assistantMessage.setRole(ChatMessage.MessageRole.ASSISTANT.getValue());
        assistantMessage.setContent(assistantContent);
        
        // 存储引用文档信息（JSON格式）
        if (!references.isEmpty()) {
            try {
                assistantMessage.setReferences(objectMapper.writeValueAsString(references));
            } catch (JsonProcessingException e) {
                log.warn("序列化引用文档失败", e);
            }
        }
        
        assistantMessage = messageRepository.save(assistantMessage);
        
        // 更新会话的最后消息
        session.setLastMessage(assistantContent.length() > 100 ? 
            assistantContent.substring(0, 100) + "..." : assistantContent);
        session.setLastMessageTime(LocalDateTime.now());
        sessionRepository.save(session);
        
        log.info("消息处理完成，会话ID: {}", sessionId);
        
        // 返回DTO
        ChatMessageDTO dto = toMessageDTO(assistantMessage);
        dto.setReferences(references);
        return dto;
    }

    /**
     * 检索相关文档
     * 从Milvus中搜索与用户问题相关的文档片段
     */
    private List<DocumentReferenceDTO> retrieveRelevantDocuments(String query) {
        List<DocumentReferenceDTO> references = new ArrayList<>();
        
        try {
            // 搜索相关向量，返回前5个结果
            List<SearchResult> results = vectorService.searchSimilar(query, 5);
            
            // 去重（相同文档只保留一个）
            Set<Long> documentIds = new HashSet<>();
            List<SearchResult> uniqueResults = new ArrayList<>();
            
            for (SearchResult result : results) {
                if (!documentIds.contains(result.getDocumentId())) {
                    documentIds.add(result.getDocumentId());
                    uniqueResults.add(result);
                }
            }
            
            // 构建引用DTO
            for (SearchResult result : uniqueResults) {
                Optional<Document> optionalDoc = documentService.getDocumentEntityById(result.getDocumentId());
                if (optionalDoc.isPresent()) {
                    Document doc = optionalDoc.get();
                    DocumentReferenceDTO ref = new DocumentReferenceDTO();
                    ref.setFileId(doc.getId());
                    ref.setFileName(doc.getName());
                    ref.setFilePath(doc.getFilePath());
                    ref.setFileUrl(doc.getAccessUrl() != null ? doc.getAccessUrl() : doc.getUrl());
                    ref.setSnippet(result.getContent());
                    ref.setScore(result.getScore());
                    
                    references.add(ref);
                }
            }
            
            log.info("检索到相关文档数: {}", references.size());
            
        } catch (Exception e) {
            log.error("检索相关文档失败", e);
        }
        
        return references;
    }

    /**
     * 生成回答
     * 使用检索到的文档作为上下文，调用LLM生成回答
     */
    private String generateAnswer(String userMessage, ChatSession session, 
                                   List<DocumentReferenceDTO> references) {
        try {
            // 构建系统提示词
            StringBuilder systemPrompt = new StringBuilder();
            systemPrompt.append("你是一个智能问答助手，基于提供的文档内容回答用户问题。\n\n");
            
            // 添加文档上下文
            if (!references.isEmpty()) {
                systemPrompt.append("以下是相关文档内容，请基于这些内容回答问题：\n\n");
                for (int i = 0; i < references.size(); i++) {
                    DocumentReferenceDTO ref = references.get(i);
                    systemPrompt.append("【文档").append(i + 1).append("：").append(ref.getFileName()).append("】\n");
                    systemPrompt.append(ref.getSnippet()).append("\n\n");
                }
                systemPrompt.append("请基于以上文档内容回答用户问题。如果文档中没有相关信息，请明确告知用户。");
                systemPrompt.append("回答时请标注引用的文档编号（如[1]）。\n\n");
            } else {
                systemPrompt.append("目前没有可用的文档内容。请告知用户需要先上传相关文档。\n\n");
            }
            
            // 构建历史消息（保留最近的10条消息）
            List<Message> historyMessages = new ArrayList<>();
            List<ChatMessage> history = messageRepository.findBySessionIdOrderByCreatedAtAsc(session.getId());
            
            // 最多保留最近10条消息
            int startIndex = Math.max(0, history.size() - 10);
            for (int i = startIndex; i < history.size() - 1; i++) {
                ChatMessage msg = history.get(i);
                if (ChatMessage.MessageRole.USER.getValue().equals(msg.getRole())) {
                    historyMessages.add(new UserMessage(msg.getContent()));
                } else if (ChatMessage.MessageRole.ASSISTANT.getValue().equals(msg.getRole())) {
                    historyMessages.add(new AssistantMessage(msg.getContent()));
                }
            }
            
            // 构建完整的消息列表
            List<Message> messages = new ArrayList<>();
            messages.add(new SystemMessage(systemPrompt.toString()));
            messages.addAll(historyMessages);
            messages.add(new UserMessage(userMessage));
            
            // 调用Ollama API
            OllamaChatModel chatModel = new OllamaChatModel(
                ollamaApi,
                OllamaOptions.builder()
                    .withModel(ollamaConfig.getModel())
                    .withTemperature((float) ollamaConfig.getTemperature())
                    .withNumPredict(ollamaConfig.getMaxTokens())
                    .build()
            );
            
            ChatResponse response = chatModel.call(new Prompt(messages));
            
            String answer = response.getResult().getOutput().getContent();
            log.info("LLM回答生成完成，长度: {}", answer.length());
            
            return answer;
            
        } catch (Exception e) {
            log.error("生成回答失败", e);
            return "抱歉，生成回答时出现错误：" + e.getMessage();
        }
    }

    /**
     * 转换为会话DTO
     */
    private ChatSessionDTO toSessionDTO(ChatSession session) {
        ChatSessionDTO dto = new ChatSessionDTO();
        dto.setId(session.getId());
        dto.setTitle(session.getTitle());
        dto.setLastMessage(session.getLastMessage());
        dto.setLastTime(session.getLastMessageTime());
        return dto;
    }

    /**
     * 转换为消息DTO
     */
    private ChatMessageDTO toMessageDTO(ChatMessage message) {
        ChatMessageDTO dto = new ChatMessageDTO();
        dto.setId(message.getId());
        dto.setRole(message.getRole());
        dto.setContent(message.getContent());
        dto.setTimestamp(message.getCreatedAt());
        
        // 解析引用文档
        if (message.getReferences() != null && !message.getReferences().isEmpty()) {
            try {
                List<DocumentReferenceDTO> references = objectMapper.readValue(
                    message.getReferences(),
                    new TypeReference<List<DocumentReferenceDTO>>() {}
                );
                dto.setReferences(references);
            } catch (JsonProcessingException e) {
                log.warn("解析引用文档失败", e);
            }
        }
        
        return dto;
    }
}
