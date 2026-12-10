package com.typeverse;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class TypeverseApplication {

	public static void main(String[] args) {
		SpringApplication.run(TypeverseApplication.class, args);
	}

}
