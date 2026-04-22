package com.ragai.dto;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文档DTO
 * 
 * 用于API返回的文档信息
 */
@Data
public class DocumentDTO {

    private Long id;

    /**
     * 文档名称
     */
    private String name;

    /**
     * 文档类型
     */
    private String type;

    /**
     * 文件大小
     */
    private Long size;

    /**
     * 上传时间
     */
    private LocalDateTime uploadTime;

    /**
     * 处理状态
     */
    private String status;

    /**
     * 文件访问URL
     */
    private String url;

    /**
     * 文件存储路径
     */
    private String filePath;
}
