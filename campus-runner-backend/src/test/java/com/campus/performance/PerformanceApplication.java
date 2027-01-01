package com.campus.performance;

import com.campus.runner.common.auth.LoginUserContextInterceptor;
import com.campus.runner.common.exception.GlobalExceptionHandler;
import com.campus.runner.common.filter.TraceIdFilter;
import com.campus.runner.common.handler.MybatisPlusMetaObjectHandler;
import com.campus.runner.common.id.SnowflakeIdGenerator;
import com.campus.runner.config.AppDefaultProperties;
import com.campus.runner.config.BusinessClockConfig;
import com.campus.runner.config.MybatisPlusConfig;
import com.campus.runner.config.RedisConfig;
import com.campus.runner.config.SaTokenConfig;
import com.campus.runner.infrastructure.wechat.WxLoginClient;
import com.campus.runner.infrastructure.wechat.WxSessionDTO;
import com.campus.runner.modules.auth.controller.app.AppAuthController;
import com.campus.runner.modules.auth.service.impl.AppAuthServiceImpl;
import com.campus.runner.modules.dispatch.cache.DispatchCacheService;
import com.campus.runner.modules.dispatch.cache.DispatchRedisKeyBuilder;
import com.campus.runner.modules.dispatch.config.DispatchProperties;
import com.campus.runner.modules.dispatch.service.impl.DispatchRecommendationLifecycleServiceImpl;
import com.campus.runner.modules.eta.cache.EtaCacheService;
import com.campus.runner.modules.eta.cache.EtaRedisKeyBuilder;
import com.campus.runner.modules.eta.config.EtaProperties;
import com.campus.runner.modules.eta.outbox.EtaOutboxEventWriter;
import com.campus.runner.modules.eta.service.impl.EtaFeedbackServiceImpl;
import com.campus.runner.modules.eta.service.impl.EtaRecalculateEventServiceImpl;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.campus.runner.modules.order.controller.AppOrderController;
import com.campus.runner.modules.order.controller.AppRunnerOrderController;
import com.campus.runner.modules.order.controller.AppRunnerOrderHallController;
import com.campus.runner.modules.order.service.impl.AppOrderServiceImpl;
import com.campus.runner.modules.order.service.impl.AppRunnerOrderServiceImpl;
import com.campus.runner.modules.timeout.service.impl.OrderTimeoutTaskCreateServiceImpl;
import com.campus.runner.modules.timeout.service.impl.OutboxEventCreateServiceImpl;
import com.campus.runner.modules.timeout.support.TimeoutNoGenerator;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.transaction.ConfigurableTransactionManager;
import org.springframework.transaction.TransactionExecution;
import org.springframework.transaction.TransactionExecutionListener;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;

// Test classpath only. Deliberately no component scan, schedulers, AI or messaging clients.
@Configuration
@EnableAutoConfiguration(excludeName = "org.apache.rocketmq.spring.autoconfigure.RocketMQAutoConfiguration")
@MapperScan("com.campus.runner.modules.*.mapper")
@Import({
        com.campus.runner.modules.order.admission.AdmissionConfiguration.class,
        AppAuthController.class,
        AppAuthServiceImpl.class,
        AppDefaultProperties.class,
        LoginUserContextInterceptor.class,
        SaTokenConfig.class,
        GlobalExceptionHandler.class,
        TraceIdFilter.class,
        MybatisPlusConfig.class,
        MybatisPlusMetaObjectHandler.class,
        RedisConfig.class,
        AppOrderController.class,
        AppRunnerOrderController.class,
        AppRunnerOrderHallController.class,
        AppOrderServiceImpl.class,
        AppRunnerOrderServiceImpl.class,
        IdempotentService.class,
        OrderTimeoutTaskCreateServiceImpl.class,
        OutboxEventCreateServiceImpl.class,
        TimeoutNoGenerator.class,
        SnowflakeIdGenerator.class,
        EtaOutboxEventWriter.class,
        EtaProperties.class,
        EtaRecalculateEventServiceImpl.class,
        DispatchRecommendationLifecycleServiceImpl.class,
        EtaFeedbackServiceImpl.class,
        EtaCacheService.class,
        DispatchCacheService.class,
        EtaRedisKeyBuilder.class,
        DispatchRedisKeyBuilder.class,
        DispatchProperties.class,
        BusinessClockConfig.class
})
public class PerformanceApplication {
    @Bean
    @org.springframework.boot.autoconfigure.condition.ConditionalOnProperty(name="a0.trace",havingValue="1")
    CreationErrors creationErrors() { return new CreationErrors(); }

    @org.aspectj.lang.annotation.Aspect
    static class CreationErrors {
        @org.aspectj.lang.annotation.AfterThrowing(
                pointcut="execution(* com.campus.runner.modules.order.service.AppOrderService+.createOrder(..))",
                throwing="failure")
        public synchronized void record(org.aspectj.lang.JoinPoint call, Throwable failure) {
            var dto = (com.campus.runner.modules.order.dto.OrderCreateDTO)call.getArgs()[0];
            String id = dto.getRequestId();
            if (id == null || !id.matches("[0-9a-f]{32}")) return;
            int errno = 0;
            String state = "-";
            for (Throwable t=failure; t!=null; t=t.getCause()) {
                if (t instanceof java.sql.SQLException sql) {
                    errno = sql.getErrorCode();
                    state = sql.getSQLState();
                    break;
                }
            }
            try {
                Files.writeString(Path.of(System.getenv("A0_RUN"),"creation-errors.tsv"),
                        id+"\t"+errno+"\t"+state+"\n", java.nio.file.StandardOpenOption.CREATE,
                        java.nio.file.StandardOpenOption.APPEND);
            } catch (java.io.IOException ex) {
                System.err.println("Creation error audit unavailable");
            }
        }
    }
    private static boolean dualTunnel() {
        return "closeout".equals(System.getenv("A0_SUITE")) || "queue".equals(System.getenv("A0_SUITE"));
    }

    public static void main(String[] args) throws Exception {
        String seed = System.getenv("A0_SEED");
        if (args.length != 0 || seed == null || !seed.matches("[0-9a-f]{32}")) {
            throw new IllegalStateException("Use the isolated A0 launcher");
        }
        var env = new StandardEnvironment();
        String schema = System.getenv().getOrDefault("A0_SCHEMA", "campus_runner_perf");
        String redisDb = System.getenv().getOrDefault("A0_REDISDB", "0");
        if (!(schema.equals("campus_runner_perf") && redisDb.equals("0"))
                && !(schema.matches("perf74[a-f0-9]{8}[abh]") && redisDb.matches("[1-9]|1[0-5]"))) {
            throw new IllegalStateException("Unknown experiment");
        }
        var sources = env.getPropertySources();
        sources.remove("systemProperties");
        sources.remove("systemEnvironment");
        if (System.getenv("A0_ARM") != null) {
            if ("queue".equals(System.getenv("A0_SUITE"))) {
                sources.addFirst(new MapPropertySource("queue", Map.of(
                        "campus.accept.max-waiters", System.getenv("A0_WAITERS"),
                        "campus.accept.wait-ms", System.getenv("A0_WAIT_MS"),
                        "logging.level.com.campus.runner.modules.order.admission.AcceptAdmission", "DEBUG")));
            }
            String arm = System.getenv("A0_ARM");
            if (!arm.matches("A[0-3]") || !schema.startsWith("perf74")) throw new IllegalStateException();
            sources.addFirst(new MapPropertySource("admission", Map.of(
                    "campus.accept.lock", arm.equals("A1") || arm.equals("A3"),
                    "campus.accept.batch-recommendations", "true".equals(System.getenv("A0_BATCH")),
                    "campus.accept.sentinel", arm.equals("A2") || arm.equals("A3"),
                    "campus.accept.semaphore", arm.equals("A2") || arm.equals("A3"),
                    "campus.accept.permits", System.getenv("A0_PERMITS"),
                    "campus.accept.timeout-ms", System.getenv("A0_TIMEOUT"),
                    "campus.accept.lease-ms", System.getenv("A0_LEASE"),
                    "campus.accept.qps", System.getenv("A0_QPS"),
                    "campus.accept.inflight", System.getenv("A0_INFLIGHT"))));
        }
        sources.addFirst(new MapPropertySource("isolatedA0", Map.of(
                "spring.config.location", "classpath:/application-performance.yml",
                "spring.profiles.active", "performance",
                "a0.trace", System.getenv().getOrDefault("A0_TRACE","0"),
                "a0.schema", schema, "a0.redisdb", redisDb,
                "A0_DB", System.getenv("A0_DB"), "A0_CACHE", System.getenv("A0_CACHE"))));
        var app = new SpringApplication(PerformanceApplication.class);
        app.setEnvironment(env);
        app.setAddCommandLineProperties(false);
        app.addInitializers(context -> {
            var e = context.getEnvironment();
            if (dualTunnel()) {
                // Only Redisson gets the second pinned tunnel. Sa-Token stays on Lettuce.
                context.addBeanFactoryPostProcessor(factory -> {
                    var lock = new org.springframework.boot.autoconfigure.data.redis.RedisProperties();
                    lock.setHost("127.0.0.1");
                    lock.setPort(16382);
                    lock.setDatabase(Integer.parseInt(redisDb));
                    lock.setUsername("campus_perf");
                    lock.setPassword(System.getenv("A0_CACHE"));
                    factory.getBeanDefinition("acceptRedis").getConstructorArgumentValues()
                            .addIndexedArgumentValue(0, lock);
                });
            }
            if (!"127.0.0.1".equals(e.getProperty("server.address"))
                    || !"8088".equals(e.getProperty("server.port"))
                    || !e.getRequiredProperty("spring.datasource.url").startsWith("jdbc:mysql://127.0.0.1:13307/"+schema+"?")
                    || !redisDb.equals(e.getProperty("spring.data.redis.database"))
                    || !"127.0.0.1".equals(e.getProperty("spring.data.redis.host"))
                    || !"16380".equals(e.getProperty("spring.data.redis.port"))
                    || !"false".equals(e.getProperty("spring.flyway.enabled"))) {
                throw new IllegalStateException("Unsafe profile");
            }
        });
        try (var ctx = app.run()) {
            var db = ctx.getBean(JdbcTemplate.class);
            String uuid = db.queryForObject("SELECT @@server_uuid WHERE DATABASE()=? AND @@hostname='campus-perf-mysql'", String.class, schema);
            String marker = ctx.getBean(StringRedisTemplate.class).opsForValue().get("a0:identity");
            if (!System.getenv("A0_UUID").equals(uuid) || !System.getenv("A0_MARK").equals(marker)) {
                throw new IllegalStateException("Forwarded resource identity mismatch");
            }
            Path dir = Path.of(System.getenv("A0_RUN"));
            boolean closeout = dualTunnel();
            var faults = new java.util.concurrent.ConcurrentLinkedQueue<String>();
            if (closeout) {
                var redisson = ctx.getBean(org.redisson.api.RedissonClient.class);
                if (!System.getenv("A0_MARK").equals(redisson.getBucket("a0:identity").get())
                        || !redisson.getConfig().useSingleServer().getAddress().endsWith(":16382"))
                    throw new IllegalStateException("Unexpected competition Redis");
                com.alibaba.csp.sentinel.slots.statistic.StatisticSlotCallbackRegistry.addExitCallback(
                        "closeout", (context, resource, count, arguments) -> {
                            if (!"campus.accept.lock".equals(resource.getName())) return;
                            Throwable cause = context.getCurEntry().getError();
                            if (cause == null) return;
                            StringBuilder trace = new StringBuilder().append(System.currentTimeMillis());
                            for (int i=0; cause!=null && i<6; i++,cause=cause.getCause()) {
                                trace.append(" ").append(cause.getClass().getName());
                                java.util.Arrays.stream(cause.getStackTrace()).limit(4)
                                        .forEach(frame -> trace.append(" ").append(frame));
                            }
                            faults.add(trace.toString());
                        });
            }
            if ("1".equals(System.getenv("A0_TRACE"))) {
                ctx.getBean(CreationErrors.class);
                var registry=ctx.getBean(MeterRegistry.class);
                var entered=registry.counter("a0.accept.begun");
                var committed=registry.counter("a0.accept.committed");
                var rolled=registry.counter("a0.accept.rolled");
                ctx.getBean(ConfigurableTransactionManager.class).addListener(new TransactionExecutionListener() {
                    private boolean accept(TransactionExecution tx, Throwable error) {
                        return error==null && tx.isNewTransaction() &&
                                (AppRunnerOrderServiceImpl.class.getName()+".acceptOrder").equals(tx.getTransactionName());
                    }
                    public void afterBegin(TransactionExecution tx, Throwable error) {
                        if (accept(tx,error)) entered.increment();
                    }
                    public void afterCommit(TransactionExecution tx, Throwable error) {
                        if (accept(tx,error)) committed.increment();
                    }
                    public void afterRollback(TransactionExecution tx, Throwable error) {
                        if (accept(tx,error)) rolled.increment();
                    }
                });
                for (Class<?> type : new Class<?>[]{OrderTimeoutTaskCreateServiceImpl.class,
                        OutboxEventCreateServiceImpl.class,com.campus.runner.modules.timeout.mapper.OutboxEventMapper.class,
                        com.campus.runner.modules.timeout.mapper.OrderTimeoutTaskMapper.class}) {
                    Path location = Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
                    if (!Files.isSameFile(location,Path.of(System.getenv("A0_CLASSES")))) {
                        throw new IllegalStateException("Unexpected task implementation");
                    }
                    Files.writeString(dir.resolve(type.getSimpleName()+".source"),location.toString());
                }
            }
            Files.createFile(dir.resolve("ready"));
            long deadline = System.nanoTime() + ("1".equals(System.getenv("A0_BASELINE")) ? 3600L : 900L) * 1_000_000_000L;
            while (System.nanoTime() < deadline && !Files.exists(dir.resolve("stop"))) {
                if (closeout) {
                    for (String trace; (trace=faults.poll())!=null; )
                        Files.writeString(dir.resolve("lock-errors.txt"),trace+"\n",
                                java.nio.file.StandardOpenOption.CREATE,java.nio.file.StandardOpenOption.APPEND);
                    // Paired, isolated cache/SQL checks only, after all measured windows.
                    for (var mode : new String[]{"legacy","batch"}) {
                        if (!Files.exists(dir.resolve(mode+".request")) || Files.exists(dir.resolve(mode+".ready"))) continue;
                        var target = org.springframework.test.util.AopTestUtils.getUltimateTargetObject(
                                ctx.getBean(AppRunnerOrderServiceImpl.class));
                        org.springframework.test.util.ReflectionTestUtils.setField(target,"batchRecommendations", mode.equals("batch"));
                        Files.createFile(dir.resolve(mode+".ready"));
                    }
                }
                Thread.sleep(300);
            }
        }
    }

    @Bean
    WxLoginClient syntheticWechat() {
        return code -> {
            String prefix = System.getenv("A0_SEED");
            String suffix = "1".equals(System.getenv("A0_BASELINE")) ? "[or][0-9]{1,3}" : "[oab]";
            if (!code.matches(prefix + suffix)) {
                throw new IllegalArgumentException("Unknown A0 identity");
            }
            return WxSessionDTO.builder().openid("a0-" + code).build();
        };
    }
}
