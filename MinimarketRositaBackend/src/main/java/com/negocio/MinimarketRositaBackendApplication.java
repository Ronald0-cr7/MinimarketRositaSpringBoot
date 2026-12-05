package com.negocio;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MinimarketRositaBackendApplication {

    public static void main(String[] args) {
        SpringApplication.run(
                MinimarketRositaBackendApplication.class, args);
    }
}