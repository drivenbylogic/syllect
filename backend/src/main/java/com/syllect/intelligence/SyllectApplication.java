package com.syllect.intelligence;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SyllectApplication {

    public static void main(String[] args) {
        SpringApplication.run(SyllectApplication.class, args);
    }
}
