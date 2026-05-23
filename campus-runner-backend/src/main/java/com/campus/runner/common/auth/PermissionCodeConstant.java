package com.campus.runner.common.auth;

/**
 * 权限码常量。
 *
 * 作用：
 * 1. 统一维护管理端和小程序端权限码。
 * 2. 避免业务代码中散落魔法字符串。
 * 3. 管理端权限码必须和 admin_permission.permission_code 保持一致。
 */
public final class PermissionCodeConstant {

    private PermissionCodeConstant() {
    }

    /**
     * 超级管理员通配权限。
     *
     * Sa-Token 看到 * 时，表示拥有全部权限。
     */
    public static final String ALL = "*";

    /**
     * 管理端权限码。
     *
     * 这些权限码要写入你的 admin_permission.permission_code 字段。
     */
    public static final class Admin {
        //私有构造器，这是一个只用来装常量的纯工具类，禁止任何人 new 出它的对象
        private Admin() {
        }

        public static final String DASHBOARD_VIEW = "dashboard:view";

        public static final String USER_LIST = "user:list";
        public static final String USER_DETAIL = "user:detail";
        public static final String USER_DISABLE = "user:disable";

        public static final String RUNNER_LIST = "runner:list";
        public static final String RUNNER_AUDIT = "runner:audit";
        public static final String RUNNER_FREEZE = "runner:freeze";

        public static final String ORDER_LIST = "order:list";
        public static final String ORDER_DETAIL = "order:detail";
        public static final String ORDER_INTERVENE = "order:intervene";

        public static final String CATEGORY_MANAGE = "category:manage";
        public static final String NOTICE_MANAGE = "notice:manage";
        public static final String COMPLAINT_HANDLE = "complaint:handle";

        public static final String WALLET_LIST = "wallet:list";
        public static final String WALLET_FLOW_LIST = "wallet-flow:list";

        public static final String WITHDRAW_LIST = "withdraw:list";
        public static final String WITHDRAW_AUDIT = "withdraw:audit";

        public static final String SYSTEM_CONFIG_MANAGE = "system-config:manage";

        /**
         * 清理管理员权限缓存的权限。
         *
         * 后面 AdminPermissionController 会用到。
         */
        public static final String PERMISSION_CACHE_CLEAR = "permission:cache:clear";

        /**
         * Admin RBAC：后台管理员、角色、权限管理。
         *
         * 注意：
         * 这些权限码必须和 admin_permission.permission_code 完全一致。
         */
        public static final String ADMIN_LIST = "admin:list";
        public static final String ADMIN_CREATE = "admin:create";
        public static final String ADMIN_STATUS = "admin:status";
        public static final String ADMIN_ROLE_UPDATE = "admin:role:update";

        public static final String ROLE_LIST = "role:list";
        public static final String ROLE_CREATE = "role:create";

        public static final String PERMISSION_LIST = "permission:list";

        public static final String ROLE_PERMISSION_UPDATE = "role:permission:update";
    }

    /**
     * 小程序端权限码。
     *
     * 第一版小程序端不走复杂 RBAC。
     * 小程序端根据 sys_user.user_status 和 runner_status 计算权限。
     */
    public static final class App {

        private App() {
        }

        /**
         * 普通登录用户基础权限。
         */
        public static final String USER_BASE = "app:user:base";

        /**
         * 发布订单权限。
         */
        public static final String ORDER_CREATE = "app:order:create";

        /**
         * 查看自己的订单权限。
         */
        public static final String ORDER_VIEW = "app:order:view";

        /**
         * 查看自己的钱包权限。
         */
        public static final String WALLET_VIEW = "app:wallet:view";

        /**
         * 跑腿员接单权限。
         */
        public static final String RUNNER_ORDER_ACCEPT = "app:runner:order:accept";

        /**
         * 跑腿员操作订单权限，例如取件、送达。
         */
        public static final String RUNNER_ORDER_OPERATE = "app:runner:order:operate";

        /**
         * 跑腿员提现权限。
         */
        public static final String RUNNER_WITHDRAW = "app:runner:withdraw";
    }
}