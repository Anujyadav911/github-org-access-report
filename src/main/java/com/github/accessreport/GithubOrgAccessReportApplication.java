package com.github.accessreport;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;

/**
 * Entry point for the GitHub Organization Access Report service.
 *
 * <p>This application authenticates with GitHub and exposes a REST API
 * that reports which users have access to which repositories within a
 * given GitHub organization.</p>
 */
@SpringBootApplication
@EnableCaching
public class GithubOrgAccessReportApplication {

    public static void main(String[] args) {
        SpringApplication.run(GithubOrgAccessReportApplication.class, args);
    }
}
