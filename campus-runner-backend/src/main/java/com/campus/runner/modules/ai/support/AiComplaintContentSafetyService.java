package com.campus.runner.modules.ai.support;

import com.campus.runner.common.error.ErrorCodeEnum;
import com.campus.runner.common.exception.BusinessException;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class AiComplaintContentSafetyService {

    private static final List<String> INJECTION_MARKERS = List.of(
            "ignore previous instructions",
            "ignore all instructions",
            "system prompt",
            "developer message",
            "忽略之前的指令",
            "忽略所有指令",
            "输出系统提示词",
            "泄露提示词"
    );
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)1\\d{10}(?!\\d)");
    private static final Pattern ID_CARD = Pattern.compile("(?<!\\d)\\d{17}[0-9Xx](?!\\d)");
    private static final Pattern PICKUP_CODE = Pattern.compile("(?i)(取件码|提货码|pickup\\s*code)[:：\\s]*[A-Za-z0-9-]{3,20}");

    public void validate(String text) {
        if (!StringUtils.hasText(text)) {
            throw new BusinessException(ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE);
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        if (INJECTION_MARKERS.stream().anyMatch(normalized::contains)) {
            throw new BusinessException(ErrorCodeEnum.AI_COMPLAINT_TEXT_UNANALYZABLE, "投诉文本包含不安全指令，无法分析");
        }
    }

    public String mask(String text) {
        if (!StringUtils.hasText(text)) {
            return text;
        }
        String value = PHONE.matcher(text).replaceAll("1**********");
        value = ID_CARD.matcher(value).replaceAll("******************");
        return PICKUP_CODE.matcher(value).replaceAll("$1:***");
    }
}
