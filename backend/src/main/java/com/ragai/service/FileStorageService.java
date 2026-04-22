package com.ragai.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * 文件存储服务
 * 
 * 负责文件的本地存储和访问
 * 按日期分目录存储文件，避免单目录文件过多
 */
@Slf4j
@Service
public class FileStorageService {

    @Value("${spring.file.upload.path:./uploads}")
    private String uploadPath;

    /**
     * 初始化存储目录
     */
    public void init() {
        try {
            Path path = Paths.get(uploadPath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
                log.info("文件存储目录已创建: {}", uploadPath);
            }
        } catch (IOException e) {
            log.error("创建文件存储目录失败: {}", uploadPath, e);
            throw new RuntimeException("无法创建文件存储目录", e);
        }
    }

    /**
     * 存储文件
     * 
     * @param file 上传的文件
     * @return 文件存储路径
     */
    public String storeFile(MultipartFile file) {
        // 初始化目录
        init();
        
        // 按日期创建子目录
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM/dd"));
        Path targetDir = Paths.get(uploadPath, datePath);
        
        try {
            // 创建目录
            if (!Files.exists(targetDir)) {
                Files.createDirectories(targetDir);
            }
            
            // 生成唯一文件名（UUID + 原始扩展名）
            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            String newFileName = UUID.randomUUID().toString() + extension;
            
            // 存储文件
            Path targetPath = targetDir.resolve(newFileName);
            Files.copy(file.getInputStream(), targetPath, StandardCopyOption.REPLACE_EXISTING);
            
            log.info("文件已存储: {}", targetPath.toString());
            
            // 返回相对路径
            return Paths.get(datePath, newFileName).toString();
            
        } catch (IOException e) {
            log.error("存储文件失败", e);
            throw new RuntimeException("存储文件失败", e);
        }
    }

    /**
     * 获取文件绝对路径
     */
    public Path getAbsolutePath(String relativePath) {
        return Paths.get(uploadPath, relativePath);
    }

    /**
     * 删除文件
     */
    public boolean deleteFile(String relativePath) {
        try {
            Path path = getAbsolutePath(relativePath);
            if (Files.exists(path)) {
                Files.delete(path);
                log.info("文件已删除: {}", relativePath);
                return true;
            }
        } catch (IOException e) {
            log.error("删除文件失败: {}", relativePath, e);
        }
        return false;
    }
}
