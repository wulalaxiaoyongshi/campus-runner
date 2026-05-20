package com.campus.runner.common.result;

import com.campus.runner.common.context.TraceIdContext;
import com.campus.runner.common.error.ErrorCodeEnum;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ResultTest {

    @AfterEach
    void tearDown() {
        TraceIdContext.clear();
    }

    @Test
    void successShouldCarryTraceIdWhenPresent() {
        TraceIdContext.setTraceId("trace-001");

        Result<String> result = Result.success("ok");

        assertThat(result.getSuccess()).isTrue();
        assertThat(result.getCode()).isEqualTo(ErrorCodeEnum.SUCCESS.getCode());
        assertThat(result.getData()).isEqualTo("ok");
        assertThat(result.getTraceId()).isEqualTo("trace-001");
    }

    @Test
    void failShouldUseErrorCodeMessage() {
        Result<Void> result = Result.fail(ErrorCodeEnum.ORDER_NOT_FOUND);

        assertThat(result.getSuccess()).isFalse();
        assertThat(result.getCode()).isEqualTo(ErrorCodeEnum.ORDER_NOT_FOUND.getCode());
        assertThat(result.getMessage()).isEqualTo(ErrorCodeEnum.ORDER_NOT_FOUND.getMessage());
    }
}
