package com.campus.runner.testing;

import org.junit.jupiter.api.Test;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import com.campus.runner.modules.admin.mapper.AdminUserMapper;
import com.campus.runner.modules.idempotent.dto.AdminIdempotentPageQueryDTO;
import com.campus.runner.modules.idempotent.service.AdminIdempotentService;
import com.campus.runner.modules.idempotent.service.impl.AdminIdempotentServiceImpl;
import static org.junit.jupiter.api.Assertions.*;

@Import({ProductionAcceptPlanTest.AdminConfig.class, AdminIdempotentServiceImpl.class})
class ProductionAcceptPlanTest extends AcceptDeadlockFixture {
    @TestConfiguration
    @MapperScan(basePackageClasses=AdminUserMapper.class)
    static class AdminConfig {}
    @Autowired AdminIdempotentService adminService;
    @Autowired com.campus.runner.modules.idempotent.mapper.IdempotentRecordMapper records;

    @Test void terminalAndDeletedRowsRejectCompletion() {
        beans.autowireBean(h);
        var key = "PLAN:" + h.uuid();
        h.tx.executeWithoutResult(status -> {
            assertEquals(1, records.tryInsert(key, 1, 1L, null, "fixture",
                    java.time.LocalDateTime.now().plusHours(1), 1L));
            assertEquals(1, records.markSuccess(key, "{}", 1L));
            assertEquals(0, records.markSuccess(key, "{\"changed\":true}", 1L));
            assertEquals("{}", h.db.queryForObject("SELECT response_body FROM idempotent_record WHERE idempotent_key=?", String.class, key));
            assertEquals(1, h.db.update("UPDATE idempotent_record SET deleted=id,process_status=0 WHERE idempotent_key=?", key));
            assertEquals(0, records.markSuccess(key, "{\"changed\":true}", 1L));
            status.setRollbackOnly();
        });
    }

    @Test void productionMapper() throws Exception {
        compete("production");
    }

    @Test void primaryOrderWait() throws Exception {
        compete("production-primary");
    }

    @Test void administratorFindsCommittedSnapshotByStatus() {
        beans.autowireBean(h);
        var f=h.paid(1);
        var runner=f.runners().getFirst();
        h.accept(f,runner);
        long id=h.number("SELECT id FROM idempotent_record WHERE idempotent_key=?",runner.key(f.order()));
        String password = new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().encode(h.uuid());
        long admin=h.tx.execute(status -> OrderFixture.insert(h.db,
                "INSERT INTO admin_user(username,password,real_name,super_admin_flag) VALUES (?,?,'Plan test',1)",
                h.uuid(),password));
        var query=new AdminIdempotentPageQueryDTO();
        query.setIdempotentKey(runner.key(f.order()));
        cn.dev33.satoken.context.mock.SaTokenContextMockUtil.setMockContext(()->{
            com.campus.runner.common.auth.StpKit.ADMIN.login(admin);
            query.setProcessStatus(0);
            assertTrue(adminService.pageIdempotentRecords(query).getRecords().isEmpty());
            query.setProcessStatus(1);
            var records=adminService.pageIdempotentRecords(query).getRecords();
            assertEquals(1,records.size());
            assertEquals(id,records.getFirst().getRecordId());
            assertEquals(1,records.getFirst().getProcessStatus());
        });
    }
}
