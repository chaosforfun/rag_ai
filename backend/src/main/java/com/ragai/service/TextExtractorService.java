package com.ragai.service;

import lombok.extern.slf4j.Slf4j;
import org.apache.tika.Tika;
import org.apache.tika.exception.TikaException;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 文本提取服务
 * 
 * 支持从多种格式的文档中提取文本内容
 * 包括：
 * - Markdown文件
 * - Office文档（doc, docx, ppt, pptx, xls, xlsx, pdf）
 * - 图片（需要OCR，这里暂不实现复杂OCR）
 * - 网页链接
 */
@Slf4j
@Service
public class TextExtractorService {

    private final Tika tika = new Tika();

    /**
     * 从文件提取文本
     * 
     * 使用Apache Tika自动检测文件类型并提取文本
     */
    public String extractFromFile(Path filePath) {
        try (InputStream inputStream = Files.newInputStream(filePath)) {
            String text = tika.parseToString(inputStream);
            // 清理多余的空白字符
            text = cleanText(text);
            log.info("从文件提取文本成功，字符数: {}", text.length());
            return text;
        } catch (IOException | TikaException e) {
            log.error("从文件提取文本失败: {}", filePath, e);
            throw new RuntimeException("提取文本失败", e);
        }
    }

    /**
     * 从URL提取网页内容
     * 
     * 使用Jsoup抓取网页并提取文本内容
     */
    public String extractFromUrl(String url) {
        try {
            // 连接网页，设置超时和用户代理
            Document doc = Jsoup.connect(url)
                .timeout(30000)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .get();
            
            // 移除脚本和样式标签
            doc.select("script, style, noscript").remove();
            
            // 提取文本
            String text = doc.body().text();
            text = cleanText(text);
            
            log.info("从URL提取文本成功，URL: {}, 字符数: {}", url, text.length());
            return text;
            
        } catch (IOException e) {
            log.error("从URL提取文本失败: {}", url, e);
            throw new RuntimeException("提取网页内容失败", e);
        }
    }

    /**
     * 获取网页标题
     */
    public String getPageTitle(String url) {
        try {
            Document doc = Jsoup.connect(url)
                .timeout(30000)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .get();
            String title = doc.title();
            return title != null && !title.isEmpty() ? title : url;
        } catch (IOException e) {
            log.warn("获取网页标题失败，使用URL作为标题: {}", url);
            return url;
        }
    }

    /**
     * 清理文本
     * 移除多余的空白字符、空行等
     */
    private String cleanText(String text) {
        if (text == null) {
            return "";
        }
        
        // 替换多个空白字符为单个空格
        text = text.replaceAll("[\\s\\u00A0]+", " ");
        // 移除空行
        text = text.replaceAll("(?m)^[ \t]*\r?\n", "");
        // 去除首尾空白
        text = text.trim();
        
        return text;
    }

    /**
     * 将长文本分块
     * 用于向量化处理，避免超出模型最大输入长度
     * 
     * @param text 原始文本
     * @param chunkSize 每块大小（字符数）
     * @param overlap 重叠大小（字符数）
     * @return 分块后的文本列表
     */
    public String[] splitText(String text, int chunkSize, int overlap) {
        if (text == null || text.isEmpty()) {
            return new String[0];
        }
        
        // 如果文本长度小于等于块大小，直接返回
        if (text.length() <= chunkSize) {
            return new String[]{text};
        }
        
        // 计算块数量
        int effectiveChunkSize = chunkSize - overlap;
        int numChunks = (int) Math.ceil((double) (text.length() - chunkSize) / effectiveChunkSize) + 1;
        
        String[] chunks = new String[numChunks];
        for (int i = 0; i < numChunks; i++) {
            int start = i * effectiveChunkSize;
            int end = Math.min(start + chunkSize, text.length());
            chunks[i] = text.substring(start, end);
        }
        
        log.info("文本分块完成，总块数: {}", chunks.length);
        return chunks;
    }

    /**
     * 默认分块方法
     * 使用默认的块大小（1000字符）和重叠（200字符）
     */
    public String[] splitText(String text) {
        // 默认块大小1000字符，重叠200字符
        // 这样可以保留上下文信息，避免分块导致的语义断裂
        return splitText(text, 1000, 200);
    }
}
