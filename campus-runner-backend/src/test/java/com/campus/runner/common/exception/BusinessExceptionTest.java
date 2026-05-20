package com.campus.runner.common.exception;

import com.campus.runner.common.error.ErrorCodeEnum;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class BusinessExceptionTest {

    @Test
    void shouldExposeBusinessCodeAndMessage() {
        BusinessException exception = new BusinessException(ErrorCodeEnum.WALLET_BALANCE_NOT_ENOUGH);

        assertThat(exception.getCode()).isEqualTo(ErrorCodeEnum.WALLET_BALANCE_NOT_ENOUGH.getCode());
        assertThat(exception.getMessage()).isEqualTo(ErrorCodeEnum.WALLET_BALANCE_NOT_ENOUGH.getMessage());
    }
}
