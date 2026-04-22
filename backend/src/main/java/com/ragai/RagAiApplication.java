package com.ragai;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * RAG AI 智能问答系统主应用类
 * 
 * 这是一个基于RAG（检索增强生成）技术的智能问答系统，主要功能包括：
 * 1. 文件管理模块：支持上传markdown、office文档、图片、网络链接
 * 2. 问答模块：基于已上传的文档进行多轮智能问答
 * 
 * 技术栈：
 * - 后端：Spring Boot 3.2 + Spring AI
 * - 数据库：MySQL（元数据存储） + Milvus（向量存储）
 * - LLM：兼容Ollama格式的AI接口，支持环境变量配置
 */
@SpringBootApplication
public class RagAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(RagAiApplication.class, args);
    }
}
