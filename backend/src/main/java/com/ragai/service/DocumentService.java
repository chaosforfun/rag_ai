package com.ragai.service;

import com.ragai.dto.DocumentDTO;
import com.ragai.dto.PageResult;
import com.ragai.entity.Document;
import com.ragai.repository.DocumentRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 文档服务
 * 
 * 负责文档的上传、处理、查询和删除
 */
@Slf4j
@Service
public class DocumentService {

    private final DocumentRepository documentRepository;
    private final FileStorageService fileStorageService;
    private final TextExtractorService textExtractorService;
    private final VectorService vectorService;

    public DocumentService(DocumentRepository documentRepository,
                          FileStorageService fileStorageService,
                          TextExtractorService textExtractorService,
                          VectorService vectorService) {
        this.documentRepository = documentRepository;
        this.fileStorageService = fileStorageService;
        this.textExtractorService = textExtractorService;
        this.vectorService = vectorService;
    }

    /**
     * 上传文件
     * 
     * @param file 上传的文件
     * @param type 文件类型
     * @return 文档DTO
     */
    @Transactional
    public DocumentDTO uploadFile(MultipartFile file, String type) {
        log.info("开始上传文件，文件名: {}, 类型: {}", file.getOriginalFilename(), type);
        
        // 存储文件
        String filePath = fileStorageService.storeFile(file);
        
        // 创建文档记录
        Document document = new Document();
        document.setName(file.getOriginalFilename());
        document.setType(type);
        document.setSize(file.getSize());
        document.setFilePath(filePath);
        document.setStatus(Document.ProcessingStatus.PROCESSING.getValue());
        
        document = documentRepository.save(document);
        
        // 异步处理文档（提取文本、向量化）
        processDocumentAsync(document.getId());
        
        return toDTO(document);
    }

    /**
     * 上传网络链接
     * 
     * @param url 网络链接
     * @return 文档DTO
     */
    @Transactional
    public DocumentDTO uploadUrl(String url) {
        log.info("开始上传URL: {}", url);
        
        // 创建文档记录
        Document document = new Document();
        document.setName(textExtractorService.getPageTitle(url));
        document.setType(Document.DocumentType.URL.getValue());
        document.setUrl(url);
        document.setStatus(Document.ProcessingStatus.PROCESSING.getValue());
        
        document = documentRepository.save(document);
        
        // 异步处理文档
        processDocumentAsync(document.getId());
        
        return toDTO(document);
    }

    /**
     * 异步处理文档
     * 提取文本、分块、向量化
     */
    @Async
    @Transactional
    public void processDocumentAsync(Long documentId) {
        log.info("开始处理文档，ID: {}", documentId);
        
        try {
            Optional<Document> optionalDoc = documentRepository.findById(documentId);
            if (optionalDoc.isEmpty()) {
                log.error("文档不存在，ID: {}", documentId);
                return;
            }
            
            Document document = optionalDoc.get();
            String content;
            
            // 提取文本
            if (Document.DocumentType.URL.getValue().equals(document.getType())) {
                content = textExtractorService.extractFromUrl(document.getUrl());
            } else {
                Path filePath = fileStorageService.getAbsolutePath(document.getFilePath());
                content = textExtractorService.extractFromFile(filePath);
            }
            
            // 更新文档内容
            document.setContent(content);
            
            // 分块
            String[] chunks = textExtractorService.splitText(content);
            
            if (chunks.length > 0) {
                // 存储向量
                vectorService.storeDocumentVectors(document.getId(), Arrays.asList(chunks));
                document.setStatus(Document.ProcessingStatus.COMPLETED.getValue());
                log.info("文档处理完成，ID: {}, 块数: {}", documentId, chunks.length);
            } else {
                document.setStatus(Document.ProcessingStatus.FAILED.getValue());
                document.setErrorMessage("无法提取有效文本内容");
                log.warn("文档处理失败，无法提取有效内容，ID: {}", documentId);
            }
            
            documentRepository.save(document);
            
        } catch (Exception e) {
            log.error("处理文档失败，ID: {}", documentId, e);
            
            // 更新状态为失败
            documentRepository.findById(documentId).ifPresent(doc -> {
                doc.setStatus(Document.ProcessingStatus.FAILED.getValue());
                doc.setErrorMessage(e.getMessage());
                documentRepository.save(doc);
            });
        }
    }

    /**
     * 重新处理文档
     */
    @Transactional
    public DocumentDTO reprocessDocument(Long documentId) {
        Optional<Document> optionalDoc = documentRepository.findById(documentId);
        if (optionalDoc.isEmpty()) {
            throw new RuntimeException("文档不存在");
        }
        
        Document document = optionalDoc.get();
        document.setStatus(Document.ProcessingStatus.PROCESSING.getValue());
        document.setErrorMessage(null);
        document = documentRepository.save(document);
        
        processDocumentAsync(documentId);
        
        return toDTO(document);
    }

    /**
     * 获取文档列表（分页）
     */
    public PageResult<DocumentDTO> getDocumentList(int page, int size, String type) {
        Pageable pageable = PageRequest.of(page - 1, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        
        Page<Document> documentPage;
        if (type != null && !type.isEmpty()) {
            documentPage = documentRepository.findByType(type, pageable);
        } else {
            documentPage = documentRepository.findAll(pageable);
        }
        
        List<DocumentDTO> dtos = documentPage.getContent().stream()
            .map(this::toDTO)
            .collect(Collectors.toList());
        
        return new PageResult<>(
            dtos,
            documentPage.getTotalElements(),
            documentPage.getNumber() + 1,
            documentPage.getSize()
        );
    }

    /**
     * 根据ID获取文档
     */
    public Optional<DocumentDTO> getDocumentById(Long id) {
        return documentRepository.findById(id).map(this::toDTO);
    }

    /**
     * 获取完整文档实体
     */
    public Optional<Document> getDocumentEntityById(Long id) {
        return documentRepository.findById(id);
    }

    /**
     * 删除文档
     */
    @Transactional
    public void deleteDocument(Long id) {
        Optional<Document> optionalDoc = documentRepository.findById(id);
        if (optionalDoc.isPresent()) {
            Document document = optionalDoc.get();
            
            // 删除文件
            if (document.getFilePath() != null) {
                fileStorageService.deleteFile(document.getFilePath());
            }
            
            // 删除向量
            vectorService.deleteDocumentVectors(id);
            
            // 删除数据库记录
            documentRepository.deleteById(id);
            
            log.info("文档已删除，ID: {}", id);
        }
    }

    /**
     * 转换为DTO
     */
    private DocumentDTO toDTO(Document document) {
        DocumentDTO dto = new DocumentDTO();
        dto.setId(document.getId());
        dto.setName(document.getName());
        dto.setType(document.getType());
        dto.setSize(document.getSize());
        dto.setUploadTime(document.getCreatedAt());
        dto.setStatus(document.getStatus());
        dto.setUrl(document.getAccessUrl() != null ? document.getAccessUrl() : document.getUrl());
        dto.setFilePath(document.getFilePath());
        return dto;
    }
}
