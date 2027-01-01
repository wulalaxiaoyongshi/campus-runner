package com.campus.performance;

import java.sql.DriverManager;

// One established connection, including round trip and result consumption.
public class LatencyProbe {
    public static void main(String[] args) throws Exception {
        long id = Long.parseLong(args[0]);
        try (var c = DriverManager.getConnection("jdbc:mysql://127.0.0.1:13307/campus_runner_perf?sslMode=DISABLED&allowPublicKeyRetrieval=true&socketTimeout=5000",
                "campus_perf", System.getenv("A0_DB")); var s = c.createStatement()) {
            try (var r = s.executeQuery("SELECT @@server_uuid")) {
                if (!r.next() || !System.getenv("A0_UUID").equals(r.getString(1))) throw new IllegalStateException();
            }
            for (String type : new String[]{"ping", "detail"}) {
                String sql = type.equals("ping") ? "SELECT 1" :
                        "SELECT id,user_id,order_status,pay_status,fund_status,version FROM campus_order WHERE deleted=0 AND id=" + id;
                for (int i=0;i<31;i++) {
                    long start = System.nanoTime();
                    try (var r = s.executeQuery(sql)) {
                        if (!r.next()) throw new IllegalStateException();
                        r.getLong(1);
                    }
                    System.out.println(type + "," + i + "," + (System.nanoTime()-start)/1e6);
                }
            }
        }
    }
}
