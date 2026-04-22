package com.ragai.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 聊天会话DTO
 * 
 * 用于API返回的会话列表信息
 */
@Data
public class ChatSessionDTO {

    /**
     * 会话ID
     */
    private String id;

    /**
     * 会话标题
     */
    private String title;

    /**
     * 最后一条消息
     */
    private String lastMessage;

    /**
     * 最后消息时间
     */
    private LocalDateTime lastTime;
}
