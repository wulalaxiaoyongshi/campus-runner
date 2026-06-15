package com.campus.runner.modules.idempotent.service;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.idempotent.entity.IdempotentRecord;
import com.campus.runner.modules.idempotent.enums.IdempotentProcessStatusEnum;
import com.campus.runner.modules.idempotent.mapper.IdempotentRecordMapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.Objects;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class IdempotentService {

    private final IdempotentRecordMapper idempotentRecordMapper;
    private final ObjectMapper objectMapper;

    /**
     * 在调用方事务中执行幂等业务。
     *
     * MANDATORY 表示调用此方法时，外层必须已经开启事务。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public <T> T execute(
            String idempotentKey,
            Integer bizType,
            Long bizId,
            String bizNo,
            String requestHash,
            LocalDateTime expireTime,
            Long operatorId,
            Class<T> responseType,
            Supplier<T> action) {

        int insertRows = idempotentRecordMapper.tryInsert(
                idempotentKey,
                bizType,
                bizId,
                bizNo,
                requestHash,
                expireTime,
                operatorId
        );

        /*
         * 插入失败，说明 idempotentKey 已存在。
         */
        if (insertRows == 0) {
            return handleRepeatedRequest(
                    idempotentKey,
                    bizType,
                    bizId,
                    requestHash,
                    responseType
            );
        }

        /*
         * 第一次请求，真正执行业务。
         */
        T result = action.get();

        String responseBody = serializeResponse(result);

        int updateRows = idempotentRecordMapper.markSuccess(
                idempotentKey,
                responseBody,
                operatorId
        );

        if (updateRows != 1) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "幂等请求状态更新失败"
            );
        }

        return result;
    }

    private <T> T handleRepeatedRequest(
            String idempotentKey,
            Integer bizType,
            Long bizId,
            String requestHash,
            Class<T> responseType) {

        IdempotentRecord existing =
                idempotentRecordMapper.selectByKeyForUpdate(
                        idempotentKey
                );

        if (existing == null) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "幂等记录不存在"
            );
        }

        /*
         * 防止同一个幂等键被用于不同业务。
         */
        if (!Objects.equals(existing.getBizType(), bizType)
                || !Objects.equals(existing.getBizId(), bizId)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "幂等键已被其他业务使用"
            );
        }

        /*
         * 幂等键相同，但请求参数不同。
         */
        if (!Objects.equals(existing.getRequestHash(), requestHash)) {
            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "相同requestId的请求参数不一致"
            );
        }

        if (IdempotentProcessStatusEnum.SUCCESS.getCode()
                .equals(existing.getProcessStatus())) {

            if (!StringUtils.hasText(existing.getResponseBody())) {
                throw new BusinessException(
                        ErrorCodeEnum.SYSTEM_ERROR,
                        "幂等响应结果不存在"
                );
            }

            return deserializeResponse(
                    existing.getResponseBody(),
                    responseType
            );
        }

        if (IdempotentProcessStatusEnum.PROCESSING.getCode()
                .equals(existing.getProcessStatus())) {

            throw new BusinessException(
                    ErrorCodeEnum.PARAM_ERROR,
                    "请求正在处理中，请勿重复提交"
            );
        }

        throw new BusinessException(
                ErrorCodeEnum.PARAM_ERROR,
                "该请求之前处理失败，请重新发起请求"
        );
    }

    private String serializeResponse(Object result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "幂等响应序列化失败"
            );
        }
    }

    private <T> T deserializeResponse(
            String responseBody,
            Class<T> responseType) {

        try {
            return objectMapper.readValue(
                    responseBody,
                    responseType
            );
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ErrorCodeEnum.SYSTEM_ERROR,
                    "幂等响应反序列化失败"
            );
        }
    }
}