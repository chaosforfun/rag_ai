package com.ragai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 聊天消息DTO
 * 
 * 用于API返回的消息信息
 */
@Data
public class ChatMessageDTO {

    private String id;

    /**
     * 消息角色
     */
    private String role;

    /**
     * 消息内容
     */
    private String content;

    /**
     * 时间戳
     */
    private LocalDateTime timestamp;

    /**
     * 引用的文档列表
     */
    private List<DocumentReferenceDTO> references;
}
