package com.campus.runner.modules.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.TableField;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;

import static org.assertj.core.api.Assertions.assertThat;

class AiComplaintAnalysisTest {

    @Test
    void shouldPersistNullWhenClearingGenerationState() throws NoSuchFieldException {
        assertAlwaysUpdate("activeGenerationKey");
        assertAlwaysUpdate("failReason");
        assertAlwaysUpdate("rawResponseExcerpt");
    }

    private void assertAlwaysUpdate(String fieldName) throws NoSuchFieldException {
        Field field = AiComplaintAnalysis.class.getDeclaredField(fieldName);
        TableField tableField = field.getAnnotation(TableField.class);

        assertThat(tableField).isNotNull();
        assertThat(tableField.updateStrategy()).isEqualTo(FieldStrategy.ALWAYS);
    }
}
