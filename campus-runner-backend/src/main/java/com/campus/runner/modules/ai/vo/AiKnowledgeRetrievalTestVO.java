package com.campus.runner.modules.ai.vo;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * P12 知识库召回测试结果 VO。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiKnowledgeRetrievalTestVO {

    private String retrievalNo;

    private String requestId;

    private String scene;

    private String queryTextMasked;

    private Integer topK;

    private BigDecimal minScore;

    private String filtersJson;

    private Integer hitCount;

    private Long durationMs;

    private String traceId;

    private List<HitItem> hits;

    private LocalDateTime createTime;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class HitItem {

        private Long chunkId;

        private Long documentId;

        private String documentNo;

        private String documentTitle;

        private Long versionId;

        private Integer chunkNo;

        private String chunkContent;

        /**
         * 相似度分数。
         */
        private BigDecimal score;

        private String metadataJson;

        private String vectorPointId;
    }
}