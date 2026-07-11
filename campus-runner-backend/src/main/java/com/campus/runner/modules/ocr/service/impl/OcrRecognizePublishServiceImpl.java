package com.campus.runner.modules.ocr.service.impl;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ocr.config.OcrMqProperties;
import com.campus.runner.modules.ocr.entity.OcrJob;
import com.campus.runner.modules.ocr.mq.OcrMqEventTypeConstant;
import com.campus.runner.modules.ocr.mq.OcrRecognizeMessage;
import com.campus.runner.modules.ocr.service.OcrRecognizePublishService;
import com.campus.runner.modules.timeout.dto.OutboxEventCreateCommand;
import com.campus.runner.modules.timeout.service.OutboxEventCreateService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * OCR 识别消息发布服务实现。
 *
 * 企业级重点：
 * 1. 不直接调用 RocketMQ。
 * 2. 在业务事务中写 outbox_event。
 * 3. 事务提交后由 Outbox 扫描器统一发布。
 */
@Service
@RequiredArgsConstructor
public class OcrRecognizePublishServiceImpl implements OcrRecognizePublishService {

    private final OutboxEventCreateService outboxEventCreateService;

    private final OcrMqProperties ocrMqProperties;

    @Override
    @Transactional(
            propagation = Propagation.MANDATORY,
            rollbackFor = Exception.class
    )
    public void publishRecognizeJob(
            OcrJob job,
            String triggerType,
            String requestId,
            Long operatorId) {

        if (job == null || job.getId() == null) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR任务不能为空"
            );
        }

        if (requestId == null || requestId.isBlank()) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "OCR MQ requestId不能为空"
            );
        }

        OcrRecognizeMessage message = OcrRecognizeMessage.builder()
                .jobId(job.getId())
                .jobNo(job.getJobNo())
                .triggerType(triggerType)
                .requestId(requestId)
                .operatorId(operatorId)
                .build();

        OutboxEventCreateCommand command = new OutboxEventCreateCommand();
        command.setSchoolId(job.getSchoolId());
        command.setCampusId(job.getCampusId());

        command.setEventKey(
                OcrMqEventTypeConstant.eventKey(
                        job.getId(),
                        triggerType,
                        requestId
                )
        );

        command.setEventType(
                OcrMqEventTypeConstant.EVENT_TYPE_OCR_RECOGNIZE
        );

        command.setAggregateType(
                OcrMqEventTypeConstant.AGGREGATE_TYPE_OCR_JOB
        );

        command.setAggregateId(job.getId());
        command.setAggregateNo(job.getJobNo());

        command.setMqTopic(ocrMqProperties.getTopic());
        command.setMqTag(ocrMqProperties.getRecognizeTag());
        command.setMqKeys(
                OcrMqEventTypeConstant.mqKeys(
                        job.getId(),
                        job.getJobNo()
                )
        );

        command.setPayload(message);

        /*
         * OCR 不需要延时处理，scheduledTime 设置为当前时间。
         * 复用你项目已有 DelayMessagePublisher 时，它会尽快投递。
         */
        command.setScheduledTime(LocalDateTime.now());

        command.setMaxRetryCount(ocrMqProperties.getMaxPublishRetryCount());
        command.setOperatorId(operatorId);

        outboxEventCreateService.createOrGetEvent(command);
    }
}