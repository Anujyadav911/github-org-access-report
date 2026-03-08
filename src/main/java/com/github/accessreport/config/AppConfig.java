package com.github.accessreport.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Infrastructure beans: {@link RestClient} pre-configured for GitHub REST API v3.
 */
@Configuration
public class AppConfig {

    /**
     * Creates a {@link RestClient} instance with:
     * <ul>
     *   <li>Base URL pointing at the GitHub REST API</li>
     *   <li>Bearer token authentication header</li>
     *   <li>GitHub API version header ({@code 2022-11-28})</li>
     *   <li>Configured connect / read timeouts</li>
     * </ul>
     *
     * @param properties the resolved GitHub configuration properties
     * @return a fully configured {@link RestClient}
     */
    @Bean
    public RestClient restClient(GithubProperties properties) {
        GithubProperties.Api api = properties.getApi();

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        Duration timeout = Duration.ofSeconds(api.getTimeoutSeconds());
        factory.setConnectTimeout(timeout);
        factory.setReadTimeout(timeout);

        return RestClient.builder()
                .baseUrl(api.getBaseUrl())
                .requestFactory(factory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + properties.getToken())
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .build();
    }
}
