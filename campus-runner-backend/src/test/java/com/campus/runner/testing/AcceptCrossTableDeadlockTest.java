package com.campus.runner.testing;

import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.*;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.sql.Connection;

@Import(AcceptCrossTableDeadlockTest.Config.class)
class AcceptCrossTableDeadlockTest extends AcceptDeadlockFixture {
    @Autowired PlanProbe plan;
    @Override void selectControl(String mode) { plan.hint.set(mode.replace("-primary", "")); }
    @Override void clearControl() { plan.hint.remove(); }

    @TestConfiguration
    static class Config {
        @Bean PlanProbe planProbe(SqlSessionFactory factory) {
            var p=new PlanProbe();
            factory.getConfiguration().addInterceptor(p);
            return p;
        }
    }
    @Intercepts(@Signature(type=StatementHandler.class,method="prepare",args={Connection.class,Integer.class}))
    static class PlanProbe implements Interceptor {
        final ThreadLocal<String> hint=new ThreadLocal<>();
        @Override public Object intercept(Invocation call) throws Throwable {
            var sql=((StatementHandler)call.getTarget()).getBoundSql();
            String statement=sql.getSql().stripLeading();
            if(hint.get()!=null && statement.startsWith("UPDATE idempotent_record") && statement.contains("SET process_status = 1")) {
                String target = "UPDATE idempotent_record FORCE INDEX (uk_idempotent_key)";
                if (!statement.startsWith(target)) throw new IllegalStateException("Unexpected markSuccess SQL");
                String table = "UPDATE idempotent_record";
                String historical = hint.get().equals("optimizer") ? table : table + " FORCE INDEX (" + hint.get() + ")";
                SystemMetaObject.forObject(sql).setValue("sql", historical + statement.substring(target.length()));
            }
            return call.proceed();
        }
    }

    @ParameterizedTest @ValueSource(strings={"optimizer","idx_process_status","uk_idempotent_key","optimizer-primary","idx_process_status-primary"})
    void sameOrder(String mode) throws Exception {
        compete(mode);
    }
}
