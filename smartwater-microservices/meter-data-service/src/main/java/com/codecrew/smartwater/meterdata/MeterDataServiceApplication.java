package com.codecrew.smartwater.meterdata;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication(scanBasePackages = {
        "com.codecrew.smartwater.meterdata",
        "com.codecrew.smartwater.common"
})
@EnableDiscoveryClient
@EnableScheduling
public class MeterDataServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MeterDataServiceApplication.class, args);
    }
}