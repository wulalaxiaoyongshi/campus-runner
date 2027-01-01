package com.campus.runner.modules.ai.support;

import com.campus.runner.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AiOrderSlotResolverTest {

    private final AiOrderSlotResolver resolver = new AiOrderSlotResolver(null, null, null, null);

    @Test
    void trimsAndReturnsSafeFinalOverrides() {
        Map<String, Object> sanitized = resolver.sanitizeFinalOverrides(Map.of(
                "contactName", " 张三 ",
                "contactPhone", "13800138000",
                "orderRemark", " 放在门口 "));

        assertThat(sanitized).containsEntry("contactName", "张三")
                .containsEntry("contactPhone", "13800138000")
                .containsEntry("orderRemark", "放在门口");
    }

    @Test
    void rejectsPricingFieldAtConfirm() {
        assertThrows(BusinessException.class,
                () -> resolver.sanitizeFinalOverrides(Map.of("weightKg", "2.00")));
    }

    @Test
    void rejectsUnknownOrInvalidFinalOverride() {
        assertThrows(BusinessException.class,
                () -> resolver.sanitizeFinalOverrides(Map.of("userId", 1L)));
        assertThrows(BusinessException.class,
                () -> resolver.sanitizeFinalOverrides(Map.of("contactPhone", "12345")));
        assertThrows(BusinessException.class,
                () -> resolver.sanitizeFinalOverrides(Map.of("contactName", 123)));
    }
}
