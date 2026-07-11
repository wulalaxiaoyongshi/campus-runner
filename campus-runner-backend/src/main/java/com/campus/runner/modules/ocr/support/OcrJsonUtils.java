package com.campus.runner.modules.ocr.support;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;

import java.util.List;

/**
 * OCR JSON 工具类。
 *
 * 说明：
 * 1. OCR 模块里有多个 JSON 字段：
 *    quality_issues_json、risk_labels_json、provider_raw_response、corrected_fields_json。
 * 2. 第一版实体里用 String 承接 MySQL JSON 字段，避免额外配置 TypeHandler。
 * 3. ServiceImpl 需要把 List/Map 转 JSON 字符串时，统一走这里。
 */
public final class OcrJsonUtils {

    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private OcrJsonUtils() {
    }

    /**
     * 对象转 JSON 字符串。
     */
    public static String toJson(Object value) {
        if (value == null) {
            return null;
        }

        try {
            return OBJECT_MAPPER.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "OCR JSON序列化失败"
            );
        }
    }

    /**
     * JSON 字符串转对象。
     */
    public static <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.isBlank()) {
            return null;
        }

        try {
            return OBJECT_MAPPER.readValue(json, clazz);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "OCR JSON反序列化失败"
            );
        }
    }

    /**
     * JSON 字符串转 List。
     */
    public static <T> List<T> fromJsonList(String json, TypeReference<List<T>> typeReference) {
        if (json == null || json.isBlank()) {
            return List.of();
        }

        try {
            return OBJECT_MAPPER.readValue(json, typeReference);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "OCR JSON列表反序列化失败"
            );
        }
    }
}