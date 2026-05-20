package com.campus.runner.common.handler;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.campus.runner.common.auth.LoginUser;
import com.campus.runner.common.auth.LoginUserContext;
import lombok.extern.slf4j.Slf4j;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * MyBatis-Plus 自动填充处理器。
 *
 * 对应 v1.1 数据库设计中的公共字段：
 * 1. create_time
 * 2. update_time
 * 3. create_user
 * 4. update_user
 *
 *
 * 后续接入 Sa-Token 后，需要从 LoginUserContext 中取当前用户 ID。
 */
@Slf4j
@Component
public class MybatisPlusMetaObjectHandler implements MetaObjectHandler {

    /**
     * 插入数据时自动填充。
     */
    @Override
    public void insertFill(MetaObject metaObject) {
        LocalDateTime now = LocalDateTime.now();

        this.strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        this.strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);

        // 当前阶段没有登录上下文，先用 0 表示系统创建。
        Long currentUserId = this.getCurrentUserId();
        this.strictInsertFill(metaObject, "createUser", Long.class, currentUserId);
        this.strictInsertFill(metaObject, "updateUser", Long.class, currentUserId);
    }



    /**
     * 更新数据时自动填充。
     */
    @Override
    public void updateFill(MetaObject metaObject) {
        this.strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());

        // 当前阶段没有登录上下文，先用 0 表示系统更新。
        this.strictUpdateFill(metaObject, "updateUser", Long.class, 0L);
    }
    private Long getCurrentUserId() {
        try {
            // 尝试从你之前写的 ThreadLocal 储物柜里拿人
            LoginUser loginUser = LoginUserContext.get();
            if (loginUser != null && loginUser.getUserId() != null) {
                return loginUser.getUserId();
            }
        } catch (Exception e) {
            log.warn("自动填充时获取当前用户信息异常", e);
        }
        // 兜底机制：如果是系统定时任务、或者项目刚启动时操作数据库（此时没有 HTTP 请求，也就没有 Token）
        // 则降级返回 0L，代表“系统级操作”
        return 0L;
    }
}
