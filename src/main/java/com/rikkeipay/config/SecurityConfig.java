package com.rikkeipay.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Cấu hình Spring Security tối giản để có một user thật trong SecurityContext,
 * phục vụ minh chứng: audit log lấy được tên user ở thread bất đồng bộ.
 *
 * Dùng HTTP Basic + 1 user in-memory (teller/123456) cho gọn.
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().authenticated())
                .httpBasic(basic -> {});
        return http.build();
    }

    @Bean
    public InMemoryUserDetailsManager userDetailsManager() {
        UserDetails teller = User.withDefaultPasswordEncoder()
                .username("teller")
                .password("123456")
                .roles("TELLER")
                .build();
        return new InMemoryUserDetailsManager(teller);
    }
}
