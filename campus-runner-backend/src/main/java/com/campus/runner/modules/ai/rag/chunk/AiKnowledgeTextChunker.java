package com.campus.runner.modules.ai.rag.chunk;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.config.AiProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * P12 知识库文本切片器。
 *
 * 第一版使用字符长度切片。
 *
 * 企业级说明：
 * 1. 真正 token 切片可以后续接 tokenizer。
 * 2. 当前使用 chunkSize + overlap，保证上下文不被切断得太严重。
 * 3. 对客服规则、退款规则、投诉规则这类中文短文，第一版够用。
 */
@Component
@RequiredArgsConstructor
public class AiKnowledgeTextChunker {

    private final AiProperties aiProperties;

    /**
     * 切片。
     */
    public List<AiTextChunk> split(String contentText) {

        String normalized =
                normalizeContent(contentText);

        if (!StringUtils.hasText(normalized)) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_CONTENT_EMPTY
            );
        }

        int maxLength =
                safeInt(
                        aiProperties.getKnowledge()
                                .getMaxDocumentContentLength(),
                        200000
                );

        if (normalized.length() > maxLength) {
            throw new BusinessException(
                    ErrorCodeEnum.AI_KNOWLEDGE_DOCUMENT_INVALID,
                    "知识文档正文长度不能超过 " + maxLength
            );
        }

        int chunkSize =
                safeInt(
                        aiProperties.getKnowledge()
                                .getChunkSize(),
                        800
                );

        int overlap =
                safeInt(
                        aiProperties.getKnowledge()
                                .getChunkOverlap(),
                        120
                );

        int maxChunkSize =
                safeInt(
                        aiProperties.getKnowledge()
                                .getMaxChunkSize(),
                        1200
                );

        if (chunkSize <= 0) {
            chunkSize = 800;
        }

        if (maxChunkSize < chunkSize) {
            maxChunkSize = chunkSize;
        }

        if (overlap < 0) {
            overlap = 0;
        }

        if (overlap >= chunkSize) {
            overlap = chunkSize / 4;
        }

        List<AiTextChunk> chunks =
                new ArrayList<>();

        int start = 0;
        int chunkNo = 1;

        while (start < normalized.length()) {
            int end =
                    Math.min(
                            start + chunkSize,
                            normalized.length()
                    );

            end =
                    adjustEndToSentenceBoundary(
                            normalized,
                            start,
                            end,
                            maxChunkSize
                    );

            String chunkContent =
                    normalized
                            .substring(start, end)
                            .trim();

            if (StringUtils.hasText(chunkContent)) {
                chunks.add(
                        AiTextChunk
                                .builder()
                                .chunkNo(chunkNo++)
                                .content(chunkContent)
                                .tokenCount(
                                        estimateTokenCount(
                                                chunkContent
                                        )
                                )
                                .startOffset(start)
                                .endOffset(end)
                                .build()
                );
            }

            if (end >= normalized.length()) {
                break;
            }

            start =
                    Math.max(
                            0,
                            end - overlap
                    );
        }

        return chunks;
    }

    private String normalizeContent(String contentText) {

        if (!StringUtils.hasText(contentText)) {
            return null;
        }

        return contentText
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replaceAll("[ \\t]+", " ")
                .replaceAll("\\n{3,}", "\n\n")
                .trim();
    }

    /**
     * 尽量在句号、问号、换行处断开。
     */
    private int adjustEndToSentenceBoundary(
            String text,
            int start,
            int rawEnd,
            int maxChunkSize) {

        if (rawEnd >= text.length()) {
            return text.length();
        }

        int hardEnd =
                Math.min(
                        start + maxChunkSize,
                        text.length()
                );

        int best = -1;

        for (int i = rawEnd; i > start; i--) {
            char ch =
                    text.charAt(i - 1);

            if (ch == '。'
                    || ch == '！'
                    || ch == '？'
                    || ch == '\n'
                    || ch == '.'
                    || ch == '!'
                    || ch == '?') {
                best = i;
                break;
            }
        }

        if (best > start) {
            return best;
        }

        return Math.min(rawEnd, hardEnd);
    }

    /**
     * 粗略 token 估算：
     * 中文字符大约 0.6 token，英文按字符估算会偏大，但够做后台展示。
     */
    public int estimateTokenCount(String text) {

        if (!StringUtils.hasText(text)) {
            return 0;
        }

        return Math.max(
                1,
                (int) Math.ceil(text.length() * 0.6)
        );
    }

    private int safeInt(
            Integer value,
            int defaultValue) {

        if (value == null || value <= 0) {
            return defaultValue;
        }

        return value;
    }
}