package com.campus.runner.common.result;

import com.campus.runner.common.context.TraceIdContext;
import com.campus.runner.common.error.ErrorCode;
import com.campus.runner.common.error.ErrorCodeEnum;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 统一返回结果。
 *
 * 企业级项目不建议 Controller 直接返回 Map 或字符串。
 * 统一返回结构可以让前端统一处理成功、失败、提示信息和 traceId。
 *
 * @param <T> data 数据类型
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class Result<T> implements Serializable {

    /**
     * 业务状态码。
     * 200 表示成功，其他值表示业务失败。
     */
    private Integer code;

    /**
     * 提示信息。
     */
    private String message;

    /**
     * 返回数据。
     */
    private T data;

    /**
     * 链路追踪 ID。
     * 当前阶段先预留，后续可在拦截器中自动生成。
     */
    private String traceId;

    /**
     * 是否成功。
     */
    private Boolean success;

    /**
     * 成功，无返回数据。
     */
    public static <T> Result<T> success() {
        return success(null);
    }

    /**
     * 成功，有返回数据。
     */
    public static <T> Result<T> success(T data) {
        return new Result<>(
                ErrorCodeEnum.SUCCESS.getCode(),
                ErrorCodeEnum.SUCCESS.getMessage(),
                data,
                TraceIdContext.getTraceId(),
                true
        );
    }

    /**
     * 失败，根据错误码对象返回。
     */
    public static <T> Result<T> fail(ErrorCode errorCode) {
        return new Result<>(
                errorCode.getCode(),
                errorCode.getMessage(),
                null,
                TraceIdContext.getTraceId(),
                false
        );
    }

    /**
     * 失败，自定义错误信息。
     */
    public static <T> Result<T> fail(ErrorCode errorCode, String message) {
        return new Result<>(
                errorCode.getCode(),
                message,
                null,
                TraceIdContext.getTraceId(),
                false
        );
    }

    /**
     * 失败，自定义错误码和错误信息。
     */
    public static <T> Result<T> fail(Integer code, String message) {
        return new Result<>(
                code,
                message,
                null,
                TraceIdContext.getTraceId(),
                false
        );
    }
}
