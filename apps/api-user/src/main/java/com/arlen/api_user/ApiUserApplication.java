package com.arlen.api_user;

import com.arlen.weberror.GlobalExceptionHandler;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import org.springframework.boot.persistence.autoconfigure.EntityScan;

import org.springframework.context.annotation.Import;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@Import(GlobalExceptionHandler.class)
@EntityScan("com.arlen.persistence.entity")
@EnableJpaRepositories(basePackages = "com.arlen.persistence.repository")
public class ApiUserApplication {

    public static void main(String[] args) {
        SpringApplication.run(ApiUserApplication.class, args);
    }
}
