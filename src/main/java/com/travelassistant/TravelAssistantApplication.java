package com.travelassistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** Application entry point for the walking skeleton. */
@SpringBootApplication
@EnableScheduling
public class TravelAssistantApplication {

  public static void main(String[] args) {
    SpringApplication.run(TravelAssistantApplication.class, args);
  }
}
