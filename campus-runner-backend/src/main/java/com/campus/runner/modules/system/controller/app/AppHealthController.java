package com.campus.runner.modules.system.controller.app;

import com.campus.runner.common.result.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 小程序端健康检查接口。
 *
 * 作用：
 * 1. 验证 /app-api/v1/** 路径是否正常。
 * 2. 验证 Sa-Token 放行配置是否正常。
 */
@RestController
public class AppHealthController {

    @GetMapping("/app-api/v1/health")
    public Result<String> health() {
        return Result.success("app-api ok");
    }
}