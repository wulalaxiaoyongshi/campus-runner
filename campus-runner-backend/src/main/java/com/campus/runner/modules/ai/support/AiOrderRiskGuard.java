package com.campus.runner.modules.ai.support;

import com.campus.runner.common.exception.BusinessException;
import com.campus.runner.modules.ai.enums.AiOrderErrorCode;
import com.campus.runner.modules.risk.entity.RiskBlacklist;
import com.campus.runner.modules.risk.enums.RiskBlacklistLevelEnum;
import com.campus.runner.modules.risk.mapper.RiskBlacklistMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class AiOrderRiskGuard {
    private final RiskBlacklistMapper blacklistMapper;

    public void assertOrderAllowed(Long userId) {
        RiskBlacklist blacklist = blacklistMapper.selectActiveByActiveKey("USER:" + userId);
        if (blacklist == null) return;
        if (blacklist.getExpireTime() != null && blacklist.getExpireTime().isBefore(LocalDateTime.now())) return;
        if (RiskBlacklistLevelEnum.LIMIT.getCode().equals(blacklist.getBlacklistLevel())
                || RiskBlacklistLevelEnum.BAN.getCode().equals(blacklist.getBlacklistLevel())) {
            throw new BusinessException(AiOrderErrorCode.RISK_REJECTED);
        }
    }
}
