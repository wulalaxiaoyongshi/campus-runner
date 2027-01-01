package com.campus.runner.modules.ai.operations.stream.model;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 解析 DeepSeek / OpenAI 兼容的 SSE data 行。
 */
@Component
@RequiredArgsConstructor
public class DeepSeekStreamProtocolDecoder {

    private final ObjectMapper objectMapper;

    /**
     * 解析模型返回的一行 SSE 数据。
     */
    public DecodedLine decode(String rawLine) {
        if (!StringUtils.hasText(rawLine)) {
            return DecodedLine.ignore();
        }

        String line = rawLine.trim();

        /*
         * DeepSeek SSE 数据一般以 data: 开头。
         */
        if (line.startsWith("data:")) {
            line = line.substring(5).trim();
        }

        if (!StringUtils.hasText(line)) {
            return DecodedLine.ignore();
        }

        /*
         * [DONE] 表示模型流式响应已经结束。
         *
         * 注意：
         * 这里使用 endOfStream()，不能使用 done()。
         * 因为 record 已经自动生成 boolean done() 访问器。
         */
        if ("[DONE]".equals(line)) {
            return DecodedLine.endOfStream();
        }

        try {
            JsonNode root = objectMapper.readTree(line);

            JsonNode choice = root
                    .path("choices")
                    .path(0);

            String text = nullableText(
                    choice.path("delta")
                            .path("content")
            );

            String finishReason = nullableText(
                    choice.path("finish_reason")
            );

            JsonNode usage = root.path("usage");

            Integer promptTokens = nullableInt(
                    usage.path("prompt_tokens")
            );

            Integer completionTokens = nullableInt(
                    usage.path("completion_tokens")
            );

            return DecodedLine.chunk(
                    new DeepSeekStreamChunk(
                            text,
                            finishReason,
                            promptTokens,
                            completionTokens
                    )
            );
        } catch (Exception exception) {
            throw new IllegalArgumentException(
                    "模型流式响应格式不合法",
                    exception
            );
        }
    }

    /**
     * JSON节点转可空字符串。
     */
    private String nullableText(JsonNode node) {
        if (node == null
                || node.isMissingNode()
                || node.isNull()) {
            return null;
        }

        String value = node.asText();

        return StringUtils.hasText(value)
                ? value
                : null;
    }

    /**
     * JSON节点转可空整数。
     */
    private Integer nullableInt(JsonNode node) {
        if (node == null
                || node.isMissingNode()
                || node.isNull()
                || !node.canConvertToInt()) {
            return null;
        }

        return node.asInt();
    }

    /**
     * 一行模型流式响应的解析结果。
     *
     * ignored：
     * 当前行为空行或无需处理。
     *
     * done：
     * 当前行是 [DONE]，模型响应结束。
     *
     * chunk：
     * 当前行包含正常的模型增量内容。
     */
    public record DecodedLine(
            boolean ignored,
            boolean done,
            DeepSeekStreamChunk chunk
    ) {

        /**
         * 返回一个忽略结果。
         */
        public static DecodedLine ignore() {
            return new DecodedLine(
                    true,
                    false,
                    null
            );
        }

        /**
         * 返回一个模型流结束结果。
         *
         * 不能命名为 done()，
         * 否则会与 record 自动生成的 boolean done() 冲突。
         */
        public static DecodedLine endOfStream() {
            return new DecodedLine(
                    false,
                    true,
                    null
            );
        }

        /**
         * 返回一个正常模型数据块。
         */
        public static DecodedLine chunk(
                DeepSeekStreamChunk chunk
        ) {
            return new DecodedLine(
                    false,
                    false,
                    chunk
            );
        }
    }
}