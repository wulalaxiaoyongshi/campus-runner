package com.campus.runner.modules.system.controller.admin;

import com.campus.runner.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 管理端健康检查接口。
 *
 * 作用：
 * 1. 验证 /admin-api/v1/** 路径是否正常。
 * 2. 验证 Sa-Token 放行配置是否正常。
 */
@RestController
public class AdminHealthController {


    @GetMapping("/admin-api/v1/health")
    public Result health() {

        return Result.success("成功登录");
    }
}