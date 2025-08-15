package my.code.ordersservice.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

@Configuration
@EnableAsync
@Slf4j
public class AsyncConfig {

    @Bean(name = "orderProcessingExecutor")
    public Executor orderProcessingExecutor() {
        log.info("Initializing orderProcessingExecutor");
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("OrderProcessing-");
        executor.setRejectedExecutionHandler((r, e) -> {
            log.error("Task rejected in orderProcessingExecutor: queue capacity exceeded");
            throw new RejectedExecutionException("Task rejected: queue capacity exceeded");
        });
        executor.initialize();
        return executor;
    }
}