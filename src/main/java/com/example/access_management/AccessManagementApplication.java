package com.example.access_management;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class AccessManagementApplication {

	public static void main(String[] args) {
		SpringApplication.run(AccessManagementApplication.class, args);
	}

}
