package com.penelopec.penelopemobileapi.notification.web;

import com.penelopec.penelopemobileapi.auth.domain.UserRepository;
import com.penelopec.penelopemobileapi.notification.application.NotificationInboxService;
import com.penelopec.penelopemobileapi.notification.application.NotificationService;
import com.penelopec.penelopemobileapi.shared.security.AuthenticatedUser;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class NotificationControllerTest {

  private static final AuthenticatedUser CURRENT_USER =
    new AuthenticatedUser("ana@penelope.com", List.of());

  private final NotificationService notificationService = mock(NotificationService.class);
  private final NotificationInboxService notificationInboxService = mock(NotificationInboxService.class);
  private final UserRepository userRepository = mock(UserRepository.class);
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    SecurityContextHolder.getContext().setAuthentication(
      new UsernamePasswordAuthenticationToken(CURRENT_USER, null, List.of())
    );
    mockMvc = MockMvcBuilders
      .standaloneSetup(new NotificationController(
        notificationService,
        notificationInboxService,
        userRepository
      ))
      .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
      .build();
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void shouldSoftDeleteAuthenticatedUsersNotification() throws Exception {
    mockMvc.perform(delete("/v1/users/me/notifications/{notificationId}", 10L))
      .andExpect(status().isNoContent());

    verify(notificationInboxService).delete(CURRENT_USER.email(), 10L);
  }

  @Test
  void shouldMarkAuthenticatedUsersNotificationAsRead() throws Exception {
    mockMvc.perform(patch("/v1/users/me/notifications/{notificationId}/read", 10L))
      .andExpect(status().isNoContent());

    verify(notificationInboxService).markAsRead(CURRENT_USER.email(), 10L);
  }
}
