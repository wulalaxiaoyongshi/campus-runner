package com.campus.runner.testing;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import static org.junit.jupiter.api.Assertions.*;

class AcceptConditionControlTest extends IntegrationTestBase {
    enum Policy { C0, C1, C2 }
    @Autowired JdbcTemplate db;
    @Autowired TransactionTemplate tx;

    private String fresh() {
        String id=UUID.randomUUID().toString();
        db.update("INSERT INTO it_accept_control(id) VALUES (?)",id);
        return id;
    }
    private int readEligible(String id) {
        var row=db.queryForMap("SELECT version,status,pay_status,fund_status,runner_id FROM it_accept_control WHERE id=?",id);
        for(String col:List.of("status","pay_status","fund_status")) assertEquals(1,row.get(col));
        assertNull(row.get("runner_id"));
        return (Integer)row.get("version");
    }
    private int assign(Policy policy,String id,int runner,int version) {
        String update="UPDATE it_accept_control SET runner_id=?,status=2,version=version+1 WHERE id=?";
        if(policy==Policy.C0) return db.update(update,runner,id);
        update+=" AND status=1 AND pay_status=1 AND fund_status=1 AND runner_id IS NULL";
        if(policy==Policy.C1) return db.update(update,runner,id);
        return db.update(update+" AND version=?",runner,id,version);
    }
    private static void waitFor(CountDownLatch latch) {
        try { assertTrue(latch.await(15,TimeUnit.SECONDS),"control timed out"); }
        catch(InterruptedException ex) { Thread.currentThread().interrupt(); throw new IllegalStateException(ex); }
    }

    @ParameterizedTest @EnumSource(Policy.class)
    void competingOwners(Policy policy) throws Exception {
        String id=fresh();
        var bothRead=new CountDownLatch(2);
        var firstCommitted=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var futures=Stream.of(1,2).map(runner->pool.submit(()->{
                int affected=tx.execute(status->{
                    int old=readEligible(id);
                    assertEquals(0,old);
                    bothRead.countDown();
                    waitFor(bothRead);
                    if(runner==2) waitFor(firstCommitted);
                    return assign(policy,id,runner,old);
                });
                if(runner==1) firstCommitted.countDown();
                return affected;
            })).toList();
            assertEquals(1,futures.getFirst().get(20,TimeUnit.SECONDS));
            int second=futures.getLast().get(20,TimeUnit.SECONDS);
            var end=db.queryForMap("SELECT runner_id,version,status FROM it_accept_control WHERE id=?",id);
            System.out.printf("CONTROL owners policy=%s id=%s affected=[1,%d] final=%s%n",policy,id,second,end);
            assertEquals(policy==Policy.C0?1:0,second);
            assertEquals(policy==Policy.C0?2L:1L,end.get("runner_id"));
            assertEquals(1+second,end.get("version"));
            assertEquals(2,end.get("status"));
        }
    }

    @ParameterizedTest @EnumSource(Policy.class)
    void interveningEdit(Policy policy) {
        String id=fresh();
        var edit=new TransactionTemplate(tx.getTransactionManager());
        edit.setPropagationBehavior(org.springframework.transaction.TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        int affected=tx.execute(status->{
            int old=readEligible(id);
            edit.executeWithoutResult(other->assertEquals(1,db.update("UPDATE it_accept_control SET note=1,version=version+1 WHERE id=?",id)));
            return assign(policy,id,1,old);
        });
        var end=db.queryForMap("SELECT runner_id,version,status,note FROM it_accept_control WHERE id=?",id);
        System.out.printf("CONTROL edit policy=%s id=%s affected=%d final=%s%n",policy,id,affected,end);
        assertEquals(policy==Policy.C2?0:1,affected);
        assertEquals(policy==Policy.C2?null:1L,end.get("runner_id"));
        assertEquals(1+affected,end.get("version"));
        assertEquals(1+affected,end.get("status"));
        assertEquals(1,end.get("note"));
    }
}
