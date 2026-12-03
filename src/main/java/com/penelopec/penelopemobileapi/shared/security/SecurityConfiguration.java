package com.penelopec.penelopemobileapi.shared.security;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfiguration {

  @Bean
  public SecurityFilterChain securityFilterChain(
    HttpSecurity http,
    SecurityProperties securityProperties,
    BearerTokenAuthenticationFilter bearerTokenAuthenticationFilter) throws Exception {
    String[] publicPaths = securityProperties.publicPaths().toArray(String[]::new);
    System.out.println("Public paths configured: " + java.util.Arrays.toString(publicPaths));
    return http
      .cors(Customizer.withDefaults())
      // A API é stateless e autentica por token Bearer, sem cookies de sessão sujeitos a CSRF.
      .csrf(AbstractHttpConfigurer::disable)
      .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
      .authorizeHttpRequests(authorize -> authorize
        .requestMatchers(HttpMethod.GET, "/v1/advertisements", "/v1/advertisements/**").permitAll()
        .requestMatchers("/api/auth/**", "/v1/auth/**").permitAll()
        .requestMatchers("/api/actuator/**").permitAll()
        .requestMatchers("/v1/property-search/**").authenticated()
        .requestMatchers(publicPaths).permitAll()
        .anyRequest().authenticated()
      )
      .addFilterBefore(bearerTokenAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
      .build();
  }

  @Bean
  public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }
}
