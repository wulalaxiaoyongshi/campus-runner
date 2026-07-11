package com.campus.runner.modules.ocr.provider.impl;

import com.campus.runner.modules.ocr.enums.OcrFieldStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrJobStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrTypeEnum;
import com.campus.runner.modules.ocr.provider.OcrFieldResult;
import com.campus.runner.modules.ocr.provider.OcrProvider;
import com.campus.runner.modules.ocr.provider.OcrRecognitionRequest;
import com.campus.runner.modules.ocr.provider.OcrRecognitionResult;
import com.campus.runner.modules.ocr.support.OcrJsonUtils;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Mock OCR Provider。
 *
 * 作用：
 * 1. 第一版不接第三方 OCR，也能把业务流程跑通。
 * 2. 可以测试创建任务、识别成功、字段落库、查询详情、人工复核、重试等流程。
 * 3. 后续接腾讯云/阿里云时，只需要新增真实 Provider。
 */
@Component
@ConditionalOnProperty(
        prefix = "campus-runner.ocr",
        name = "provider",
        havingValue = "mock",
        matchIfMissing = true
)
public class MockOcrProvider implements OcrProvider {

    private static final String PROVIDER_NAME = "mock";

    @Override
    public String providerName() {
        return PROVIDER_NAME;
    }

    @Override
    public boolean supports(String ocrType) {
        return OcrTypeEnum.isValid(ocrType);
    }

    @Override
    public OcrRecognitionResult recognize(OcrRecognitionRequest request) {
        validateRequest(request);

        List<OcrFieldResult> fields = buildMockFields(request);

        BigDecimal qualityScore = resolveQualityScore(request, fields);

        String suggestedStatus = qualityScore.compareTo(new BigDecimal("0.8000")) >= 0
                ? OcrJobStatusEnum.SUCCESS.getCode()
                : OcrJobStatusEnum.MANUAL_REVIEW.getCode();

        return OcrRecognitionResult.builder()
                .success(true)
                .suggestedJobStatus(suggestedStatus)
                .provider(PROVIDER_NAME)
                .providerRequestId("mock-" + UUID.randomUUID())
                .qualityScore(qualityScore)
                .qualityIssuesJson(buildQualityIssuesJson(qualityScore))
                .riskLabelsJson(buildRiskLabelsJson(request))
                .providerRawResponse(buildRawResponseJson(request, fields, qualityScore))
                .fields(fields)
                .build();
    }

    private void validateRequest(OcrRecognitionRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("OCR识别请求不能为空");
        }

        if (!StringUtils.hasText(request.getOcrType())) {
            throw new IllegalArgumentException("OCR类型不能为空");
        }

        if (!supports(request.getOcrType())) {
            throw new IllegalArgumentException("不支持的OCR类型：" + request.getOcrType());
        }
    }

    private List<OcrFieldResult> buildMockFields(OcrRecognitionRequest request) {
        String ocrType = request.getOcrType();

        if (OcrTypeEnum.STUDENT_CARD.getCode().equals(ocrType)) {
            return buildStudentCardFields();
        }

        if (OcrTypeEnum.PICKUP_CODE.getCode().equals(ocrType)) {
            return buildPickupCodeFields();
        }

        if (OcrTypeEnum.EXPRESS_WAYBILL.getCode().equals(ocrType)) {
            return buildExpressWaybillFields();
        }

        if (OcrTypeEnum.DELIVERY_PROOF.getCode().equals(ocrType)) {
            return buildDeliveryProofFields();
        }

        return buildGeneralTextFields(request);
    }

    private List<OcrFieldResult> buildStudentCardFields() {
        return List.of(
                field("studentName", "姓名", "张三", "张*", "0.9600", 1),
                field("studentNo", "学号", "20260001", "2026****", "0.9300", 2),
                field("college", "学院", "计算机学院", "计算机学院", "0.9000", 3),
                field("schoolName", "学校", "示例大学", "示例大学", "0.8800", 4)
        );
    }

    private List<OcrFieldResult> buildPickupCodeFields() {
        return List.of(
                field("pickupCode", "取件码", "A-1024", "A-****", "0.9400", 1),
                field("expressCompany", "快递公司", "校园快递", "校园快递", "0.8800", 2),
                field("phoneSuffix", "手机号后四位", "0829", "****", "0.8600", 3)
        );
    }

    private List<OcrFieldResult> buildExpressWaybillFields() {
        return List.of(
                field("trackingNo", "快递单号", "YT202607070001", "YT2026******", "0.9100", 1),
                field("expressCompany", "快递公司", "圆通快递", "圆通快递", "0.8900", 2),
                field("receiverName", "收件人", "李四", "李*", "0.8500", 3),
                field("receiverPhone", "收件手机号", "13800138000", "138****8000", "0.8200", 4)
        );
    }

    private List<OcrFieldResult> buildDeliveryProofFields() {
        return List.of(
                field("proofText", "凭证文字", "已送达宿舍楼下", "已送达宿舍楼下", "0.8700", 1),
                field("deliveredTime", "送达时间", LocalDateTime.now().toString(), LocalDateTime.now().toString(), "0.8200", 2),
                field("receiverName", "接收人", "用户本人", "用户本人", "0.8000", 3)
        );
    }

    private List<OcrFieldResult> buildGeneralTextFields(OcrRecognitionRequest request) {
        String text = StringUtils.hasText(request.getOriginalName())
                ? "识别文件：" + request.getOriginalName()
                : "通用文字识别结果";

        return List.of(
                field("text", "识别文本", text, text, "0.8400", 1)
        );
    }

    private OcrFieldResult field(String fieldName,
                                 String fieldLabel,
                                 String rawValue,
                                 String maskedValue,
                                 String confidence,
                                 Integer sortNo) {
        return OcrFieldResult.builder()
                .fieldName(fieldName)
                .fieldLabel(fieldLabel)
                .rawValue(rawValue)
                .maskedValue(maskedValue)
                .confidence(new BigDecimal(confidence))
                .fieldStatus(OcrFieldStatusEnum.EXTRACTED.getCode())
                .verified(0)
                .sortNo(sortNo)
                .build();
    }

    private BigDecimal resolveQualityScore(OcrRecognitionRequest request,
                                           List<OcrFieldResult> fields) {
        if (fields == null || fields.isEmpty()) {
            return new BigDecimal("0.0000");
        }

        BigDecimal total = BigDecimal.ZERO;

        for (OcrFieldResult field : fields) {
            if (field.getConfidence() != null) {
                total = total.add(field.getConfidence());
            }
        }

        return total.divide(
                BigDecimal.valueOf(fields.size()),
                4,
                java.math.RoundingMode.HALF_UP
        );
    }

    private String buildQualityIssuesJson(BigDecimal qualityScore) {
        if (qualityScore == null) {
            return OcrJsonUtils.toJson(List.of("QUALITY_SCORE_MISSING"));
        }

        if (qualityScore.compareTo(new BigDecimal("0.8000")) < 0) {
            return OcrJsonUtils.toJson(List.of("LOW_CONFIDENCE"));
        }

        return OcrJsonUtils.toJson(List.of());
    }

    private String buildRiskLabelsJson(OcrRecognitionRequest request) {
        return OcrJsonUtils.toJson(List.of());
    }

    private String buildRawResponseJson(OcrRecognitionRequest request,
                                        List<OcrFieldResult> fields,
                                        BigDecimal qualityScore) {
        Map<String, Object> raw = Map.of(
                "provider", PROVIDER_NAME,
                "ocrType", request.getOcrType(),
                "fileId", request.getFileId(),
                "qualityScore", qualityScore,
                "fieldCount", fields == null ? 0 : fields.size()
        );

        return OcrJsonUtils.toJson(raw);
    }
}