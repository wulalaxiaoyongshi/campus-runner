package com.campus.runner.modules.ai.dto;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class AiOrderRequestValidationTest {

    private final Validator validator = Validation.buildDefaultValidatorFactory().getValidator();

    @Test
    void validatesParseRequestLength() {
        AiOrderDraftParseRequest request = new AiOrderDraftParseRequest();
        request.setRequestId("short");
        request.setText("a");

        assertThat(validator.validate(request)).hasSize(2);
    }

    @Test
    void validatesContextPhoneAndCoordinates() {
        AiOrderGeoPoint point = new AiOrderGeoPoint();
        point.setLongitude(new BigDecimal("181"));
        point.setLatitude(new BigDecimal("91"));
        point.setCoordinateSystem("BD09");
        AiOrderDraftContext context = new AiOrderDraftContext();
        context.setDefaultContactPhone("12345");
        context.setCurrentLocation(point);
        AiOrderDraftParseRequest request = new AiOrderDraftParseRequest();
        request.setRequestId("parse-request-001");
        request.setText("帮我取一份快递");
        request.setContext(context);

        assertThat(validator.validate(request)).hasSize(4);
    }

    @Test
    void confirmMustBeExplicitlyTrue() {
        AiOrderConfirmRequest request = new AiOrderConfirmRequest();
        request.setRequestId("confirm-request-001");
        request.setDraftVersion(1L);
        request.setQuoteId(10L);
        request.setConfirm(false);

        assertThat(validator.validate(request)).hasSize(1);
    }
}
