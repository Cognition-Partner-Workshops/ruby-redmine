package com.redmine;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@SpringBootApplication
@EnableAsync
public class RedmineApplication {

  public static void main(String[] args) {
    SpringApplication.run(RedmineApplication.class, args);
  }
}
