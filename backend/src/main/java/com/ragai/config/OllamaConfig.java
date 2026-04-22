package com.ragai.config;

import lombok.Data;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Ollama AI服务配置类
 * 
 * 配置Ollama API客户端，支持兼容Ollama格式的AI接口
 * 通过环境变量配置API地址和模型参数
 */
@Data
@Configuration
public class OllamaConfig {

    @Value("${ai.ollama.base-url:http://localhost:11434}")
    private String baseUrl;

    @Value("${ai.ollama.model:llama2}")
    private String model;

    @Value("${ai.ollama.embedding-model:nomic-embed-text}")
    private String embeddingModel;

    @Value("${ai.ollama.generation.temperature:0.7}")
    private double temperature;

    @Value("${ai.ollama.generation.max-tokens:2048}")
    private int maxTokens;

    /**
     * 创建Ollama API客户端Bean
     * 用于与Ollama兼容的AI服务进行通信
     */
    @Bean
    public OllamaApi ollamaApi() {
        return new OllamaApi(baseUrl);
    }

    /**
     * 创建Ollama Embedding模型Bean
     * 用于将文本转换为向量表示
     */
    @Bean
    public OllamaEmbeddingModel ollamaEmbeddingModel(OllamaApi ollamaApi) {
        return new OllamaEmbeddingModel(
            ollamaApi,
            OllamaOptions.builder()
                .withModel(embeddingModel)
                .build()
        );
    }
}
