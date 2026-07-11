package com.campus.runner.modules.ocr.provider;

/**
 * OCR 服务提供方抽象接口。
 *
 * 企业级意义：
 * 1. 业务代码不直接依赖腾讯云、阿里云、百度 OCR。
 * 2. ServiceImpl 只依赖 OcrProvider 接口。
 * 3. 后续更换 OCR 厂商，只需要新增 Provider 实现类。
 */
public interface OcrProvider {

    /**
     * Provider 名称。
     *
     * 示例：
     * mock / tencent / aliyun / baidu。
     */
    String providerName();

    /**
     * 当前 Provider 是否支持该 OCR 类型。
     */
    boolean supports(String ocrType);

    /**
     * 执行 OCR 识别。
     */
    OcrRecognitionResult recognize(OcrRecognitionRequest request);
}