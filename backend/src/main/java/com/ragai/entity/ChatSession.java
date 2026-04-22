package com.ragai.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 聊天会话实体类
 * 
 * 存储多轮对话的会话信息
 * 每个会话包含多条消息
 */
@Data
@Entity
@Table(name = "chat_sessions", indexes = {
    @Index(name = "idx_created_at", columnList = "created_at DESC")
})
public class ChatSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    /**
     * 会话标题
     * 通常是第一条用户消息的摘要
     */
    @Column(name = "title", length = 500)
    private String title;

    /**
     * 最后一条消息内容（用于列表展示）
     */
    @Column(name = "last_message", length = 1000)
    private String lastMessage;

    /**
     * 最后一条消息时间
     */
    @Column(name = "last_message_time")
    private LocalDateTime lastMessageTime;

    /**
     * 会话中的消息列表
     */
    @OneToMany(mappedBy = "session", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC")
    private List<ChatMessage> messages = new ArrayList<>();

    /**
     * 创建时间
     */
    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
