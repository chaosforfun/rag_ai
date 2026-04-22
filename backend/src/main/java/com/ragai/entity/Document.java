package com.ragai.entity;

import jakarta.persistence.*;
import lombok.Data;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 文档实体类
 * 
 * 存储上传的文件和网络链接的元数据信息
 * 支持的文件类型：markdown、office文档、图片、网络链接
 */
@Data
@Entity
@Table(name = "documents", indexes = {
    @Index(name = "idx_status", columnList = "status"),
    @Index(name = "idx_type", columnList = "type"),
    @Index(name = "idx_created_at", columnList = "created_at")
})
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 文档名称
     * 对于文件是文件名，对于URL是网页标题
     */
    @Column(name = "name", nullable = false, length = 500)
    private String name;

    /**
     * 文档类型
     * markdown, office, image, url
     */
    @Column(name = "type", nullable = false, length = 50)
    private String type;

    /**
     * 文件大小（字节）
     * 对于URL类型，此字段为空
     */
    @Column(name = "size")
    private Long size;

    /**
     * 文件存储路径
     * 对于URL类型，存储原始URL
     */
    @Column(name = "file_path", length = 1000)
    private String filePath;

    /**
     * 原始URL（仅URL类型）
     */
    @Column(name = "url", length = 2000)
    private String url;

    /**
     * 文件访问URL
     * 用于前端预览和下载
     */
    @Column(name = "access_url", length = 1000)
    private String accessUrl;

    /**
     * 文档内容（提取的纯文本内容）
     * 用于向量化处理
     */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    /**
     * 处理状态
     * processing: 处理中
     * completed: 已完成
     * failed: 处理失败
     */
    @Column(name = "status", nullable = false, length = 50)
    private String status = "processing";

    /**
     * 处理失败的错误信息
     */
    @Column(name = "error_message", length = 2000)
    private String errorMessage;

    /**
     * 向量存储ID（在Milvus中的ID）
     */
    @Column(name = "vector_id", length = 100)
    private String vectorId;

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

    /**
     * 文档类型枚举
     */
    public enum DocumentType {
        MARKDOWN("markdown"),
        OFFICE("office"),
        IMAGE("image"),
        URL("url");

        private final String value;

        DocumentType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }

    /**
     * 处理状态枚举
     */
    public enum ProcessingStatus {
        PROCESSING("processing"),
        COMPLETED("completed"),
        FAILED("failed");

        private final String value;

        ProcessingStatus(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }
    }
}
