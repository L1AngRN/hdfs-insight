package com.example.hdfsmanager;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class HdfsManagerApplication {

    public static void main(String[] args) {
        SpringApplication.run(HdfsManagerApplication.class, args);
    }
}
