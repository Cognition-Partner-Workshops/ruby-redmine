package com.redmine.security;

import com.redmine.model.entity.User;
import com.redmine.repository.UserRepository;
import java.util.Collections;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

@Component
public class RedmineAuthenticationProvider implements AuthenticationProvider {

  private final UserRepository userRepository;
  private final AuthenticationService authenticationService;

  public RedmineAuthenticationProvider(
      UserRepository userRepository, AuthenticationService authenticationService) {
    this.userRepository = userRepository;
    this.authenticationService = authenticationService;
  }

  @Override
  public Authentication authenticate(Authentication authentication) throws AuthenticationException {
    String login = authentication.getName();
    String password = authentication.getCredentials().toString();

    User user = userRepository.findByLogin(login).orElse(null);

    AuthenticationResult result =
        authenticationService.authenticateWithPassword(user, password, null, null);

    if (result.isFailure()) {
      String errorMessage = result.getErrorMessage();
      if (errorMessage != null && errorMessage.contains("locked")) {
        throw new LockedException(errorMessage);
      }
      throw new BadCredentialsException(
          errorMessage != null ? errorMessage : "Invalid credentials");
    }

    User authenticatedUser = result.getUser();
    return new UsernamePasswordAuthenticationToken(
        authenticatedUser,
        null,
        Collections.singletonList(
            new SimpleGrantedAuthority(authenticatedUser.isAdmin() ? "ROLE_ADMIN" : "ROLE_USER")));
  }

  @Override
  public boolean supports(Class<?> authentication) {
    return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
  }
}
