package com.campus.runner.modules.ai.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * P11/P12 AI 模块配置。
 *
 * application.yml 放公共配置。
 * application-local.yml 放私有配置，例如 DeepSeek API Key。
 */
@Data
@Component
@ConfigurationProperties(prefix = "campus-runner.ai")
public class AiProperties {

    private Cache cache = new Cache();

    private Rule rule = new Rule();

    private Knowledge knowledge = new Knowledge();

    private Mq mq = new Mq();

    private CustomerService customerService = new CustomerService();

    private ComplaintAnalysis complaintAnalysis = new ComplaintAnalysis();

    private OrderDraft orderDraft = new OrderDraft();

    private Operations operations = new Operations();

    @Data
    public static class Cache {

        /**
         * AI 模型配置缓存时间，单位秒。
         */
        private Long modelConfigTtlSeconds = 1800L;

        /**
         * AI 工具白名单缓存时间，单位秒。
         */
        private Long toolDefinitionTtlSeconds = 1800L;

        /**
         * Prompt 模板缓存时间，单位秒。
         */
        private Long promptTemplateTtlSeconds = 1800L;
    }

    @Data
    public static class Rule {

        /**
         * 后台分页最大 pageSize。
         */
        private Integer maxPageSize = 100;

        /**
         * 允许 AI 自动直接调用的最高工具风险等级。
         */
        private Integer directCallMaxRiskLevel = 1;

        /**
         * 默认模型调用超时时间，单位秒。
         */
        private Integer defaultModelTimeoutSeconds = 30;

        /**
         * 默认工具调用超时时间，单位秒。
         */
        private Integer defaultToolTimeoutSeconds = 10;
    }

    @Data
    public static class Knowledge {

        /**
         * 默认向量集合名称。
         */
        private String defaultVectorCollection = "campus_runner_knowledge";

        /**
         * Embedding 供应商。
         *
         * 你当前使用：
         * ollama
         */
        private String embeddingProvider = "ollama";

        /**
         * 向量数据库供应商。
         *
         * 你当前使用：
         * qdrant
         */
        private String vectorStoreProvider = "qdrant";

        /**
         * 切片大小，按字符粗略切片。
         */
        private Integer chunkSize = 800;

        /**
         * 切片重叠长度。
         */
        private Integer chunkOverlap = 120;

        /**
         * 单个切片最大长度。
         */
        private Integer maxChunkSize = 1200;

        /**
         * 文档最大正文长度。
         */
        private Integer maxDocumentContentLength = 200000;

        /**
         * 默认召回 topK。
         */
        private Integer defaultRetrievalTopK = 5;

        /**
         * 最大召回 topK。
         */
        private Integer maxRetrievalTopK = 20;

        /**
         * 默认最小相似度。
         */
        private BigDecimal defaultMinScore = new BigDecimal("0.35");

        /**
         * 索引任务最大重试次数。
         */
        private Integer indexJobMaxRetryCount = 3;

        private Ollama ollama = new Ollama();

        private Qdrant qdrant = new Qdrant();

        private DeepSeek deepseek = new DeepSeek();
    }

    /**
     * Ollama Embedding 配置。
     *
     * 当前用于 P12 RAG：
     * bge-m3 -> 1024维向量。
     */
    @Data
    public static class Ollama {

        /**
         * Ollama 服务地址。
         *
         * 如果 Spring Boot 运行在 Ubuntu 主机：
         * http://127.0.0.1:11434
         *
         * 如果 Spring Boot 运行在 Docker 容器，并和 Ollama 在同一个 docker network：
         * http://campus-ollama:11434
         */
        private String baseUrl = "http://127.0.0.1:11434";

        /**
         * Ollama embedding 接口路径。
         */
        private String embedPath = "/api/embed";

        /**
         * Embedding 模型。
         */
        private String embeddingModel = "bge-m3";

        /**
         * bge-m3 向量维度一般是 1024。
         *
         * 这个值必须和 Qdrant vectorSize 保持一致。
         */
        private Integer embeddingVectorSize = 1024;

        /**
         * 超时时间，单位秒。
         *
         * 第一次调用模型可能慢一些，所以默认给 120 秒。
         */
        private Integer timeoutSeconds = 120;
    }

    /**
     * Qdrant 向量库配置。
     */
    @Data
    public static class Qdrant {

        private Boolean enabled = true;

        /**
         * Qdrant REST endpoint。
         *
         * 如果 Spring Boot 运行在 Ubuntu 主机：
         * http://127.0.0.1:6333
         *
         * 如果 Spring Boot 运行在 Docker 容器，并和 Qdrant 在同一个 docker network：
         * http://campus-qdrant:6333
         */
        private String endpoint = "http://127.0.0.1:6333";

        /**
         * 本地 Docker Qdrant 一般不需要 API Key。
         * Qdrant Cloud 才需要。
         */
        private String apiKey;

        /**
         * 生产环境建议使用环境变量名。
         */
        private String apiKeyRef = "QDRANT_API_KEY";

        /**
         * Collection 名称。
         */
        private String collection = "campus_runner_knowledge";

        /**
         * bge-m3 对应 1024。
         */
        private Integer vectorSize = 1024;

        /**
         * 距离算法。
         */
        private String distance = "Cosine";

        private Integer timeoutSeconds = 30;
    }

    /**
     * DeepSeek Chat 配置。
     *
     * DeepSeek 不负责 P12 Embedding。
     * DeepSeek 后面负责 P13 AI客服、P14投诉助手、P15自然语言下单的回答生成。
     */
    @Data
    public static class DeepSeek {

        private String baseUrl = "https://api.deepseek.com";

        /**
         * 本地开发可放 application-local.yml。
         * 生产环境不建议写死。
         */
        private String apiKey;

        /**
         * 生产环境建议使用环境变量名。
         */
        private String apiKeyRef = "DEEPSEEK_API_KEY";

        private String chatPath = "/chat/completions";

        /**
         * 便宜模型，适合开发阶段。
         */
        private String chatModel = "deepseek-v4-flash";

        private Integer timeoutSeconds = 60;
    }

    @Data
    public static class Mq {

        private String knowledgeIndexTopic = "ai_knowledge_index_topic";

        private String knowledgeIndexTag = "AI_KNOWLEDGE_INDEX";

        private String knowledgeIndexConsumerGroup = "ai-knowledge-index-consumer-group";

        private Integer maxPublishRetryCount = 5;
    }

    @Data
    public static class CustomerService {

        private Boolean enabled = true;

        private String modelProfileCode = "customer_service";

        private Integer memoryMessageLimit = 20;

        private Long memoryTtlSeconds = 1800L;

        private Integer ragTopK = 5;

        private BigDecimal ragMinScore = new BigDecimal("0.35");

        private Integer maxToolRounds = 1;

        private Integer maxSuggestedQuestions = 3;

        private Integer chatTimeoutSeconds = 60;

        private Integer streamTimeoutSeconds = 120;

        private Integer sseHeartbeatSeconds = 15;

        private Integer maxFileCount = 4;

        private Integer maxContentLength = 4000;
    }

    @Data
    public static class ComplaintAnalysis {

        private Boolean enabled = true;
        private String modelProfileCode = "complaint_analysis";
        private Integer timeoutSeconds = 60;
        private Integer maxInputLength = 4000;
        private Integer maxEvidenceFiles = 9;
        private Integer maxChatMessages = 50;
        private Integer maxTimelineItems = 100;
        private Integer maxKeyIssues = 20;
        private Integer maxMissingEvidence = 20;
        private Integer maxRiskSignals = 20;
        private Integer maxRecommendedActions = 10;
        private Integer ragTopK = 5;
        private BigDecimal ragMinScore = new BigDecimal("0.35");
        private Integer processingTimeoutSeconds = 180;
        private String disclaimer = "AI 分析仅供辅助，不代表最终处理结论。";
    }

    @Data
    public static class OrderDraft {
        private Boolean enabled = true;
        private String modelProfileCode = "order_draft";
        private String promptScene = "ORDER_DRAFT";
        private Integer draftExpireMinutes = 30;
        private Integer maxClarificationRounds = 10;
        private Integer maxCandidates = 5;
        private Integer maxTextLength = 2000;
        private Integer maxAnswerLength = 1000;
        private Integer minDeliveryLeadMinutes = 10;
        private Integer maxReservationDays = 7;
    }

    @Data
    public static class Operations {
        private Boolean enabled = true;
        private String modelProfileCode = "ops_assistant";
        private Integer defaultTimeRangeDays = 7;
        private Integer maxTimeRangeDays = 90;
        private Integer maxQuestionLength = 2000;
        private Integer maxMetricsPerQuery = 5;
        private Integer maxDimensionsPerQuery = 3;
        private Integer maxFiltersPerQuery = 10;
        private Integer maxSeriesCount = 20;
        private Integer maxPointsPerSeries = 500;
        private Integer maxToolRounds = 3;
        private Integer planTimeoutSeconds = 30;
        private Integer analysisTimeoutSeconds = 60;
        private Integer streamTimeoutSeconds = 120;
        private Integer sseHeartbeatSeconds = 15;
        private Integer maxConcurrentStreamsPerAdmin = 2;
        private Integer maxExportRows = 100000;
        private Integer exportFileExpireDays = 7;
        private Integer resultPreviewLength = 200;
        private Integer maxFeedbackCommentLength = 1000;
    }
}
