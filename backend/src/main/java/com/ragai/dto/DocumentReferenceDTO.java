package com.ragai.dto;

import lombok.Data;

/**
 * 文档引用DTO
 * 
 * 用于返回回答中引用的文档信息
 */
@Data
public class DocumentReferenceDTO {

    /**
     * 文档ID
     */
    private Long fileId;

    /**
     * 文档名称
     */
    private String fileName;

    /**
     * 文档路径
     */
    private String filePath;

    /**
     * 文档访问URL
     */
    private String fileUrl;

    /**
     * 页码（对于PDF等多页文档）
     */
    private Integer pageNumber;

    /**
     * 相关片段
     */
    private String snippet;

    /**
     * 相似度分数
     */
    private Double score;
}
