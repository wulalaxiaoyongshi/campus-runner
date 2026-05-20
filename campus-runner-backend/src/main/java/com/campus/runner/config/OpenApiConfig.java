package com.campus.runner.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Springdoc OpenAPI 配置。
 *
 * 作用：
 * 1. 配置接口文档标题、版本、说明。
 * 2. 配置 Bearer Token 鉴权格式。
 *
 * 访问地址：
 * 1. Swagger UI: http://localhost:8080/swagger-ui.html
 * 2. OpenAPI JSON: http://localhost:8080/v3/api-docs
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI campusRunnerOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("校园跑跑 / 校园跑腿系统接口文档")
                        .version("v2.1.1")
                        .description("基于 OpenAPI 3 的校园跑跑后端接口文档")
                        .contact(new Contact()
                                .name("campus-runner")
                                .email("admin@example.com")))
                .components(new Components()
                        .addSecuritySchemes("bearerAuth",
                                new SecurityScheme()
                                        .type(SecurityScheme.Type.HTTP)
                                        .scheme("bearer")
                                        .bearerFormat("token")));
    }
}
