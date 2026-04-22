package com.ragai.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 聊天消息实体类
 * 
 * 存储会话中的每条消息
 * 包括用户消息和助手回复
 */
@Data
@Entity
@Table(name = "chat_messages", indexes = {
    @Index(name = "idx_session_id", columnList = "session_id"),
    @Index(name = "idx_created_at", columnList = "created_at ASC")
})
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    /**
     * 所属会话
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "session_id", nullable = false)
    private ChatSession session;

    /**
     * 消息角色
     * user: 用户消息
     * assistant: 助手回复
     * system: 系统消息
     */
    @Column(name = "role", nullable = false, length = 50)
    private String role;

    /**
     * 消息内容
     */
    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    /**
     * 引用的文档信息（JSON格式）
     * 存储助手回复时引用的文档列表
     * 包含文件名、路径、分数等信息
     */
    @Column(name = "references", columnDefinition = "TEXT")
    private String references;

    /**
     * 创建时间
     */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 消息角色枚举
     */
    public enum MessageRole {
        USER("user"),
        ASSISTANT("assistant"),
        SYSTEM("system");

        private final String value;

        MessageRole(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }
}
