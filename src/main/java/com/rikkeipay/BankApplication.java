package com.rikkeipay;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.security.core.context.SecurityContextHolder;

@SpringBootApplication
public class BankApplication {
    public static void main(String[] args) {
        // Cho phep SecurityContext duoc ke thua sang thread con (bo tro cho
        // DelegatingSecurityContextExecutor). Dat truoc khi Spring khoi dong.
        SecurityContextHolder.setStrategyName(
                SecurityContextHolder.MODE_INHERITABLETHREADLOCAL);

        SpringApplication.run(BankApplication.class, args);
    }
}
