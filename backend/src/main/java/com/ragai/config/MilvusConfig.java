package com.ragai.config;

import io.milvus.client.MilvusServiceClient;
import io.milvus.param.ConnectParam;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Milvus向量数据库配置类
 * 
 * 配置Milvus客户端连接，用于存储和检索文档向量
 * 支持通过环境变量配置连接参数
 */
@Configuration
public class MilvusConfig {

    @Value("${milvus.host:localhost}")
    private String host;

    @Value("${milvus.port:19530}")
    private int port;

    @Value("${milvus.database:default}")
    private String database;

    @Value("${milvus.vector-dimension:1536}")
    private int vectorDimension;

    @Value("${milvus.collection.name:documents}")
    private String collectionName;

    /**
     * 创建Milvus客户端Bean
     * 客户端使用完毕后会自动关闭连接
     */
    @Bean(destroyMethod = "close")
    public MilvusServiceClient milvusServiceClient() {
        return new MilvusServiceClient(
            ConnectParam.newBuilder()
                .withHost(host)
                .withPort(port)
                .withDatabaseName(database)
                .build()
        );
    }

    // Getter方法供其他组件使用
    public int getVectorDimension() {
        return vectorDimension;
    }

    public String getCollectionName() {
        return collectionName;
    }
}
