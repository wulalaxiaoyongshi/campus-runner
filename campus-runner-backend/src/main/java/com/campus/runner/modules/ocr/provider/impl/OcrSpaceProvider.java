package com.campus.runner.modules.ocr.provider.impl;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ocr.config.OcrSpaceProperties;
import com.campus.runner.modules.ocr.enums.OcrFieldStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrJobStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrTypeEnum;
import com.campus.runner.modules.ocr.provider.OcrFieldResult;
import com.campus.runner.modules.ocr.provider.OcrProvider;
import com.campus.runner.modules.ocr.provider.OcrRecognitionRequest;
import com.campus.runner.modules.ocr.provider.OcrRecognitionResult;
import com.campus.runner.modules.ocr.support.OcrJsonUtils;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * OCR.space Provider。
 *
 * 作用：
 * 1. 调用 OCR.space 免费 API 做真实 OCR。
 * 2. 把第三方返回结果转换成项目内部的 OcrRecognitionResult。
 * 3. 业务层只依赖 OcrProvider，不直接依赖 OCR.space。
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        prefix = "campus-runner.ocr",
        name = "provider",
        havingValue = "ocr-space"
)
public class OcrSpaceProvider implements OcrProvider {

    private static final String PROVIDER_NAME = "ocr-space";

    private final OcrSpaceProperties properties;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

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

        Path filePath = Path.of(request.getFilePath());
        validateFile(filePath);

        try {
            String boundary = "----CampusRunnerOcrBoundary" + UUID.randomUUID();

            byte[] body = buildMultipartBody(boundary, request, filePath);

            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(properties.getEndpoint()))
                    .timeout(Duration.ofSeconds(30))
                    .header("Content-Type", "multipart/form-data; boundary=" + boundary)
                    .header("apikey", properties.getApiKey())
                    .POST(HttpRequest.BodyPublishers.ofByteArray(body))
                    .build();

            HttpResponse<String> response = httpClient.send(
                    httpRequest,
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8)
            );

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                return failedResult(
                        "HTTP_" + response.statusCode(),
                        "OCR.space HTTP调用失败：" + response.statusCode(),
                        response.body()
                );
            }

            return parseResponse(response.body());

        } catch (IOException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_PROVIDER_FAILED,
                    "OCR.space调用IO异常：" + exception.getMessage()
            );
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new BusinessException(
                    ErrorCodeEnum.OCR_PROVIDER_FAILED,
                    "OCR.space调用被中断"
            );
        }
    }

    private void validateRequest(OcrRecognitionRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCodeEnum.PARAM_ERROR, "OCR请求不能为空");
        }

        if (!StringUtils.hasText(request.getOcrType()) || !supports(request.getOcrType())) {
            throw new BusinessException(ErrorCodeEnum.OCR_TYPE_INVALID);
        }

        if (!StringUtils.hasText(request.getFilePath())) {
            throw new BusinessException(ErrorCodeEnum.OCR_FILE_INVALID, "OCR文件路径不能为空");
        }

        if (!StringUtils.hasText(properties.getApiKey())) {
            throw new BusinessException(ErrorCodeEnum.OCR_PROVIDER_FAILED, "OCR.space API Key 未配置");
        }
    }

    private void validateFile(Path filePath) {
        if (!Files.exists(filePath) || !Files.isRegularFile(filePath)) {
            throw new BusinessException(ErrorCodeEnum.OCR_FILE_INVALID, "OCR文件不存在");
        }

        try {
            long size = Files.size(filePath);

            if (properties.getMaxFileSizeBytes() != null
                    && size > properties.getMaxFileSizeBytes()) {
                throw new BusinessException(
                        ErrorCodeEnum.OCR_FILE_INVALID,
                        "OCR.space免费版文件建议不超过 " + properties.getMaxFileSizeBytes() + " 字节"
                );
            }
        } catch (IOException exception) {
            throw new BusinessException(ErrorCodeEnum.OCR_FILE_INVALID, "读取OCR文件大小失败");
        }
    }

    private byte[] buildMultipartBody(String boundary,
                                      OcrRecognitionRequest request,
                                      Path filePath) throws IOException {

        String fileName = StringUtils.hasText(request.getOriginalName())
                ? request.getOriginalName()
                : filePath.getFileName().toString();

        String mimeType = StringUtils.hasText(request.getMimeType())
                ? request.getMimeType()
                : "application/octet-stream";

        byte[] fileBytes = Files.readAllBytes(filePath);

        StringBuilder builder = new StringBuilder();

        appendFormField(builder, boundary, "language", properties.getLanguage());
        appendFormField(builder, boundary, "OCREngine", String.valueOf(properties.getOcrEngine()));
        appendFormField(builder, boundary, "isOverlayRequired", "false");
        appendFormField(builder, boundary, "detectOrientation", "true");
        appendFormField(builder, boundary, "scale", "true");

        builder.append("--").append(boundary).append("\r\n");
        builder.append("Content-Disposition: form-data; name=\"file\"; filename=\"")
                .append(fileName)
                .append("\"\r\n");
        builder.append("Content-Type: ")
                .append(mimeType)
                .append("\r\n\r\n");

        byte[] headBytes = builder.toString().getBytes(StandardCharsets.UTF_8);
        byte[] tailBytes = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);

        byte[] body = new byte[headBytes.length + fileBytes.length + tailBytes.length];

        System.arraycopy(headBytes, 0, body, 0, headBytes.length);
        System.arraycopy(fileBytes, 0, body, headBytes.length, fileBytes.length);
        System.arraycopy(tailBytes, 0, body, headBytes.length + fileBytes.length, tailBytes.length);

        return body;
    }

    private void appendFormField(StringBuilder builder,
                                 String boundary,
                                 String name,
                                 String value) {

        if (value == null) {
            return;
        }

        builder.append("--").append(boundary).append("\r\n");
        builder.append("Content-Disposition: form-data; name=\"")
                .append(name)
                .append("\"\r\n\r\n");
        builder.append(value).append("\r\n");
    }

    private OcrRecognitionResult parseResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);

            boolean isErrored = root.path("IsErroredOnProcessing").asBoolean(false);

            if (isErrored) {
                String message = extractErrorMessage(root);
                return failedResult("OCR_SPACE_ERROR", message, responseBody);
            }

            JsonNode parsedResults = root.path("ParsedResults");

            if (!parsedResults.isArray() || parsedResults.isEmpty()) {
                return failedResult("OCR_SPACE_EMPTY_RESULT", "OCR.space未返回识别结果", responseBody);
            }

            StringBuilder textBuilder = new StringBuilder();

            for (JsonNode item : parsedResults) {
                String parsedText = item.path("ParsedText").asText("");

                if (StringUtils.hasText(parsedText)) {
                    textBuilder.append(parsedText).append("\n");
                }
            }

            String parsedText = textBuilder.toString().trim();

            if (!StringUtils.hasText(parsedText)) {
                return OcrRecognitionResult.builder()
                        .success(true)
                        .suggestedJobStatus(OcrJobStatusEnum.MANUAL_REVIEW.getCode())
                        .provider(PROVIDER_NAME)
                        .providerRequestId(root.path("ProcessingTimeInMilliseconds").asText(null))
                        .qualityScore(new BigDecimal("0.5000"))
                        .qualityIssuesJson(OcrJsonUtils.toJson(List.of("EMPTY_TEXT")))
                        .riskLabelsJson(OcrJsonUtils.toJson(List.of()))
                        .providerRawResponse(responseBody)
                        .fields(List.of(buildTextField("", "0.5000", OcrFieldStatusEnum.MISSING.getCode())))
                        .build();
            }

            return OcrRecognitionResult.builder()
                    .success(true)
                    .suggestedJobStatus(OcrJobStatusEnum.SUCCESS.getCode())
                    .provider(PROVIDER_NAME)
                    .providerRequestId(root.path("ProcessingTimeInMilliseconds").asText(null))
                    .qualityScore(new BigDecimal("0.8500"))
                    .qualityIssuesJson(OcrJsonUtils.toJson(List.of()))
                    .riskLabelsJson(OcrJsonUtils.toJson(List.of()))
                    .providerRawResponse(responseBody)
                    .fields(List.of(buildTextField(
                            parsedText,
                            "0.8500",
                            OcrFieldStatusEnum.EXTRACTED.getCode()
                    )))
                    .build();

        } catch (Exception exception) {
            return failedResult(
                    "OCR_SPACE_RESPONSE_PARSE_FAILED",
                    "OCR.space响应解析失败：" + exception.getMessage(),
                    responseBody
            );
        }
    }

    private OcrFieldResult buildTextField(String text,
                                          String confidence,
                                          String fieldStatus) {
        return OcrFieldResult.builder()
                .fieldName("text")
                .fieldLabel("识别文本")
                .rawValue(text)
                .maskedValue(text)
                .confidence(new BigDecimal(confidence))
                .fieldStatus(fieldStatus)
                .verified(0)
                .sortNo(1)
                .build();
    }

    private String extractErrorMessage(JsonNode root) {
        JsonNode errorMessage = root.path("ErrorMessage");

        if (errorMessage.isArray() && !errorMessage.isEmpty()) {
            return errorMessage.get(0).asText("OCR.space处理失败");
        }

        if (errorMessage.isTextual()) {
            return errorMessage.asText();
        }

        return "OCR.space处理失败";
    }

    private OcrRecognitionResult failedResult(String errorCode,
                                              String errorMessage,
                                              String rawResponse) {

        return OcrRecognitionResult.builder()
                .success(false)
                .suggestedJobStatus(OcrJobStatusEnum.FAILED.getCode())
                .provider(PROVIDER_NAME)
                .qualityScore(BigDecimal.ZERO)
                .qualityIssuesJson(OcrJsonUtils.toJson(List.of("PROVIDER_FAILED")))
                .riskLabelsJson(OcrJsonUtils.toJson(List.of()))
                .providerRawResponse(rawResponse)
                .errorCode(errorCode)
                .errorMessage(errorMessage)
                .fields(List.of())
                .build();
    }
}