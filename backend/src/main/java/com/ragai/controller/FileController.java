package com.ragai.controller;

import com.ragai.dto.ApiResponse;
import com.ragai.dto.DocumentDTO;
import com.ragai.dto.PageResult;
import com.ragai.service.DocumentService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.HashMap;
import java.util.Map;

/**
 * 文件管理控制器
 * 
 * 提供文件上传、查询、删除等API接口
 * 支持markdown、office文档、图片、网络链接
 */
@Slf4j
@RestController
@RequestMapping("/api/files")
public class FileController {

    private final DocumentService documentService;

    public FileController(DocumentService documentService) {
        this.documentService = documentService;
    }

    /**
     * 上传文件
     * 支持markdown、office文档、图片等文件类型
     * 
     * @param file 上传的文件
     * @param type 文件类型（markdown, office, image）
     * @return 文档信息
     */
    @PostMapping("/upload")
    public ApiResponse<DocumentDTO> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "type", defaultValue = "office") String type) {
        
        log.info("收到文件上传请求，文件名: {}, 类型: {}", file.getOriginalFilename(), type);
        
        if (file.isEmpty()) {
            return ApiResponse.error("文件不能为空");
        }
        
        try {
            DocumentDTO document = documentService.uploadFile(file, type);
            return ApiResponse.success(document);
        } catch (Exception e) {
            log.error("文件上传失败", e);
            return ApiResponse.error("文件上传失败: " + e.getMessage());
        }
    }

    /**
     * 上传网络链接
     * 从指定URL提取内容并处理
     * 
     * @param request 请求体，包含url字段
     * @return 文档信息
     */
    @PostMapping("/url")
    public ApiResponse<DocumentDTO> uploadUrl(@RequestBody Map<String, String> request) {
        String url = request.get("url");
        
        log.info("收到URL上传请求: {}", url);
        
        if (url == null || url.trim().isEmpty()) {
            return ApiResponse.error("URL不能为空");
        }
        
        try {
            DocumentDTO document = documentService.uploadUrl(url.trim());
            return ApiResponse.success(document);
        } catch (Exception e) {
            log.error("URL上传失败", e);
            return ApiResponse.error("URL上传失败: " + e.getMessage());
        }
    }

    /**
     * 获取文件列表（分页）
     * 
     * @param page 页码（从1开始）
     * @param size 每页大小
     * @param type 文件类型筛选（可选）
     * @return 分页结果
     */
    @GetMapping
    public ApiResponse<PageResult<DocumentDTO>> getFileList(
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "10") int size,
            @RequestParam(value = "type", required = false) String type) {
        
        log.info("获取文件列表，页码: {}, 每页大小: {}, 类型: {}", page, size, type);
        
        try {
            PageResult<DocumentDTO> result = documentService.getDocumentList(page, size, type);
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("获取文件列表失败", e);
            return ApiResponse.error("获取文件列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取单个文件详情
     * 
     * @param id 文件ID
     * @return 文件信息
     */
    @GetMapping("/{id}")
    public ApiResponse<DocumentDTO> getFile(@PathVariable Long id) {
        log.info("获取文件详情，ID: {}", id);
        
        return documentService.getDocumentById(id)
            .map(ApiResponse::success)
            .orElse(ApiResponse.error(404, "文件不存在"));
    }

    /**
     * 删除文件
     * 同时删除文件、向量和数据库记录
     * 
     * @param id 文件ID
     * @return 操作结果
     */
    @DeleteMapping("/{id}")
    public ApiResponse<Void> deleteFile(@PathVariable Long id) {
        log.info("删除文件，ID: {}", id);
        
        try {
            documentService.deleteDocument(id);
            return ApiResponse.success();
        } catch (Exception e) {
            log.error("删除文件失败", e);
            return ApiResponse.error("删除文件失败: " + e.getMessage());
        }
    }

    /**
     * 重新处理文件
     * 当文件处理失败时，可以重新处理
     * 
     * @param id 文件ID
     * @return 文件信息
     */
    @PostMapping("/{id}/reprocess")
    public ApiResponse<DocumentDTO> reprocessFile(@PathVariable Long id) {
        log.info("重新处理文件，ID: {}", id);
        
        try {
            DocumentDTO document = documentService.reprocessDocument(id);
            return ApiResponse.success(document);
        } catch (Exception e) {
            log.error("重新处理文件失败", e);
            return ApiResponse.error("重新处理文件失败: " + e.getMessage());
        }
    }

    /**
     * 获取统计信息
     * 返回各类型和状态的文件数量
     * 
     * @return 统计数据
     */
    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> getStats() {
        log.info("获取文件统计信息");
        
        Map<String, Object> stats = new HashMap<>();
        
        // 这里可以添加实际的统计逻辑
        // 目前返回空对象，可根据需要扩展
        
        return ApiResponse.success(stats);
    }
}
