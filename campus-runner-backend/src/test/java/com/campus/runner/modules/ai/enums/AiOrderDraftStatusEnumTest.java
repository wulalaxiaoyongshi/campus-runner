package com.campus.runner.modules.ai.enums;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiOrderDraftStatusEnumTest {

    @Test
    void enforcesDraftStateTransitions() {
        assertThat(AiOrderDraftStatusEnum.canClarify("NEED_CLARIFICATION")).isTrue();
        assertThat(AiOrderDraftStatusEnum.canClarify("QUOTED")).isTrue();
        assertThat(AiOrderDraftStatusEnum.canQuote("READY_FOR_QUOTE")).isTrue();
        assertThat(AiOrderDraftStatusEnum.canConfirm("QUOTED")).isTrue();

        assertThat(AiOrderDraftStatusEnum.canDelete("PARSING")).isFalse();
        assertThat(AiOrderDraftStatusEnum.canDelete("CONFIRMED")).isFalse();
        assertThat(AiOrderDraftStatusEnum.canDelete("FAILED")).isTrue();
    }
}
