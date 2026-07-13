package com.souqsayarat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SouqSayaratApplication {

	public static void main(String[] args) {
		SpringApplication.run(SouqSayaratApplication.class, args);
	}

}
