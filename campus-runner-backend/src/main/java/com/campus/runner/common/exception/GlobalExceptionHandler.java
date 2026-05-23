package com.campus.runner.common.exception;

import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.exception.NotPermissionException;
import cn.dev33.satoken.exception.NotRoleException;
import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.result.Result;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.stream.Collectors;

/**
 * 全局异常处理器。
 *
 * 作用：
 * 1. 捕获 Controller 层抛出的异常。
 * 2. 把异常统一转换成 Result 结构。
 * 3. 避免把 Java 异常堆栈直接暴露给前端。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * 处理业务异常。
     */
    @ExceptionHandler(BusinessException.class)
    public Result<Void> handleBusinessException(BusinessException ex) {
        log.warn("业务异常：code={}, message={}", ex.getCode(), ex.getMessage());
        return Result.fail(ex.getCode(), ex.getMessage());
    }

    /**
     * 处理 @RequestBody + @Valid 参数校验异常。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public Result<Void> handleMethodArgumentNotValidException(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return Result.fail(ErrorCodeEnum.PARAM_ERROR, message);
    }

    /**
     * 处理表单参数绑定异常。
     */
    @ExceptionHandler(BindException.class)
    public Result<Void> handleBindException(BindException ex) {
        String message = ex.getBindingResult()
                .getFieldErrors()
                .stream()
                .map(error -> error.getField() + " " + error.getDefaultMessage())
                .collect(Collectors.joining("; "));
        return Result.fail(ErrorCodeEnum.PARAM_ERROR, message);
    }

    /**
     * 处理 @RequestParam、@PathVariable 参数校验异常。
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public Result<Void> handleConstraintViolationException(ConstraintViolationException ex) {
        return Result.fail(ErrorCodeEnum.PARAM_ERROR, ex.getMessage());
    }

    /**
     * 处理 JSON 格式错误。
     */
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public Result<Void> handleHttpMessageNotReadableException(HttpMessageNotReadableException ex) {
        log.warn("请求体格式错误", ex);
        return Result.fail(ErrorCodeEnum.REQUEST_BODY_ERROR);
    }

    /**
     * 处理未登录异常。
     *
     * 触发场景：
     * 1. 不带 token 访问受保护接口。
     * 2. token 过期。
     * 3. token 被 logout 删除。
     * 4. app token 访问 admin 接口，或 admin token 访问 app 接口。
     */
    @ExceptionHandler(NotLoginException.class)
    public Result<Void> handleNotLoginException(NotLoginException ex) {
        log.warn("未登录或登录失效：{}", ex.getMessage());
        return Result.fail(ErrorCodeEnum.UNAUTHORIZED, "未登录或登录已失效");
    }

    /**
     * 处理无权限异常。
     */
    @ExceptionHandler(NotPermissionException.class)
    public Result<Void> handleNotPermissionException(NotPermissionException ex) {
        log.warn("无权限访问：{}", ex.getMessage());
        return Result.fail(ErrorCodeEnum.FORBIDDEN, "无权限访问");
    }

    /**
     * 处理无角色异常。
     */
    @ExceptionHandler(NotRoleException.class)
    public Result<Void> handleNotRoleException(NotRoleException ex) {
        log.warn("无角色访问：{}", ex.getMessage());
        return Result.fail(ErrorCodeEnum.FORBIDDEN, "无权限访问");
    }

    /**
     * 兜底异常。
     *
     * 注意：
     * 生产环境不要把 ex.getMessage() 直接返回给前端，避免泄露内部实现。
     */
    @ExceptionHandler(Exception.class)
    public Result<Void> handleException(Exception ex) {
        log.error("系统异常", ex);
        return Result.fail(ErrorCodeEnum.SYSTEM_ERROR);
    }
    /**
     * 处理数据库唯一键冲突异常。
     *
     * 典型场景：
     * 1. 用户名重复。
     * 2. 角色编码重复。
     * 3. 重复绑定同一个角色。
     *
     * 说明：
     * Service 层会先做业务校验，数据库唯一索引用于并发兜底。
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public Result<Void> handleDuplicateKeyException(DuplicateKeyException ex) {
        log.warn("数据库唯一键冲突", ex);
        return Result.fail(ErrorCodeEnum.DATA_EXISTS, "数据已存在，请检查唯一字段");
    }
}
