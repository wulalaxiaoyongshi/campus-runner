package com.campus.runner.modules.ai.operations.support;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.UUID;

@Component
public class OpsAiRequestMetadataFactory {

    public OpsAiRequestMetadata capture() {
        HttpServletRequest request = currentRequest();
        String traceId = firstText(
                MDC.get("traceId"),
                request == null ? null : request.getHeader("X-Trace-Id"),
                UUID.randomUUID().toString().replace("-", "")
        );
        return new OpsAiRequestMetadata(
                request == null ? null : request.getMethod(),
                request == null ? null : request.getRequestURI(),
                resolveIp(request),
                traceId
        );
    }

    private HttpServletRequest currentRequest() {
        if (RequestContextHolder.getRequestAttributes()
                instanceof ServletRequestAttributes attributes) {
            return attributes.getRequest();
        }
        return null;
    }

    private String resolveIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String forwarded = request.getHeader("X-Forwarded-For");
        if (StringUtils.hasText(forwarded)) {
            String first = forwarded.split(",")[0].trim();
            return first.length() <= 64
                    ? first
                    : first.substring(0, 64);
        }
        String value = request.getRemoteAddr();
        return value != null && value.length() > 64
                ? value.substring(0, 64)
                : value;
    }

    private String firstText(String... values) {
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }
}
