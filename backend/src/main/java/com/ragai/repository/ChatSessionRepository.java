package com.ragai.repository;

import com.ragai.entity.ChatSession;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 聊天会话Repository接口
 * 
 * 提供聊天会话实体的数据库操作
 */
@Repository
public interface ChatSessionRepository extends JpaRepository<ChatSession, String> {

    /**
     * 查询所有会话，按最后消息时间降序排列
     */
    List<ChatSession> findAllByOrderByLastMessageTimeDesc();
}
