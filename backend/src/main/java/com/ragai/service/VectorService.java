package com.ragai.service;

import com.ragai.config.MilvusConfig;
import io.milvus.client.MilvusServiceClient;
import io.milvus.common.clientenum.ConsistencyLevelEnum;
import io.milvus.grpc.DataType;
import io.milvus.grpc.MutationResult;
import io.milvus.grpc.SearchResults;
import io.milvus.param.*;
import io.milvus.param.collection.*;
import io.milvus.param.dml.InsertParam;
import io.milvus.param.dml.SearchParam;
import io.milvus.param.index.CreateIndexParam;
import io.milvus.response.SearchResultsWrapper;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.ollama.OllamaEmbeddingModel;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 向量存储服务
 * 
 * 负责向量的存储和检索
 * 使用Milvus向量数据库存储文档的向量表示
 */
@Slf4j
@Service
public class VectorService {

    private final MilvusServiceClient milvusClient;
    private final MilvusConfig milvusConfig;
    private final OllamaEmbeddingModel embeddingModel;

    // 字段名称常量
    public static final String FIELD_ID = "id";
    public static final String FIELD_DOCUMENT_ID = "document_id";
    public static final String FIELD_CHUNK_INDEX = "chunk_index";
    public static final String FIELD_CONTENT = "content";
    public static final String FIELD_VECTOR = "vector";

    public VectorService(MilvusServiceClient milvusClient, 
                         MilvusConfig milvusConfig,
                         OllamaEmbeddingModel embeddingModel) {
        this.milvusClient = milvusClient;
        this.milvusConfig = milvusConfig;
        this.embeddingModel = embeddingModel;
    }

    /**
     * 初始化Milvus集合
     * 如果集合不存在则创建
     */
    @PostConstruct
    public void initCollection() {
        String collectionName = milvusConfig.getCollectionName();
        
        try {
            // 检查集合是否存在
            R<Boolean> hasCollection = milvusClient.hasCollection(
                HasCollectionParam.newBuilder()
                    .withCollectionName(collectionName)
                    .build()
            );
            
            if (Boolean.FALSE.equals(hasCollection.getData())) {
                // 创建集合
                log.info("创建Milvus集合: {}", collectionName);
                
                FieldType idField = FieldType.newBuilder()
                    .withName(FIELD_ID)
                    .withDataType(DataType.Int64)
                    .withPrimaryKey(true)
                    .withAutoID(true)
                    .build();
                
                FieldType documentIdField = FieldType.newBuilder()
                    .withName(FIELD_DOCUMENT_ID)
                    .withDataType(DataType.Int64)
                    .build();
                
                FieldType chunkIndexField = FieldType.newBuilder()
                    .withName(FIELD_CHUNK_INDEX)
                    .withDataType(DataType.Int32)
                    .build();
                
                FieldType contentField = FieldType.newBuilder()
                    .withName(FIELD_CONTENT)
                    .withDataType(DataType.VarChar)
                    .withMaxLength(4096)
                    .build();
                
                FieldType vectorField = FieldType.newBuilder()
                    .withName(FIELD_VECTOR)
                    .withDataType(DataType.FloatVector)
                    .withDimension(milvusConfig.getVectorDimension())
                    .build();
                
                CreateCollectionParam createCollectionParam = CreateCollectionParam.newBuilder()
                    .withCollectionName(collectionName)
                    .withDescription("Document vector collection for RAG")
                    .withShardsNum(2)
                    .addFieldType(idField)
                    .addFieldType(documentIdField)
                    .addFieldType(chunkIndexField)
                    .addFieldType(contentField)
                    .addFieldType(vectorField)
                    .build();
                
                milvusClient.createCollection(createCollectionParam);
                
                // 创建索引
                log.info("为集合创建索引: {}", collectionName);
                milvusClient.createIndex(
                    CreateIndexParam.newBuilder()
                        .withCollectionName(collectionName)
                        .withFieldName(FIELD_VECTOR)
                        .withIndexType(IndexType.IVF_FLAT)
                        .withMetricType(MetricType.COSINE)
                        .withExtraParam("{\"nlist\":1024}")
                        .withSyncMode(Boolean.TRUE)
                        .build()
                );
                
                // 加载集合到内存
                milvusClient.loadCollection(
                    LoadCollectionParam.newBuilder()
                        .withCollectionName(collectionName)
                        .build()
                );
                
                log.info("Milvus集合初始化完成: {}", collectionName);
            } else {
                // 集合已存在，尝试加载到内存（如果已加载则忽略）
                try {
                    milvusClient.loadCollection(
                        LoadCollectionParam.newBuilder()
                            .withCollectionName(collectionName)
                            .build()
                    );
                } catch (Exception e) {
                    // 忽略已加载的错误
                    log.debug("集合可能已加载: {}", e.getMessage());
                }
                
                log.info("Milvus集合已存在: {}", collectionName);
            }
        } catch (Exception e) {
            log.error("初始化Milvus集合失败", e);
            throw new RuntimeException("初始化Milvus集合失败", e);
        }
    }

    /**
     * 将文本转换为向量
     * OllamaEmbeddingModel.embed 返回 float[]，需要转换为 List<Double>
     * 注意：Java的Arrays.stream不支持float[]，需要手动转换
     */
    public List<Double> embed(String text) {
        float[] floatArray = embeddingModel.embed(text);
        List<Double> doubleList = new ArrayList<>(floatArray.length);
        for (float f : floatArray) {
            doubleList.add((double) f);
        }
        return doubleList;
    }

    /**
     * 批量将文本转换为向量
     * OllamaEmbeddingModel.embed 返回 List<float[]>，需要转换为 List<List<Double>>
     */
    public List<List<Double>> embedBatch(List<String> texts) {
        List<float[]> floatArrayList = embeddingModel.embed(texts);
        List<List<Double>> result = new ArrayList<>(floatArrayList.size());
        for (float[] floatArray : floatArrayList) {
            List<Double> doubleList = new ArrayList<>(floatArray.length);
            for (float f : floatArray) {
                doubleList.add((double) f);
            }
            result.add(doubleList);
        }
        return result;
    }

    /**
     * 存储文档向量
     * 
     * @param documentId 文档ID（MySQL中的ID）
     * @param chunks 文本块列表
     */
    public void storeDocumentVectors(Long documentId, List<String> chunks) {
        if (chunks == null || chunks.isEmpty()) {
            log.warn("没有文本块需要存储");
            return;
        }
        
        String collectionName = milvusConfig.getCollectionName();
        
        try {
            // 生成向量
            List<List<Double>> vectors = embedBatch(chunks);
            
            // 准备插入数据
            List<Long> documentIds = new ArrayList<>();
            List<Integer> chunkIndices = new ArrayList<>();
            List<String> contents = new ArrayList<>();
            List<List<Float>> floatVectors = new ArrayList<>();
            
            for (int i = 0; i < chunks.size(); i++) {
                documentIds.add(documentId);
                chunkIndices.add(i);
                contents.add(chunks.get(i));
                
                // 转换Double为Float
                List<Float> floatVector = new ArrayList<>();
                for (Double d : vectors.get(i)) {
                    floatVector.add(d.floatValue());
                }
                floatVectors.add(floatVector);
            }
            
            List<InsertParam.Field> fields = new ArrayList<>();
            fields.add(new InsertParam.Field(FIELD_DOCUMENT_ID, documentIds));
            fields.add(new InsertParam.Field(FIELD_CHUNK_INDEX, chunkIndices));
            fields.add(new InsertParam.Field(FIELD_CONTENT, contents));
            fields.add(new InsertParam.Field(FIELD_VECTOR, floatVectors));
            
            InsertParam insertParam = InsertParam.newBuilder()
                .withCollectionName(collectionName)
                .withFields(fields)
                .build();
            
            R<MutationResult> insertResult = milvusClient.insert(insertParam);
            
            if (insertResult.getStatus() != R.Status.Success.getCode()) {
                log.error("插入向量失败: {}", insertResult.getMessage());
                throw new RuntimeException("插入向量失败: " + insertResult.getMessage());
            }
            
            log.info("成功存储文档向量，文档ID: {}, 块数: {}", documentId, chunks.size());
            
        } catch (Exception e) {
            log.error("存储文档向量失败，文档ID: {}", documentId, e);
            throw new RuntimeException("存储文档向量失败", e);
        }
    }

    /**
     * 搜索相似向量
     * 
     * @param queryText 查询文本
     * @param topK 返回最相似的K个结果
     * @return 搜索结果列表
     */
    public List<SearchResult> searchSimilar(String queryText, int topK) {
        String collectionName = milvusConfig.getCollectionName();
        
        try {
            // 生成查询向量
            List<Double> queryVector = embed(queryText);
            
            // 转换为Float列表
            List<Float> floatVector = new ArrayList<>();
            for (Double d : queryVector) {
                floatVector.add(d.floatValue());
            }
            
            // 搜索
            List<String> outFields = Arrays.asList(FIELD_ID, FIELD_DOCUMENT_ID, FIELD_CHUNK_INDEX, FIELD_CONTENT);
            SearchParam searchParam = SearchParam.newBuilder()
                .withCollectionName(collectionName)
                .withConsistencyLevel(ConsistencyLevelEnum.BOUNDED)
                .withMetricType(MetricType.COSINE)
                .withOutFields(outFields)
                .withTopK(topK)
                .withVectors(Collections.singletonList(floatVector))
                .withVectorFieldName(FIELD_VECTOR)
                .withParams("{\"nprobe\":16}")
                .build();
            
            R<SearchResults> searchResult = milvusClient.search(searchParam);
            
            if (searchResult.getStatus() != R.Status.Success.getCode()) {
                log.error("搜索向量失败: {}", searchResult.getMessage());
                throw new RuntimeException("搜索向量失败: " + searchResult.getMessage());
            }
            
            // 解析结果
            SearchResultsWrapper wrapper = new SearchResultsWrapper(searchResult.getData().getResults());
            List<SearchResultsWrapper.IDScore> scores = wrapper.getIDScore(0);
            
            List<SearchResult> results = new ArrayList<>();
            for (int i = 0; i < scores.size(); i++) {
                SearchResultsWrapper.IDScore score = scores.get(i);
                
                // 获取输出字段
                Map<String, Object> fieldData = new HashMap<>();
                for (String fieldName : new String[]{FIELD_DOCUMENT_ID, FIELD_CHUNK_INDEX, FIELD_CONTENT}) {
                    fieldData.put(fieldName, wrapper.getFieldData(fieldName, 0).get(i));
                }
                
                SearchResult result = new SearchResult();
                result.setScore(score.getScore());
                result.setDocumentId(((Number) fieldData.get(FIELD_DOCUMENT_ID)).longValue());
                result.setChunkIndex(((Number) fieldData.get(FIELD_CHUNK_INDEX)).intValue());
                result.setContent((String) fieldData.get(FIELD_CONTENT));
                
                results.add(result);
            }
            
            log.info("搜索完成，查询: {}, 结果数: {}", queryText.substring(0, Math.min(50, queryText.length())), results.size());
            return results;
            
        } catch (Exception e) {
            log.error("搜索相似向量失败", e);
            throw new RuntimeException("搜索相似向量失败", e);
        }
    }

    /**
     * 删除文档的向量
     */
    public void deleteDocumentVectors(Long documentId) {
        String collectionName = milvusConfig.getCollectionName();
        
        try {
            // 注意：Milvus目前不支持直接按非主键字段删除
            // 这里需要先查询再删除，或者在业务层面处理
            log.info("标记文档向量待删除，文档ID: {}", documentId);
            // 实际项目中可能需要更完善的删除策略
            
        } catch (Exception e) {
            log.error("删除文档向量失败，文档ID: {}", documentId, e);
        }
    }

    /**
     * 搜索结果DTO
     */
    @lombok.Data
    public static class SearchResult {
        /**
         * 相似度分数
         */
        private double score;
        
        /**
         * 文档ID
         */
        private long documentId;
        
        /**
         * 块索引
         */
        private int chunkIndex;
        
        /**
         * 文本内容
         */
        private String content;
    }
}
