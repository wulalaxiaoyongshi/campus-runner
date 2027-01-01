package com.campus.runner.modules.order.admission;

import io.micrometer.core.instrument.MeterRegistry;
import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.client.codec.StringCodec;
import org.redisson.config.Config;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.data.redis.RedisProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.*;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.web.servlet.HandlerExceptionResolver;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.config.annotation.*;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AdmissionProperties.class)
public class AdmissionConfiguration {
    @Bean(destroyMethod = "shutdown")
    @ConditionalOnProperty(name="campus.accept.lock", havingValue="true")
    RedissonClient acceptRedis(RedisProperties redis, AdmissionProperties p) {
        if (redis.getUrl()!=null || redis.getCluster()!=null || redis.getSentinel()!=null
                || redis.getSsl().getBundle()!=null) {
            throw new IllegalStateException("Configure standalone Redis host/port for accept lock");
        }
        Config config = new Config();
        config.setCodec(StringCodec.INSTANCE).setThreads(2).setNettyThreads(2);
        config.useSingleServer()
                .setAddress((redis.getSsl().isEnabled() ? "rediss://" : "redis://")
                        + redis.getHost() + ":" + redis.getPort())
                .setDatabase(redis.getDatabase()).setUsername(redis.getUsername()).setPassword(redis.getPassword())
                .setConnectTimeout(p.getTimeoutMs()).setTimeout(p.getTimeoutMs()).setRetryAttempts(0)
                .setConnectionMinimumIdleSize(2).setConnectionPoolSize(12)
                .setSubscriptionConnectionMinimumIdleSize(1).setSubscriptionConnectionPoolSize(2);
        return Redisson.create(config);
    }

    @Bean
    AcceptAdmission admission(AdmissionProperties p, ObjectProvider<RedissonClient> redis, MeterRegistry metrics) {
        return new AcceptAdmission(p, p.isLock() ? redis.getObject() : null, metrics);
    }

    @Bean
    WebMvcConfigurer acceptLimits(AdmissionProperties p, MeterRegistry metrics) {
        AcceptTraffic traffic = p.isSentinel() ? new AcceptTraffic(p, metrics) : null;
        return new WebMvcConfigurer() {
            @Override
            public void addInterceptors(InterceptorRegistry registry) {
                if (traffic != null) registry.addInterceptor(traffic).order(-100);
            }

            @Override
            public void extendHandlerExceptionResolvers(java.util.List<HandlerExceptionResolver> resolvers) {
                if (!p.isLock() && !p.isSentinel() && !p.isSemaphore()) return;
                resolvers.add(0, (request, response, handler, error) -> {
                    if (!(error instanceof RedisConnectionFailureException) || !AcceptTraffic.handles(handler)
                            || response.isCommitted()) return null;
                    metrics.counter("accept.session.or.cache.unavailable").increment();
                    try {
                        AcceptTraffic.reject(response,48006,"登录或缓存服务暂时不可用，请稍后再试");
                        return new ModelAndView();
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                });
            }
        };
    }
}
