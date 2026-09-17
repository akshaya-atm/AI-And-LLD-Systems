package com.akshaya.mindclash;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class MindClashApplication {

    public static void main(String[] args) {

        SpringApplication.run(MindClashApplication.class, args);
        System.out.println("MindClash is live → http://localhost:8080");
    }

}
