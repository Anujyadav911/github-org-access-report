package com.github.accessreport.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * Configures a bounded thread pool dedicated to outbound GitHub API calls.
 *
 * <p>Using a dedicated executor decouples GitHub I/O threads from the Tomcat
 * request-handling thread pool and allows fine-grained control over concurrency
 * to avoid triggering GitHub's secondary (abuse-detection) rate limits.</p>
 */
@Configuration
public class AsyncConfig {

    /**
     * Thread pool used by {@link com.github.accessreport.service.GithubApiService}
     * when fetching repository collaborators in parallel.
     *
     * <p>Pool sizing:
     * <ul>
     *   <li><b>Core / max pool size</b> – equal to
     *       {@code github.api.max-concurrent-requests} (default 20).
     *       All threads are I/O bound so a larger-than-CPU count is intentional.</li>
     *   <li><b>Queue capacity</b> – 500, providing a buffer when all threads
     *       are active during bursts.</li>
     * </ul>
     * </p>
     *
     * @param properties the resolved GitHub configuration properties
     * @return initialised executor bean
     */
    @Bean
    public ThreadPoolTaskExecutor githubApiExecutor(GithubProperties properties) {
        int concurrency = properties.getApi().getMaxConcurrentRequests();

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(concurrency);
        executor.setMaxPoolSize(concurrency);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("github-api-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(60);
        executor.initialize();
        return executor;
    }
}
