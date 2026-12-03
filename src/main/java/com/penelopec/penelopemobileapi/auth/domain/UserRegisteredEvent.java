package com.penelopec.penelopemobileapi.auth.domain;

import org.springframework.context.ApplicationEvent;

public class UserRegisteredEvent extends ApplicationEvent {

  private final Long userId;
  private final String name;
  private final String email;

  public UserRegisteredEvent(Object source, Long userId, String name, String email) {
    super(source);
    this.userId = userId;
    this.name = name;
    this.email = email;
  }

  public Long getUserId() { return userId; }
  public String getName() { return name; }
  public String getEmail() { return email; }
}