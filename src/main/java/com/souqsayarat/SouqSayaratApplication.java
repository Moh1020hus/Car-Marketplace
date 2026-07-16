package com.souqsayarat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class SouqSayaratApplication {

    /**
     * Starts the Spring Boot backend and enables its configured scheduled jobs.
     *
     * @param args command-line arguments forwarded to Spring Boot
     */
	public static void main(String[] args) {
		SpringApplication.run(SouqSayaratApplication.class, args);
	}

}
