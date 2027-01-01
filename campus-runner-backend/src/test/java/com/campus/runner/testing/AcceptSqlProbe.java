package com.campus.runner.testing;

import java.sql.Statement;
import java.util.function.Supplier;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.Interceptor;
import org.apache.ibatis.plugin.Intercepts;
import org.apache.ibatis.plugin.Invocation;
import org.apache.ibatis.plugin.Signature;

@Intercepts(@Signature(type=StatementHandler.class,method="update",args=Statement.class))
class AcceptSqlProbe implements Interceptor {
    interface Listener {
        void observe(String sql, Statement statement, Integer affected) throws Exception;
    }

    private final ThreadLocal<Listener> listener = new ThreadLocal<>();

    <T> T during(Listener action, Supplier<T> call) {
        listener.set(action);
        try { return call.get(); } finally { listener.remove(); }
    }

    @Override public Object intercept(Invocation call) throws Throwable {
        Listener current = listener.get();
        if (current == null) return call.proceed();
        var handler=(StatementHandler)call.getTarget();
        String sql=handler.getBoundSql().getSql().stripLeading().toLowerCase(java.util.Locale.ROOT);
        var statement=(Statement)call.getArgs()[0];
        current.observe(sql,statement,null);
        int rows=(Integer)call.proceed();
        current.observe(sql,statement,rows);
        return rows;
    }
}
