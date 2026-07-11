package com.campus.runner.modules.ocr.provider;

import lombok.Builder;
import lombok.Data;

/**
 * OCR 识别请求对象。
 *
 * 说明：
 * 1. 这是业务系统传给 OCR Provider 的内部参数。
 * 2. 第一版 Mock Provider 不真正读取图片内容。
 * 3. 后续接腾讯云、阿里云、百度 OCR 时，可以继续复用这个对象。
 */
@Data
@Builder
public class OcrRecognitionRequest {

    /**
     * OCR 类型：
     * STUDENT_CARD / PICKUP_CODE / EXPRESS_WAYBILL / DELIVERY_PROOF / GENERAL_TEXT。
     */
    private String ocrType;

    /**
     * 业务类型：
     * RUNNER_APPLICATION / ORDER_PICKUP / ORDER_DELIVERY / COMPLAINT / OTHER。
     */
    private String businessType;

    /**
     * 业务ID。
     */
    private Long businessId;

    /**
     * 文件ID。
     */
    private Long fileId;

    /**
     * 文件原始名称。
     */
    private String originalName;

    /**
     * 文件扩展名。
     */
    private String fileExt;

    /**
     * 文件 MIME 类型。
     */
    private String mimeType;

    /**
     * 文件本地路径或对象存储路径。
     */
    private String filePath;

    /**
     * 文件 SHA-256。
     */
    private String fileSha256;
}