package com.example.edgecachingfun;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EdgeCachingFunApplication {

    public static void main(String[] args) {
        SpringApplication.run(EdgeCachingFunApplication.class, args);
    }
}
