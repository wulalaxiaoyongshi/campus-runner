package com.campus.runner.common.error;

/**
 * 错误码接口。
 *
 * 作用：
 * 1. 让 ErrorCodeEnum 和后续模块错误码枚举保持统一结构。
 * 2. BusinessException 可以依赖接口，而不是依赖具体枚举。
 */
public interface ErrorCode {

    /**
     * 获取错误码。
     */
    Integer getCode();

    /**
     * 获取错误信息。
     */
    String getMessage();
}
