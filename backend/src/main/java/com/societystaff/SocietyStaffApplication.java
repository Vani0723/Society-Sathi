package com.societystaff;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

import java.util.TimeZone;

@SpringBootApplication
@EnableScheduling
public class SocietyStaffApplication {

    public static void main(String[] args) {
        // Gate entry/exit times must match local wall-clock time.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        SpringApplication.run(SocietyStaffApplication.class, args);
    }
}
