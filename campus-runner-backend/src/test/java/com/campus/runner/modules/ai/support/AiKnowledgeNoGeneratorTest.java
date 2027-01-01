package com.campus.runner.modules.ai.support;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class AiKnowledgeNoGeneratorTest {

    @Test
    void vectorPointIdShouldBeAStableUuid() {
        String first = AiKnowledgeNoGenerator.vectorPointId(2L, 2L, 1);
        String second = AiKnowledgeNoGenerator.vectorPointId(2L, 2L, 1);

        assertEquals(first, second);
        assertEquals(first, UUID.fromString(first).toString());
    }

    @Test
    void vectorPointIdShouldChangeWithChunkIdentity() {
        String firstChunk = AiKnowledgeNoGenerator.vectorPointId(2L, 2L, 1);
        String secondChunk = AiKnowledgeNoGenerator.vectorPointId(2L, 2L, 2);
        String anotherVersion = AiKnowledgeNoGenerator.vectorPointId(2L, 3L, 1);

        assertNotEquals(firstChunk, secondChunk);
        assertNotEquals(firstChunk, anotherVersion);
    }
}
