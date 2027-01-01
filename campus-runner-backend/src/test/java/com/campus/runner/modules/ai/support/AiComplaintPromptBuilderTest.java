package com.campus.runner.modules.ai.support;

import com.campus.runner.modules.ai.config.AiProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AiComplaintPromptBuilderTest {

    private final AiComplaintPromptBuilder promptBuilder =
            new AiComplaintPromptBuilder(new ObjectMapper(), new AiProperties());

    @Test
    void shouldDescribeTheValidatedJsonContract() {
        String prompt = promptBuilder.systemPrompt();

        assertThat(prompt)
                .contains("Do not use Markdown fences")
                .contains("confidence must be a JSON number between 0 and 1")
                .contains("CONTACT_USER")
                .contains("MANUAL_REVIEW")
                .contains("1=未送达")
                .contains("yyyy-MM-dd'T'HH:mm:ss");
    }
}
