package com.ts3stats;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class Ts3MonitorApplication {
    public static void main(String[] args) {
        SpringApplication.run(Ts3MonitorApplication.class, args);
    }
}