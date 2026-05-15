package com.example.equisplitbackend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class EquisplitBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(EquisplitBackendApplication.class, args);
        System.out.println("✅ EquiSplit Backend running on http://localhost:8080");
    }
}
