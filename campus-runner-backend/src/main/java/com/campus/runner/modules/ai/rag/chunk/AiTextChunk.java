package com.campus.runner.modules.ai.rag.chunk;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * P12 文本切片结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiTextChunk {

    /**
     * 切片序号，从 1 开始。
     */
    private Integer chunkNo;

    /**
     * 切片内容。
     */
    private String content;

    /**
     * 粗略 token 数。
     */
    private Integer tokenCount;

    /**
     * 起始字符位置。
     */
    private Integer startOffset;

    /**
     * 结束字符位置。
     */
    private Integer endOffset;
}