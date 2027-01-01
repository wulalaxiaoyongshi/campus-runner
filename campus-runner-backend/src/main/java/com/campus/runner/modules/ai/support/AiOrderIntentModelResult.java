package com.campus.runner.modules.ai.support;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class AiOrderIntentModelResult {
    private String intent;
    private String categoryText;
    private String pickupLocationText;
    private String pickupAddressDetail;
    private String pickupCode;
    private String deliveryLocationText;
    private String deliveryAddressDetail;
    private String contactName;
    private String contactPhone;
    private String itemDescription;
    private String orderRemark;
    private String expectedDeliveryTimeText;
    private BigDecimal weightKg;
    private String budgetText;
    private BigDecimal confidence;
    private List<String> clarificationHints;
}
