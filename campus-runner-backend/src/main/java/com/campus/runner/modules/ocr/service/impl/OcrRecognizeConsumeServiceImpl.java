package com.campus.runner.modules.ocr.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.file.entity.FileResource;
import com.campus.runner.modules.file.enums.FileStatusEnum;
import com.campus.runner.modules.file.mapper.FileResourceMapper;
import com.campus.runner.modules.ocr.entity.OcrField;
import com.campus.runner.modules.ocr.entity.OcrJob;
import com.campus.runner.modules.ocr.enums.OcrFieldStatusEnum;
import com.campus.runner.modules.ocr.enums.OcrJobStatusEnum;
import com.campus.runner.modules.ocr.mapper.OcrFieldMapper;
import com.campus.runner.modules.ocr.mapper.OcrJobMapper;
import com.campus.runner.modules.ocr.mq.OcrRecognizeMessage;
import com.campus.runner.modules.ocr.provider.OcrFieldResult;
import com.campus.runner.modules.ocr.provider.OcrProvider;
import com.campus.runner.modules.ocr.provider.OcrRecognitionRequest;
import com.campus.runner.modules.ocr.provider.OcrRecognitionResult;
import com.campus.runner.modules.ocr.service.OcrRecognizeConsumeService;
import com.campus.runner.modules.ocr.support.OcrJsonUtils;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OCR 识别 MQ 消费服务实现。
 *
 * 关键设计：
 * 1. MQ 消费是至少一次，必须允许重复消费。
 * 2. 消费者先抢占任务，把 PENDING/FAILED 改成 PROCESSING。
 * 3. 调用 OCR.space 这种外部接口时，不持有数据库事务和行锁。
 * 4. OCR 调用完成后，再开启事务写回 ocr_job 和 ocr_field。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OcrRecognizeConsumeServiceImpl implements OcrRecognizeConsumeService {

    private static final Long NOT_DELETED = 0L;

    private static final Long SYSTEM_OPERATOR_ID = 0L;

    private final OcrJobMapper ocrJobMapper;

    private final OcrFieldMapper ocrFieldMapper;

    private final FileResourceMapper fileResourceMapper;

    private final OcrProvider ocrProvider;

    private final TransactionTemplate transactionTemplate;

    private final ObjectMapper objectMapper;

    @Override
    public void consume(String payloadJson, String messageId, String keys) {
        OcrRecognizeMessage message = parseMessage(payloadJson);

        if (message.getJobId() == null || message.getJobId() <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR MQ消息缺少jobId"
            );
        }

        OcrJob processingJob = markProcessing(message);

        if (processingJob == null) {
            log.info(
                    "OCR任务无需重复消费，jobId={}, messageId={}, keys={}",
                    message.getJobId(),
                    messageId,
                    keys
            );
            return;
        }

        OcrRecognitionResult recognitionResult;

        try {
            recognitionResult = doRecognize(processingJob);
        } catch (Exception exception) {
            log.error(
                    "OCR识别调用异常，jobId={}, messageId={}",
                    processingJob.getId(),
                    messageId,
                    exception
            );

            recognitionResult = buildFailedResult(exception);
        }

        finishRecognition(
                processingJob.getId(),
                recognitionResult
        );
    }

    private OcrRecognizeMessage parseMessage(String payloadJson) {
        if (!StringUtils.hasText(payloadJson)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR MQ消息体为空"
            );
        }

        try {
            return objectMapper.readValue(
                    payloadJson,
                    OcrRecognizeMessage.class
            );
        } catch (Exception exception) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR MQ消息体解析失败"
            );
        }
    }

    /**
     * 抢占 OCR 任务。
     *
     * 只有 PENDING / FAILED 状态允许进入 PROCESSING。
     * 如果重复消费时任务已经 SUCCESS / MANUAL_REVIEW / REJECTED，
     * 直接返回 null，表示跳过。
     */
    private OcrJob markProcessing(OcrRecognizeMessage message) {
        return transactionTemplate.execute(status -> {
            OcrJob job =
                    ocrJobMapper.selectByIdForUpdate(
                            message.getJobId()
                    );

            if (job == null || isDeleted(job.getDeleted())) {
                log.warn("OCR任务不存在，jobId={}", message.getJobId());
                return null;
            }

            boolean canProcess =
                    OcrJobStatusEnum.PENDING.getCode().equals(job.getJobStatus())
                            || OcrJobStatusEnum.FAILED.getCode().equals(job.getJobStatus());

            if (!canProcess) {
                return null;
            }

            LocalDateTime now = LocalDateTime.now();

            LambdaUpdateWrapper<OcrJob> wrapper =
                    new LambdaUpdateWrapper<>();

            wrapper.eq(OcrJob::getId, job.getId());
            wrapper.eq(OcrJob::getVersion, safeVersion(job.getVersion()));
            wrapper.in(
                    OcrJob::getJobStatus,
                    OcrJobStatusEnum.PENDING.getCode(),
                    OcrJobStatusEnum.FAILED.getCode()
            );

            wrapper.set(
                    OcrJob::getJobStatus,
                    OcrJobStatusEnum.PROCESSING.getCode()
            );
            wrapper.set(OcrJob::getStartTime, now);
            wrapper.set(OcrJob::getErrorCode, null);
            wrapper.set(OcrJob::getErrorMessage, null);
            wrapper.set(OcrJob::getUpdateTime, now);
            wrapper.set(OcrJob::getUpdateUser, SYSTEM_OPERATOR_ID);
            wrapper.setSql("version = version + 1");

            int rows = ocrJobMapper.update(null, wrapper);

            if (rows != 1) {
                log.info("OCR任务抢占失败，可能已被其他消费者处理，jobId={}", job.getId());
                return null;
            }

            job.setJobStatus(OcrJobStatusEnum.PROCESSING.getCode());
            job.setVersion(safeVersion(job.getVersion()) + 1);
            job.setStartTime(now);

            return job;
        });
    }

    private OcrRecognitionResult doRecognize(OcrJob job) {
        FileResource fileResource = getValidFile(job.getFileId());

        OcrRecognitionRequest request =
                OcrRecognitionRequest.builder()
                        .ocrType(job.getOcrType())
                        .businessType(job.getBusinessType())
                        .businessId(job.getBusinessId())
                        .fileId(fileResource.getId())
                        .originalName(fileResource.getOriginalName())
                        .fileExt(fileResource.getFileExt())
                        .mimeType(fileResource.getMimeType())
                        .filePath(fileResource.getFilePath())
                        .fileSha256(fileResource.getFileSha256())
                        .build();

        return ocrProvider.recognize(request);
    }

    private FileResource getValidFile(Long fileId) {
        if (fileId == null || fileId <= 0) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件ID不合法"
            );
        }

        FileResource fileResource =
                fileResourceMapper.selectById(fileId);

        if (fileResource == null || isDeleted(fileResource.getDeleted())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件不存在"
            );
        }

        if (!FileStatusEnum.NORMAL.getCode().equals(fileResource.getFileStatus())) {
            throw new BusinessException(
                    ErrorCodeEnum.OCR_FILE_INVALID,
                    "OCR文件已被禁用"
            );
        }

        return fileResource;
    }

    /**
     * 识别完成后写回结果。
     */
    private void finishRecognition(Long jobId,
                                   OcrRecognitionResult result) {

        transactionTemplate.executeWithoutResult(status -> {
            OcrJob job =
                    ocrJobMapper.selectByIdForUpdate(jobId);

            if (job == null || isDeleted(job.getDeleted())) {
                throw new BusinessException(
                        ErrorCodeEnum.OCR_JOB_NOT_FOUND,
                        "OCR任务不存在"
                );
            }

            if (!OcrJobStatusEnum.PROCESSING.getCode().equals(job.getJobStatus())) {
                log.info(
                        "OCR任务当前状态不是PROCESSING，跳过结果写回，jobId={}, status={}",
                        jobId,
                        job.getJobStatus()
                );
                return;
            }

            LocalDateTime now = LocalDateTime.now();

            boolean success =
                    result != null
                            && Boolean.TRUE.equals(result.getSuccess());

            String finalStatus =
                    resolveFinalStatus(result);

            LambdaUpdateWrapper<OcrJob> wrapper =
                    new LambdaUpdateWrapper<>();

            wrapper.eq(OcrJob::getId, job.getId());
            wrapper.eq(OcrJob::getVersion, safeVersion(job.getVersion()));
            wrapper.eq(
                    OcrJob::getJobStatus,
                    OcrJobStatusEnum.PROCESSING.getCode()
            );

            wrapper.set(OcrJob::getJobStatus, finalStatus);
            wrapper.set(
                    OcrJob::getQualityScore,
                    result == null ? BigDecimal.ZERO : result.getQualityScore()
            );
            wrapper.set(
                    OcrJob::getQualityIssuesJson,
                    result == null ? null : result.getQualityIssuesJson()
            );
            wrapper.set(
                    OcrJob::getRiskLabelsJson,
                    result == null ? null : result.getRiskLabelsJson()
            );
            wrapper.set(
                    OcrJob::getProvider,
                    result == null ? null : result.getProvider()
            );
            wrapper.set(
                    OcrJob::getProviderRequestId,
                    result == null ? null : result.getProviderRequestId()
            );
            wrapper.set(
                    OcrJob::getProviderRawResponse,
                    result == null ? null : result.getProviderRawResponse()
            );
            wrapper.set(
                    OcrJob::getErrorCode,
                    success ? null : safeErrorCode(result)
            );
            wrapper.set(
                    OcrJob::getErrorMessage,
                    success ? null : safeErrorMessage(result)
            );

            if (!success) {
                wrapper.setSql("retry_count = retry_count + 1");
                wrapper.set(
                        OcrJob::getNextRetryTime,
                        now.plusMinutes(1)
                );
            } else {
                wrapper.set(OcrJob::getNextRetryTime, null);
            }

            wrapper.set(OcrJob::getFinishTime, now);
            wrapper.set(OcrJob::getUpdateTime, now);
            wrapper.set(OcrJob::getUpdateUser, SYSTEM_OPERATOR_ID);
            wrapper.setSql("version = version + 1");

            int rows = ocrJobMapper.update(null, wrapper);

            if (rows != 1) {
                throw new BusinessException(
                        ErrorCodeEnum.OCR_JOB_CONCURRENT_CHANGED,
                        "OCR任务结果写回失败"
                );
            }

            if (success) {
                replaceFields(
                        job.getId(),
                        result.getFields(),
                        now
                );
            }
        });
    }

    private String resolveFinalStatus(OcrRecognitionResult result) {
        if (result == null || !Boolean.TRUE.equals(result.getSuccess())) {
            return OcrJobStatusEnum.FAILED.getCode();
        }

        String suggestedStatus = result.getSuggestedJobStatus();

        if (OcrJobStatusEnum.SUCCESS.getCode().equals(suggestedStatus)
                || OcrJobStatusEnum.MANUAL_REVIEW.getCode().equals(suggestedStatus)) {
            return suggestedStatus;
        }

        return OcrJobStatusEnum.SUCCESS.getCode();
    }

    private void replaceFields(Long jobId,
                               List<OcrFieldResult> fields,
                               LocalDateTime now) {

        LambdaQueryWrapper<OcrField> deleteWrapper =
                new LambdaQueryWrapper<>();

        deleteWrapper.eq(OcrField::getJobId, jobId);

        ocrFieldMapper.delete(deleteWrapper);

        if (CollectionUtils.isEmpty(fields)) {
            return;
        }

        for (OcrFieldResult fieldResult : fields) {
            OcrField field = new OcrField();
            field.setJobId(jobId);
            field.setFieldName(trimToDefault(fieldResult.getFieldName(), "text"));
            field.setFieldLabel(trimToDefault(fieldResult.getFieldLabel(), "识别文本"));
            field.setRawValue(fieldResult.getRawValue());
            field.setMaskedValue(fieldResult.getMaskedValue());
            field.setCorrectedValue(null);
            field.setConfidence(fieldResult.getConfidence());
            field.setBoundingBoxJson(fieldResult.getBoundingBoxJson());

            String fieldStatus =
                    StringUtils.hasText(fieldResult.getFieldStatus())
                            ? fieldResult.getFieldStatus()
                            : OcrFieldStatusEnum.EXTRACTED.getCode();

            field.setFieldStatus(fieldStatus);
            field.setCandidatesJson(fieldResult.getCandidatesJson());
            field.setVerified(fieldResult.getVerified() == null ? 0 : fieldResult.getVerified());
            field.setSortNo(fieldResult.getSortNo() == null ? 0 : fieldResult.getSortNo());

            field.setCreateTime(now);
            field.setUpdateTime(now);
            field.setCreateUser(SYSTEM_OPERATOR_ID);
            field.setUpdateUser(SYSTEM_OPERATOR_ID);
            field.setDeleted(0L);

            int rows = ocrFieldMapper.insert(field);

            if (rows != 1) {
                throw new BusinessException(
                        ErrorCodeEnum.OCR_FIELD_SAVE_FAILED,
                        "OCR字段结果保存失败"
                );
            }
        }
    }

    private OcrRecognitionResult buildFailedResult(Exception exception) {
        String message =
                exception == null
                        ? "OCR识别失败"
                        : exception.getMessage();

        return OcrRecognitionResult.builder()
                .success(false)
                .suggestedJobStatus(OcrJobStatusEnum.FAILED.getCode())
                .provider(ocrProvider.providerName())
                .qualityScore(BigDecimal.ZERO)
                .qualityIssuesJson(OcrJsonUtils.toJson(List.of("PROVIDER_EXCEPTION")))
                .riskLabelsJson(OcrJsonUtils.toJson(List.of()))
                .providerRawResponse(null)
                .errorCode("OCR_PROVIDER_EXCEPTION")
                .errorMessage(message)
                .fields(List.of())
                .build();
    }

    private String safeErrorCode(OcrRecognitionResult result) {
        if (result == null || !StringUtils.hasText(result.getErrorCode())) {
            return "OCR_FAILED";
        }

        return result.getErrorCode();
    }

    private String safeErrorMessage(OcrRecognitionResult result) {
        if (result == null || !StringUtils.hasText(result.getErrorMessage())) {
            return "OCR识别失败";
        }

        String message = result.getErrorMessage();

        if (message.length() > 1000) {
            return message.substring(0, 1000);
        }

        return message;
    }

    private String trimToDefault(String value, String defaultValue) {
        if (!StringUtils.hasText(value)) {
            return defaultValue;
        }

        return value.trim();
    }

    private Integer safeVersion(Integer version) {
        return version == null ? 0 : version;
    }

    private boolean isDeleted(Long deleted) {
        return deleted != null && !NOT_DELETED.equals(deleted);
    }
}