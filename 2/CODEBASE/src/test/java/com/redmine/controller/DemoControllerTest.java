package com.redmine.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DemoControllerTest {

  @Autowired private MockMvc mockMvc;

  @Test
  void healthEndpoint_returnsOk() throws Exception {
    mockMvc
        .perform(get("/demo/health"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("UP"))
        .andExpect(jsonPath("$.application").exists())
        .andExpect(jsonPath("$.timestamp").exists());
  }

  @Test
  void errorModelEndpoint_returnsOk() throws Exception {
    mockMvc
        .perform(get("/demo/error-model"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.description").exists())
        .andExpect(jsonPath("$.success_response").exists())
        .andExpect(jsonPath("$.list_response").exists())
        .andExpect(jsonPath("$.error_response").exists());
  }

  @Test
  void routingEndpoint_returnsOk() throws Exception {
    mockMvc
        .perform(get("/demo/routing"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.service").value("spring-boot"))
        .andExpect(jsonPath("$.routing_info.pattern").value("strangler-fig"));
  }
}
