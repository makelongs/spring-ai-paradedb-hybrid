package com.example.ai.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

@Slf4j
@Configuration
public class SearchThreadPoolConfig {

    private static final String SEARCH_THREAD_NAME_PREFIX = "hybrid-search-";

    /**
     * 在线混合检索线程池（I/O 密集型）。
     * 每次 search() 提交 2 个异步任务（向量 + BM25），瓶颈在 PG 连接池
     * （HikariCP 默认 maximum-pool-size=10）。线程数略大于连接数即可，
     * 过多线程只会争抢连接、增加上下文切换开销。
     */
    @Bean("hybridSearchExecutor")
    public ThreadPoolTaskExecutor hybridSearchExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(8);
        executor.setMaxPoolSize(16);
        executor.setQueueCapacity(64);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix(SEARCH_THREAD_NAME_PREFIX);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.initialize();
        log.info("hybridSearchExecutor initialized | core=8 max=16 queue=64");
        return executor;
    }

    /**
     * 检索对比线程池
     */
    @Bean("compareExecutor")
    public ThreadPoolTaskExecutor compareExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(4);
        executor.setMaxPoolSize(8);
        executor.setQueueCapacity(16);
        executor.setKeepAliveSeconds(60);
        executor.setThreadNamePrefix("search-compare-");
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);
        executor.initialize();
        log.info("compareExecutor initialized | core=4 max=8 queue=16");
        return executor;
    }
}
