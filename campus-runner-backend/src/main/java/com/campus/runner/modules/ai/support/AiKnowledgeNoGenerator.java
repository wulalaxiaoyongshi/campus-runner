package com.campus.runner.modules.ai.support;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * P12 AI 知识库编号生成器。
 *
 * 说明：
 * 1. 当前第一版使用时间戳 + 6位随机数。
 * 2. 企业大规模场景可替换为雪花算法或号段服务。
 */
public final class AiKnowledgeNoGenerator {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");

    private AiKnowledgeNoGenerator() {
    }

    /**
     * 知识文档编号。
     */
    public static String documentNo() {
        return build("KDOC");
    }

    /**
     * 索引任务编号。
     */
    public static String indexJobNo() {
        return build("KIDX");
    }

    /**
     * 召回日志编号。
     */
    public static String retrievalNo() {
        return build("KRET");
    }

    /**
     * Outbox eventKey。
     *
     * 示例：
     * AI_KNOWLEDGE_INDEX:1
     */
    public static String outboxEventKey(
            String bizType,
            Long bizId) {

        return "AI_KNOWLEDGE:"
                + bizType
                + ":"
                + bizId;
    }

    /**
     * Qdrant Vector Point ID。
     *
     * Qdrant 只接受无符号整数或 UUID。这里根据文档、版本和切片编号
     * 生成确定性 UUID，确保同一切片在消息重试时仍然 upsert 到同一个 Point。
     */
    public static String vectorPointId(
            Long documentId,
            Long versionId,
            Integer chunkNo) {

        String businessKey = "knowledge_doc_"
                + documentId
                + "_ver_"
                + versionId
                + "_chunk_"
                + chunkNo;

        return UUID.nameUUIDFromBytes(
                businessKey.getBytes(StandardCharsets.UTF_8)
        ).toString();
    }

    private static String build(String prefix) {
        return prefix
                + LocalDateTime.now().format(FORMATTER)
                + randomSixDigits();
    }

    private static String randomSixDigits() {
        int value =
                ThreadLocalRandom.current()
                        .nextInt(0, 1_000_000);

        return String.format("%06d", value);
    }
}
