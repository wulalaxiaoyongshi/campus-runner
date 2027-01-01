package com.campus.runner.testing;

import com.campus.runner.modules.idempotent.enums.IdempotentBizTypeEnum;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.sql.DataSource;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.*;

class TransactionEnvironmentSmokeTest extends IntegrationTestBase {
    @Autowired DataSource pool;
    @Autowired TransactionTemplate transactions;
    @Autowired JdbcTemplate jdbc;
    @Autowired IdempotentService service;
    @Autowired ObjectMapper json;

    record Receipt(String reference) {}

    @Test
    void smoke01IndependentDatabase() throws Exception {
        try (var connection = pool.getConnection()) {
            TestDatabaseIdentity.verify(connection, TestDatabaseIdentity.expectedUuid());
        }
        System.out.println("SMOKE01 " + jdbc.queryForMap("""
                SELECT VERSION() AS version,DATABASE() AS db,@@port AS port,@@datadir AS datadir,
                       @@server_uuid AS uuid,@@SESSION.transaction_isolation AS isolation_level
                """));
    }

    @Test
    void smoke02BusinessUniqueIndex() {
        assertEquals("InnoDB", jdbc.queryForObject("""
                SELECT engine FROM information_schema.tables
                WHERE table_schema=DATABASE() AND table_name='idempotent_record'
                """, String.class));
        assertEquals(List.of("1:idempotent_key:0:BTREE"), jdbc.queryForList("""
                SELECT CONCAT(seq_in_index,':',column_name,':',non_unique,':',index_type)
                FROM information_schema.statistics WHERE table_schema=DATABASE()
                  AND table_name='idempotent_record' AND index_name='uk_idempotent_key' ORDER BY seq_in_index
                """, String.class));
    }

    @Test
    void smoke03CommittedSnapshot() throws Exception {
        String key = key("03");
        Receipt expected = new Receipt(key);
        assertEquals(expected, execute(key, () -> expected));
        assertStored(key, expected);
    }

    @Test
    void smoke04ReplaySkipsCallback() throws Exception {
        String key = key("04");
        AtomicInteger calls = new AtomicInteger();
        Receipt first = execute(key, () -> new Receipt("execution-" + calls.incrementAndGet()));
        Receipt replay = execute(key, () -> {
            calls.incrementAndGet();
            throw new AssertionError("Replay re-entered the callback");
        });
        assertEquals(1, calls.get());
        assertEquals(first, replay);
        assertStored(key, replay);
    }

    @Test
    void smoke05PlaceholderRollsBack() {
        failAfterInsert(key("05"));
    }

    @Test
    void smoke06RolledBackKeyCanCommit() throws Exception {
        String key = key("06");
        failAfterInsert(key);
        Receipt expected = new Receipt("retry-" + key);
        assertEquals(expected, execute(key, () -> expected));
        assertStored(key, expected);
    }

    private void failAfterInsert(String key) {
        var failure = new IllegalStateException("synthetic callback failure");
        assertSame(failure, assertThrows(IllegalStateException.class, () -> execute(key, () -> {
            assertEquals(0, jdbc.queryForObject(
                    "SELECT process_status FROM idempotent_record WHERE idempotent_key=?", Integer.class, key));
            throw failure;
        })));
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        int rows = jdbc.queryForObject("SELECT COUNT(*) FROM idempotent_record WHERE idempotent_key=?", Integer.class, key);
        assertEquals(0, rows);
        System.out.printf("rollback key=%s processingInside=0 rowsAfter=%d%n", key, rows);
    }

    private Receipt execute(String key, Supplier<Receipt> callback) {
        assertTrue(AopUtils.isAopProxy(service));
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        return transactions.execute(status -> service.execute(key, IdempotentBizTypeEnum.CREATE_ORDER.getCode(),
                null, null, requestHash(), null, 0L, Receipt.class, callback));
    }

    private static String requestHash() {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest("phase-one".getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void assertStored(String key, Receipt receipt) throws Exception {
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
        var row = jdbc.queryForMap("""
                SELECT process_status,response_body,request_hash FROM idempotent_record WHERE idempotent_key=?
                """, key);
        assertEquals(1, ((Number) row.get("process_status")).intValue());
        assertEquals(requestHash(), row.get("request_hash"));
        assertEquals(receipt, json.readValue((String) row.get("response_body"), Receipt.class));
        System.out.printf("commit key=%s status=%s response=%s%n", key, row.get("process_status"), row.get("response_body"));
    }

    private static String key(String scenario) {
        return "smoke:" + scenario + ":" + UUID.randomUUID();
    }
}
