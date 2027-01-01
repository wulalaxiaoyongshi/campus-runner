package com.campus.runner.testing;

import com.campus.runner.modules.timeout.mq.DelayMessagePublisher;
import com.campus.runner.modules.timeout.mq.DelayMessageSendResult;
import org.apache.rocketmq.common.message.MessageExt;
import org.apache.ibatis.executor.statement.StatementHandler;
import org.apache.ibatis.plugin.*;
import org.apache.ibatis.reflection.SystemMetaObject;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Supplier;

class TimeoutPublisherHarness implements DelayMessagePublisher {
    final Queue<MessageExt> deliveries = new ConcurrentLinkedQueue<>();
    final java.util.concurrent.ConcurrentMap<String,Integer> sends=new java.util.concurrent.ConcurrentHashMap<>();
    boolean failNext;

    @Override public DelayMessageSendResult sendDeliverTimeMessage(String topic,String tag,String keys,String body,LocalDateTime due) {
        sends.merge(keys,1,Integer::sum);
        if(failNext){failNext=false;throw new IllegalStateException("test send failure");}
        var msg=new MessageExt();
        msg.setTopic(topic); msg.setTags(tag); msg.setKeys(keys); msg.setMsgId(UUID.randomUUID().toString());
        msg.setBody(body.getBytes(StandardCharsets.UTF_8));
        deliveries.add(msg);
        return DelayMessageSendResult.builder().messageId(msg.getMsgId()).topic(topic).keys(keys).sendStatus("SEND_OK").build();
    }

    // Retain the production status and due-time predicates, adding only fixture scope.
    @Intercepts(@Signature(type=StatementHandler.class,method="prepare",args={Connection.class,Integer.class}))
    static class SqlProbe implements Interceptor {
        private final ThreadLocal<Long> scanEvent=new ThreadLocal<>();
        private final ThreadLocal<List<String>> reads=new ThreadLocal<>();
        void scan(long id,Runnable action){
            scanEvent.set(id);
            try {action.run();} finally {scanEvent.remove();}
        }
        <T> T observe(List<String> statements,Supplier<T> action){
            reads.set(statements);
            try{return action.get();}finally{reads.remove();}
        }
        @Override public Object intercept(Invocation call) throws Throwable{
            var bound=((StatementHandler)call.getTarget()).getBoundSql();
            String sql=bound.getSql();
            String lower=sql.toLowerCase(Locale.ROOT);
            if(reads.get()!=null && lower.stripLeading().startsWith("select") && lower.contains("from campus_order "))
                reads.get().add(sql);
            if(scanEvent.get()!=null && lower.contains("from outbox_event") && lower.contains("order by")){
                int pos=lower.lastIndexOf("order by");
                SystemMetaObject.forObject(bound).setValue("sql",sql.substring(0,pos)+" AND id = "+scanEvent.get()+" "+sql.substring(pos));
            }
            return call.proceed();
        }
    }
}
