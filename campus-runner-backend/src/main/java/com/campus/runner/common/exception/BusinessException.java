package com.campus.runner.common.exception;

import com.campus.runner.common.error.ErrorCode;
import com.campus.runner.common.error.ErrorCodeEnum;
import lombok.Getter;

/**
 * 业务异常。
 *
 * 使用场景：
 * 1. 用户余额不足。
 * 2. 订单状态不允许操作。
 * 3. 跑腿员未认证。
 * 4. 用户无权限访问某条数据。
 *
 * 注意：
 * 业务异常不是系统 Bug，而是可以预期的业务失败。
 */
@Getter
public class BusinessException extends RuntimeException {

    /**
     * 错误码。
     */
    private final Integer code;

    /**
     * 错误信息。
     */
    private final String message;

    public BusinessException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.code = errorCode.getCode();
        this.message = errorCode.getMessage();
    }

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.code = errorCode.getCode();
        this.message = message;
    }

    public BusinessException(String message) {
        super(message);
        this.code = ErrorCodeEnum.SYSTEM_ERROR.getCode();
        this.message = message;
    }
}
