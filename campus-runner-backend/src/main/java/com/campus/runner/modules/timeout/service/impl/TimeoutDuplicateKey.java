package com.campus.runner.modules.timeout.service.impl;

import java.sql.SQLException;
import org.springframework.dao.DuplicateKeyException;

/** MySQL 只给出错误码和文本。索引名不明确时保留原异常，禁止误吞编号冲突。 */
enum TimeoutDuplicateKey {
    TASK("order_timeout_task", "uk_order_rule_deleted"),
    EVENT("outbox_event", "uk_event_key_deleted");

    private final String qualified;
    private final String unqualified;

    TimeoutDuplicateKey(String table, String index) {
        qualified = " for key '" + table + "." + index + "'";
        unqualified = " for key '" + index + "'";
    }

    boolean matches(DuplicateKeyException exception) {
        if (!(exception.getMostSpecificCause() instanceof SQLException sql)
                || sql.getErrorCode() != 1062 || !"23000".equals(sql.getSQLState())) {
            return false;
        }
        String message = sql.getMessage();
        return message != null && (message.endsWith(qualified) || message.endsWith(unqualified));
    }
}
