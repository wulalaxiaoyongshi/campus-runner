package com.campus.runner.testing;

import com.baomidou.mybatisplus.extension.spring.MybatisSqlSessionFactoryBean;
import com.campus.runner.modules.idempotent.mapper.IdempotentRecordMapper;
import com.campus.runner.modules.idempotent.service.IdempotentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.apache.ibatis.session.SqlSessionFactory;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Connection;
import java.util.Arrays;

@SpringBootTest(classes = IntegrationTestBase.TestConfig.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = "spring.config.location=classpath:/application-test.yml")
@ActiveProfiles("test")
public abstract class IntegrationTestBase {

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement
    @MapperScan(basePackageClasses = IdempotentRecordMapper.class)
    @Import(IdempotentService.class)
    static class TestConfig {
        @Bean(destroyMethod = "close")
        HikariDataSource dataSource(Environment environment) throws Exception {
            if (!Arrays.equals(environment.getActiveProfiles(), new String[]{"test"})) {
                throw new IllegalStateException("Only the test profile is permitted");
            }
            String uuid = TestDatabaseIdentity.expectedUuid();
            String password = System.getenv("TX_TEST_MYSQL_PASSWORD");
            if (password == null || password.isBlank()) {
                throw new IllegalStateException("Run TestMySQL.ps1 Env in the launching shell");
            }
            HikariConfig config = new HikariConfig();
            config.setJdbcUrl("jdbc:mysql://127.0.0.1:3307/campus_runner_test?sslMode=DISABLED&allowPublicKeyRetrieval=true&connectTimeout=3000");
            config.setUsername("campus_tx_test");
            config.setPassword(password);
            config.setMaximumPoolSize(environment.getRequiredProperty("transaction-test.maximum-pool-size", Integer.class));
            config.setPoolName("TransactionSmoke");
            HikariDataSource pool = new HikariDataSource(config);
            try (Connection connection = pool.getConnection()) {
                TestDatabaseIdentity.verify(connection, uuid);
                return pool;
            } catch (Exception ex) {
                pool.close();
                throw ex;
            }
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(HikariDataSource pool) throws Exception {
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(pool);
            var global = com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils.defaults();
            global.setMetaObjectHandler(new com.campus.runner.common.handler.MybatisPlusMetaObjectHandler());
            factory.setGlobalConfig(global);
            return factory.getObject();
        }

        @Bean
        JdbcTransactionManager transactionManager(HikariDataSource pool) {
            return new JdbcTransactionManager(pool);
        }

        @Bean
        TransactionTemplate transactions(JdbcTransactionManager manager) {
            return new TransactionTemplate(manager);
        }

        @Bean
        JdbcTemplate jdbcTemplate(HikariDataSource pool) {
            return new JdbcTemplate(pool);
        }

        @Bean
        ObjectMapper objectMapper() {
            return new ObjectMapper().findAndRegisterModules();
        }
    }
}
