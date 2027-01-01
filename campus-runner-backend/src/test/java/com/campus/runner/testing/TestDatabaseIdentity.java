package com.campus.runner.testing;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.util.UUID;

final class TestDatabaseIdentity {
    private static Path state() {
        return Path.of(System.getenv("LOCALAPPDATA"), "CampusRunner", "OrderConsistencyMySQL");
    }

    static String expectedUuid() throws Exception {
        return UUID.fromString(Files.readString(state().resolve("provisioned")).trim()).toString();
    }

    static void verify(Connection connection, String expectedUuid) throws Exception {
        try (var statement = connection.createStatement();
             var row = statement.executeQuery("""
                     SELECT DATABASE(), @@port, @@datadir, @@server_uuid, CURRENT_USER(), @@bind_address
                     """)) {
            if (!row.next() || !"campus_runner_test".equals(row.getString(1)) || row.getInt(2) != 3307
                    || !Files.isSameFile(state().resolve("data"), Path.of(row.getString(3)))
                    || !expectedUuid.equals(row.getString(4))
                    || !"campus_tx_test@127.0.0.1".equals(row.getString(5))
                    || !"127.0.0.1".equals(row.getString(6))) {
                throw new IllegalStateException("Unexpected test MySQL identity");
            }
        }
    }
}
