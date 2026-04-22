package com.ragai.repository;

import com.ragai.entity.Document;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 文档Repository接口
 * 
 * 提供文档实体的数据库操作
 */
@Repository
public interface DocumentRepository extends JpaRepository<Document, Long> {

    /**
     * 根据类型分页查询文档
     */
    Page<Document> findByType(String type, Pageable pageable);

    /**
     * 根据状态查询文档
     */
    List<Document> findByStatus(String status);

    /**
     * 根据vectorId查询文档
     */
    Optional<Document> findByVectorId(String vectorId);

    /**
     * 根据多个ID查询文档
     * 用于从Milvus检索后获取完整文档信息
     */
    @Query("SELECT d FROM Document d WHERE d.id IN :ids")
    List<Document> findByIds(@Param("ids") List<Long> ids);

    /**
     * 统计不同状态的文档数量
     */
    long countByStatus(String status);

    /**
     * 统计不同类型的文档数量
     */
    long countByType(String type);
}
