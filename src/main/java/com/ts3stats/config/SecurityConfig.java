package com.ts3stats.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Value("${app.admin.username}")
    private String adminUser;

    @Value("${app.admin.password}")
    private String adminPass;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) {
        http
                .csrf(AbstractHttpConfigurer::disable) // Disable CSRF for simplicity
                .authorizeHttpRequests(auth -> auth
                        // --- PUBLIC PAGES (No Login Required) ---
                        .requestMatchers("/", "/index", "/error").permitAll()
                        .requestMatchers("/users", "/profile/**").permitAll()
                        .requestMatchers("/heatmap", "/geo", "/graph", "/versus", "/timemachine", "/channels").permitAll()
                        .requestMatchers("/api/**").permitAll() // Allow API calls for charts/oracle

                        // --- STATIC RESOURCES (CSS, JS, Images) ---
                        .requestMatchers("/css/**", "/js/**", "/images/**", "/webjars/**", "/favicon.ico").permitAll()

                        // --- ADMIN ONLY (Login Required) ---
                        .requestMatchers("/admin/**").hasRole("ADMIN")

                        // Catch-all: anything else requires authentication
                        .anyRequest().authenticated()
                )
                .formLogin(form -> form
                        .loginPage("/login")
                        .defaultSuccessUrl("/admin", true) // Go to admin after login
                        .permitAll()
                )
                .logout(logout -> logout
                        .logoutUrl("/logout")
                        .logoutSuccessUrl("/")
                        .permitAll()
                );

        return http.build();
    }

    @Bean
    public UserDetailsService userDetailsService() {
        UserDetails admin = User.withDefaultPasswordEncoder()
                .username(adminUser)
                .password(adminPass)
                .roles("ADMIN")
                .build();

        return new InMemoryUserDetailsManager(admin);
    }
}