package ru.machinemonitor;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class MachineMonitorApplication {
    public static void main(String[] args) {
        SpringApplication.run(MachineMonitorApplication.class, args);
    }
}
