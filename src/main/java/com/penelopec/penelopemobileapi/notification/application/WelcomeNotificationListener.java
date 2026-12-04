package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.auth.domain.UserRegisteredEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
@Slf4j
public class WelcomeNotificationListener {

  private final NotificationService notificationService;

  @Async("notificationTaskExecutor")
  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void handleUserRegistered(UserRegisteredEvent event) {
    log.info("Creating welcome notification for user: {}", event.getUserId());
    try {
      notificationService.createWelcomeNotification(event.getUserId(), event.getName());
    } catch (Exception e) {
      log.error("Failed to create welcome notification for user: {}", event.getUserId(), e);
    }
  }
}