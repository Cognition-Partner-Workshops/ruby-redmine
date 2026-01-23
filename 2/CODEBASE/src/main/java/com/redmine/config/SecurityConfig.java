package com.redmine.config;

import com.redmine.security.ApiKeyAuthenticationFilter;
import com.redmine.security.RedmineAuthenticationProvider;
import com.redmine.security.SessionTokenAuthenticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {

  private final ApiKeyAuthenticationFilter apiKeyAuthenticationFilter;
  private final SessionTokenAuthenticationFilter sessionTokenAuthenticationFilter;
  private final RedmineAuthenticationProvider redmineAuthenticationProvider;

  public SecurityConfig(
      ApiKeyAuthenticationFilter apiKeyAuthenticationFilter,
      SessionTokenAuthenticationFilter sessionTokenAuthenticationFilter,
      RedmineAuthenticationProvider redmineAuthenticationProvider) {
    this.apiKeyAuthenticationFilter = apiKeyAuthenticationFilter;
    this.sessionTokenAuthenticationFilter = sessionTokenAuthenticationFilter;
    this.redmineAuthenticationProvider = redmineAuthenticationProvider;
  }

  @Bean
  public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
    http.csrf(csrf -> csrf.disable())
        .sessionManagement(
            session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            auth ->
                auth.requestMatchers(
                        "/actuator/health/**",
                        "/actuator/info",
                        "/actuator/prometheus",
                        "/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html",
                        "/demo/**")
                    .permitAll()
                    .anyRequest()
                    .authenticated())
        .authenticationProvider(redmineAuthenticationProvider)
        .addFilterBefore(
            sessionTokenAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
        .addFilterBefore(apiKeyAuthenticationFilter, SessionTokenAuthenticationFilter.class)
        .httpBasic(basic -> basic.realmName("Redmine API"));

    return http.build();
  }

  @Bean
  public AuthenticationManager authenticationManager(AuthenticationConfiguration config)
      throws Exception {
    return config.getAuthenticationManager();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }
}
