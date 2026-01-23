package com.redmine.security;

import com.redmine.model.entity.User;
import com.redmine.repository.UserRepository;
import java.util.Collections;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class RedmineAuthenticationProvider implements AuthenticationProvider {

  private static final Logger log = LoggerFactory.getLogger(RedmineAuthenticationProvider.class);

  private final UserRepository userRepository;

  public RedmineAuthenticationProvider(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    String login = authentication.getName();
    String password = authentication.getCredentials().toString();

    User user =
        userRepository
            .findByLogin(login)
            .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

    if (!user.isActive()) {
      throw new BadCredentialsException("User account is not active");
    }

    if (!user.checkPassword(password)) {
      log.warn("Authentication failed for user: {}", login);
      throw new BadCredentialsException("Invalid credentials");
    }

    MDC.put("userId", String.valueOf(user.getId()));
    log.debug("Authenticated user {} via HTTP Basic", login);

    return new UsernamePasswordAuthenticationToken(
        user,
        null,
        Collections.singletonList(
            new SimpleGrantedAuthority(user.isAdmin() ? "ROLE_ADMIN" : "ROLE_USER")));
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
  }
}
