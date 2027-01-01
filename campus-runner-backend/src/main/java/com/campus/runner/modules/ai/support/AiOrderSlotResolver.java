package com.campus.runner.modules.ai.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.address.entity.AddressBook;
import com.campus.runner.modules.address.mapper.AddressBookMapper;
import com.campus.runner.modules.ai.config.AiProperties;
import com.campus.runner.modules.ai.enums.AiOrderErrorCode;
import com.campus.runner.modules.ai.enums.AiOrderSlotStatusEnum;
import com.campus.runner.modules.ai.vo.AiOrderSlotVO;
import com.campus.runner.modules.category.entity.Category;
import com.campus.runner.modules.category.mapper.CategoryMapper;
import com.campus.runner.modules.location.entity.CampusLocationDict;
import com.campus.runner.modules.location.mapper.CampusLocationDictMapper;
import com.campus.runner.modules.user.entity.SysUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class AiOrderSlotResolver {
    public static final Set<String> OVERRIDE_FIELDS = Set.of(
            "categoryId", "pickupLocationId", "pickupAddressDetail", "pickupCode",
            "deliveryLocationId", "deliveryAddressDetail", "contactName", "contactPhone",
            "itemDescription", "orderRemark", "expectDeliveryTime", "weightKg");
    public static final Set<String> PRICING_FIELDS = Set.of(
            "categoryId", "pickupLocationId", "deliveryLocationId", "expectDeliveryTime", "weightKg");
    private static final Pattern PHONE = Pattern.compile("^1[3-9]\\d{9}$");
    private static final Pattern HOUR = Pattern.compile("(?:今天|明天)?(?:晚上|下午|上午)?(\\d{1,2})[点时](?:(\\d{1,2})分)?");

    private final CategoryMapper categoryMapper;
    private final CampusLocationDictMapper locationMapper;
    private final AddressBookMapper addressBookMapper;
    private final AiProperties aiProperties;

    public AiOrderResolution resolve(SysUser user, AiOrderIntentModelResult semantic,
                                     Map<String, Object> context, Map<String, Object> overrides) {
        validateOverrides(overrides);
        Map<String, Object> normalized = new LinkedHashMap<>();
        List<AiOrderSlotVO> slots = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        BigDecimal confidence = semantic.getConfidence() == null ? BigDecimal.ZERO : semantic.getConfidence();

        Match<Category> category = resolveCategory(user, semantic.getCategoryText(), overrides);
        putMatch(slots, missing, normalized, "categoryId", "订单分类", semantic.getCategoryText(), category, confidence);
        Match<CampusLocationDict> pickup = resolveLocation(user, semantic.getPickupLocationText(), overrides, "pickupLocationId");
        putLocation(slots, missing, normalized, "pickupLocationId", "取件地点", semantic.getPickupLocationText(), pickup, confidence);
        Match<CampusLocationDict> delivery = resolveLocation(user, semantic.getDeliveryLocationText(), overrides, "deliveryLocationId");
        putLocation(slots, missing, normalized, "deliveryLocationId", "送达地点", semantic.getDeliveryLocationText(), delivery, confidence);

        AddressBook defaultAddress = addressBookMapper.selectOne(new LambdaQueryWrapper<AddressBook>()
                .eq(AddressBook::getUserId, user.getId()).eq(AddressBook::getSchoolId, user.getSchoolId())
                .eq(AddressBook::getCampusId, user.getCampusId()).eq(AddressBook::getAddressStatus, 1)
                .eq(AddressBook::getDefaultFlag, 1).orderByDesc(AddressBook::getId).last("LIMIT 1"));

        String pickupDetail = stringOverride(overrides, "pickupAddressDetail", semantic.getPickupAddressDetail(), 255);
        optionalSlot(slots, normalized, "pickupAddressDetail", "取件详细地址", pickupDetail, semantic.getPickupAddressDetail(), confidence);
        String pickupCode = stringOverride(overrides, "pickupCode", semantic.getPickupCode(), 255);
        optionalSlot(slots, normalized, "pickupCode", "取件码", pickupCode, semantic.getPickupCode(), confidence);
        String deliveryDetail = stringOverride(overrides, "deliveryAddressDetail",
                firstText(semantic.getDeliveryAddressDetail(), defaultAddress == null ? null : defaultAddress.getAddressDetail()), 255);
        requiredText(slots, missing, normalized, "deliveryAddressDetail", "送达详细地址", deliveryDetail,
                semantic.getDeliveryAddressDetail(), confidence);
        String contactName = stringOverride(overrides, "contactName", firstText(semantic.getContactName(),
                stringValue(context, "defaultContactName"), defaultAddress == null ? null : defaultAddress.getContactName(), user.getRealName()), 32);
        requiredText(slots, missing, normalized, "contactName", "联系人", contactName, semantic.getContactName(), confidence);
        String contactPhone = stringOverride(overrides, "contactPhone", firstText(semantic.getContactPhone(),
                stringValue(context, "defaultContactPhone"), defaultAddress == null ? null : defaultAddress.getContactPhone(), user.getPhone()), 32);
        if (StringUtils.hasText(contactPhone) && !PHONE.matcher(contactPhone).matches()) {
            invalidSlot(slots, missing, "contactPhone", "联系电话", contactPhone, confidence);
        } else {
            requiredText(slots, missing, normalized, "contactPhone", "联系电话", contactPhone, semantic.getContactPhone(), confidence);
        }
        String item = stringOverride(overrides, "itemDescription", semantic.getItemDescription(), 255);
        requiredText(slots, missing, normalized, "itemDescription", "物品描述", item, semantic.getItemDescription(), confidence);
        String remark = stringOverride(overrides, "orderRemark", semantic.getOrderRemark(), 500);
        optionalSlot(slots, normalized, "orderRemark", "订单备注", remark, semantic.getOrderRemark(), confidence);

        BigDecimal weight = decimalOverride(overrides, "weightKg", semantic.getWeightKg());
        if (weight != null && weight.compareTo(BigDecimal.ZERO) < 0) {
            invalidSlot(slots, missing, "weightKg", "物品重量", weight, confidence);
        } else if (weight != null) {
            normalized.put("weightKg", weight);
            slots.add(slot("weightKg", "物品重量", weight, String.valueOf(semantic.getWeightKg()), confidence,
                    overridePresent(overrides, "weightKg") ? AiOrderSlotStatusEnum.CONFIRMED : AiOrderSlotStatusEnum.EXTRACTED, List.of()));
        }

        LocalDateTime expected = timeOverride(overrides, semantic.getExpectedDeliveryTimeText());
        if (expected == null) {
            missing.add("expectDeliveryTime");
            slots.add(slot("expectDeliveryTime", "期望送达时间", null, semantic.getExpectedDeliveryTimeText(), confidence,
                    AiOrderSlotStatusEnum.MISSING, List.of()));
        } else if (expected.isBefore(LocalDateTime.now().plusMinutes(aiProperties.getOrderDraft().getMinDeliveryLeadMinutes()))
                || expected.isAfter(LocalDateTime.now().plusDays(aiProperties.getOrderDraft().getMaxReservationDays()))) {
            invalidSlot(slots, missing, "expectDeliveryTime", "期望送达时间", expected, confidence);
        } else {
            normalized.put("expectDeliveryTime", expected);
            slots.add(slot("expectDeliveryTime", "期望送达时间", expected, semantic.getExpectedDeliveryTimeText(), confidence,
                    overridePresent(overrides, "expectDeliveryTime") ? AiOrderSlotStatusEnum.CONFIRMED : AiOrderSlotStatusEnum.EXTRACTED, List.of()));
        }

        String question = missing.isEmpty() ? null : "请补充或确认：" + displayName(missing.get(0));
        return AiOrderResolution.builder().normalizedOrder(normalized).slots(slots)
                .missingSlots(missing.stream().distinct().toList()).clarificationQuestion(question).build();
    }

    public void validateOverrides(Map<String, Object> overrides) {
        if (overrides == null) return;
        for (String key : overrides.keySet()) {
            if (!OVERRIDE_FIELDS.contains(key)) throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED, "不允许覆盖字段：" + key);
        }
    }

    /**
     * Confirm only permits non-pricing text fields. Values are normalized here
     * before they are copied into the ordinary order creation command.
     */
    public Map<String, Object> sanitizeFinalOverrides(Map<String, Object> overrides) {
        if (overrides == null || overrides.isEmpty()) return Map.of();
        validateOverrides(overrides);
        if (overrides.keySet().stream().anyMatch(PRICING_FIELDS::contains)) {
            throw new BusinessException(AiOrderErrorCode.DRAFT_INCOMPLETE, "计价字段已修改，请重新报价");
        }
        Map<String, Object> sanitized = new LinkedHashMap<>();
        for (String key : overrides.keySet()) {
            int maxLength = switch (key) {
                case "contactName" -> 32;
                case "orderRemark" -> 500;
                default -> 255;
            };
            String value = stringOverride(overrides, key, null, maxLength);
            if ("contactPhone".equals(key) && StringUtils.hasText(value) && !PHONE.matcher(value).matches()) {
                throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED, "contactPhone格式错误");
            }
            sanitized.put(key, value);
        }
        return sanitized;
    }

    private Match<Category> resolveCategory(SysUser user, String text, Map<String, Object> overrides) {
        Long id = longOverride(overrides, "categoryId");
        List<Category> values = id != null
                ? categoryMapper.selectList(new LambdaQueryWrapper<Category>().eq(Category::getId, id)
                    .eq(Category::getSchoolId, user.getSchoolId()).eq(Category::getCampusId, user.getCampusId())
                    .eq(Category::getCategoryStatus, 1).last("LIMIT 1"))
                : !StringUtils.hasText(text) ? List.of() : categoryMapper.selectList(new LambdaQueryWrapper<Category>()
                    .eq(Category::getSchoolId, user.getSchoolId()).eq(Category::getCampusId, user.getCampusId())
                    .eq(Category::getCategoryStatus, 1)
                    .and(w -> w.eq(Category::getCategoryName, text.trim()).or().eq(Category::getCategoryCode, text.trim())
                            .or().like(Category::getCategoryName, text.trim()))
                    .orderByAsc(Category::getSortNo).last("LIMIT " + aiProperties.getOrderDraft().getMaxCandidates()));
        return new Match<>(values, id != null);
    }

    private Match<CampusLocationDict> resolveLocation(SysUser user, String text, Map<String, Object> overrides, String field) {
        Long id = longOverride(overrides, field);
        List<CampusLocationDict> values = id != null
                ? locationMapper.selectList(new LambdaQueryWrapper<CampusLocationDict>().eq(CampusLocationDict::getId, id)
                    .eq(CampusLocationDict::getSchoolId, user.getSchoolId()).eq(CampusLocationDict::getCampusId, user.getCampusId())
                    .eq(CampusLocationDict::getLocationStatus, 1).last("LIMIT 1"))
                : !StringUtils.hasText(text) ? List.of() : locationMapper.selectList(new LambdaQueryWrapper<CampusLocationDict>()
                    .eq(CampusLocationDict::getSchoolId, user.getSchoolId()).eq(CampusLocationDict::getCampusId, user.getCampusId())
                    .eq(CampusLocationDict::getLocationStatus, 1)
                    .and(w -> w.eq(CampusLocationDict::getLocationName, text.trim())
                            .or().eq(CampusLocationDict::getLocationCode, text.trim())
                            .or().like(CampusLocationDict::getLocationName, text.trim()))
                    .orderByAsc(CampusLocationDict::getSortNo).last("LIMIT " + aiProperties.getOrderDraft().getMaxCandidates()));
        return new Match<>(values, id != null);
    }

    private void putMatch(List<AiOrderSlotVO> slots, List<String> missing, Map<String,Object> normalized,
                          String name, String display, String raw, Match<Category> match, BigDecimal confidence) {
        List<Map<String,Object>> candidates = match.values.stream().map(v -> Map.<String,Object>of(
                "categoryId", v.getId(), "categoryName", v.getCategoryName())).toList();
        if (match.values.size() == 1) {
            normalized.put(name, match.values.get(0).getId());
            slots.add(slot(name, display, match.values.get(0).getId(), raw, confidence,
                    match.confirmed ? AiOrderSlotStatusEnum.CONFIRMED : AiOrderSlotStatusEnum.EXTRACTED, candidates));
        } else {
            missing.add(name);
            slots.add(slot(name, display, null, raw, confidence,
                    match.values.isEmpty() ? AiOrderSlotStatusEnum.MISSING : AiOrderSlotStatusEnum.AMBIGUOUS, candidates));
        }
    }

    private void putLocation(List<AiOrderSlotVO> slots, List<String> missing, Map<String,Object> normalized,
                             String name, String display, String raw, Match<CampusLocationDict> match, BigDecimal confidence) {
        List<Map<String,Object>> candidates = match.values.stream().map(v -> Map.<String,Object>of(
                "locationId", v.getId(), "locationName", v.getLocationName(), "campusId", v.getCampusId(),
                "locationType", v.getLocationType())).toList();
        if (match.values.size() == 1) {
            normalized.put(name, match.values.get(0).getId());
            slots.add(slot(name, display, match.values.get(0).getId(), raw, confidence,
                    match.confirmed ? AiOrderSlotStatusEnum.CONFIRMED : AiOrderSlotStatusEnum.EXTRACTED, candidates));
        } else {
            missing.add(name);
            slots.add(slot(name, display, null, raw, confidence,
                    match.values.isEmpty() ? AiOrderSlotStatusEnum.MISSING : AiOrderSlotStatusEnum.AMBIGUOUS, candidates));
        }
    }

    private void requiredText(List<AiOrderSlotVO> slots, List<String> missing, Map<String,Object> normalized,
                              String name, String display, String value, String raw, BigDecimal confidence) {
        if (!StringUtils.hasText(value)) {
            missing.add(name); slots.add(slot(name, display, null, raw, confidence, AiOrderSlotStatusEnum.MISSING, List.of()));
        } else {
            normalized.put(name, value); slots.add(slot(name, display, value, raw, confidence,
                    AiOrderSlotStatusEnum.EXTRACTED, List.of()));
        }
    }

    private void optionalSlot(List<AiOrderSlotVO> slots, Map<String,Object> normalized, String name,
                              String display, String value, String raw, BigDecimal confidence) {
        if (StringUtils.hasText(value)) normalized.put(name, value);
        slots.add(slot(name, display, value, raw, confidence,
                StringUtils.hasText(value) ? AiOrderSlotStatusEnum.EXTRACTED : AiOrderSlotStatusEnum.MISSING, List.of()));
    }

    private void invalidSlot(List<AiOrderSlotVO> slots, List<String> missing, String name,
                             String display, Object value, BigDecimal confidence) {
        missing.add(name); slots.add(slot(name, display, value, String.valueOf(value), confidence, AiOrderSlotStatusEnum.INVALID, List.of()));
    }

    private AiOrderSlotVO slot(String name, String display, Object value, String raw, BigDecimal confidence,
                               AiOrderSlotStatusEnum status, List<Map<String,Object>> candidates) {
        return AiOrderSlotVO.builder().slotName(name).displayName(display).value(value).rawText(raw)
                .confidence(confidence).status(status.name()).candidates(candidates).build();
    }

    private String stringOverride(Map<String,Object> overrides, String key, String fallback, int max) {
        Object value = overrides == null ? null : overrides.get(key);
        String result = value == null ? fallback : value instanceof String ? (String) value : null;
        if (value != null && result == null) throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED, key + "类型错误");
        if (result != null) result = result.trim();
        if (result != null && result.length() > max) throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED, key + "过长");
        return StringUtils.hasText(result) ? result : null;
    }

    private Long longOverride(Map<String,Object> overrides, String key) {
        if (overrides == null || !overrides.containsKey(key)) return null;
        Object value = overrides.get(key);
        try {
            Long result = value instanceof Number n ? n.longValue() : Long.valueOf(String.valueOf(value));
            if (result <= 0) throw new NumberFormatException();
            return result;
        } catch (Exception exception) { throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED, key + "类型错误"); }
    }

    private BigDecimal decimalOverride(Map<String,Object> overrides, String key, BigDecimal fallback) {
        if (overrides == null || !overrides.containsKey(key)) return fallback;
        try { return new BigDecimal(String.valueOf(overrides.get(key))).setScale(2, java.math.RoundingMode.HALF_UP); }
        catch (Exception exception) { throw new BusinessException(AiOrderErrorCode.CONTENT_NOT_ALLOWED, key + "类型错误"); }
    }

    private LocalDateTime timeOverride(Map<String,Object> overrides, String fallback) {
        Object raw = overrides != null && overrides.containsKey("expectDeliveryTime")
                ? overrides.get("expectDeliveryTime") : fallback;
        return parseTime(raw == null ? null : String.valueOf(raw));
    }

    private LocalDateTime parseTime(String text) {
        if (!StringUtils.hasText(text)) return null;
        String value = text.trim();
        for (DateTimeFormatter formatter : List.of(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"),
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"), DateTimeFormatter.ISO_LOCAL_DATE_TIME)) {
            try { return LocalDateTime.parse(value, formatter); } catch (DateTimeParseException ignored) { }
        }
        Matcher matcher = HOUR.matcher(value);
        if (!matcher.find()) return null;
        int hour = Integer.parseInt(matcher.group(1));
        if ((value.contains("下午") || value.contains("晚上")) && hour < 12) hour += 12;
        int minute = matcher.group(2) == null ? 0 : Integer.parseInt(matcher.group(2));
        if (hour > 23 || minute > 59) return null;
        LocalDate date = value.contains("明天") ? LocalDate.now().plusDays(1) : LocalDate.now();
        return LocalDateTime.of(date, LocalTime.of(hour, minute));
    }

    private boolean overridePresent(Map<String,Object> overrides, String key) { return overrides != null && overrides.containsKey(key); }
    private String stringValue(Map<String,Object> map, String key) { Object v = map == null ? null : map.get(key); return v instanceof String ? (String)v : null; }
    private String firstText(String... values) { for (String value : values) if (StringUtils.hasText(value)) return value.trim(); return null; }
    private String displayName(String slot) { return Map.of("categoryId","订单分类","pickupLocationId","取件地点",
            "deliveryLocationId","送达地点","deliveryAddressDetail","送达详细地址","contactName","联系人",
            "contactPhone","联系电话","itemDescription","物品描述","expectDeliveryTime","期望送达时间").getOrDefault(slot, slot); }

    private record Match<T>(List<T> values, boolean confirmed) { }
}
