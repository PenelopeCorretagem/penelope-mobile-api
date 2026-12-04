package com.penelopec.penelopemobileapi.notification.web;

import com.penelopec.penelopemobileapi.auth.domain.UserRepository;
import com.penelopec.penelopemobileapi.notification.application.NotificationInboxService;
import com.penelopec.penelopemobileapi.notification.application.NotificationService;
import com.penelopec.penelopemobileapi.shared.core.collections.Page;
import com.penelopec.penelopemobileapi.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/v1/users/me/notifications")
@RequiredArgsConstructor
@Validated
@Tag(name = "Notifications", description = "Caixa de entrada de notificações do usuário")
public class NotificationController {

  private final NotificationService notificationService;
  private final NotificationInboxService notificationInboxService;
  private final UserRepository userRepository;

  private Long currentUserId(AuthenticatedUser user) {
    return userRepository.findByEmail(user.email())
      .map(u -> u.getId())
      .orElseThrow();
  }

  @GetMapping
  @Operation(summary = "Listar notificações do usuário (paginado, mais recentes primeiro)")
  public ResponseEntity<Page<NotificationService.NotificationResponse>> findInbox(
    @AuthenticationPrincipal AuthenticatedUser user,
    @RequestParam(defaultValue = "0") @Min(0) int page,
    @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    Page<NotificationService.NotificationResponse> result = notificationService.findInbox(user.email(), page, size);
    return ResponseEntity.ok(result);
  }

  @GetMapping("/unread-count")
  @Operation(summary = "Contar notificações não lidas")
  public ResponseEntity<UnreadCountResponse> countUnread(@AuthenticationPrincipal AuthenticatedUser user) {
    long count = notificationService.countUnread(user.email());
    return ResponseEntity.ok(new UnreadCountResponse(count));
  }

  @PatchMapping("/{notificationId}/read")
  @Operation(summary = "Marcar notificação como lida")
  public ResponseEntity<Void> markAsRead(
    @AuthenticationPrincipal AuthenticatedUser user,
    @PathVariable("notificationId") @NotNull Long notificationId) {
    notificationInboxService.markAsRead(user.email(), notificationId);
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping("/{notificationId}")
  @Operation(summary = "Excluir notificação do usuário")
  public ResponseEntity<Void> delete(
    @AuthenticationPrincipal AuthenticatedUser user,
    @PathVariable("notificationId") @NotNull Long notificationId) {
    notificationInboxService.delete(user.email(), notificationId);
    return ResponseEntity.noContent().build();
  }

  @PatchMapping("/read-all")
  @Operation(summary = "Marcar todas as notificações como lidas")
  public ResponseEntity<Void> markAllAsRead(@AuthenticationPrincipal AuthenticatedUser user) {
    notificationService.markAllAsRead(user.email());
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/preferences")
  @Operation(summary = "Obter preferências de notificação do usuário")
  public ResponseEntity<NotificationService.NotificationPreferenceResponse> getPreferences(
    @AuthenticationPrincipal AuthenticatedUser user) {
    return ResponseEntity.ok(notificationService.getPreferences(user.email()));
  }

  @PutMapping("/preferences")
  @Operation(summary = "Atualizar preferências de notificação do usuário")
  public ResponseEntity<NotificationService.NotificationPreferenceResponse> updatePreferences(
    @AuthenticationPrincipal AuthenticatedUser user,
    @Valid @RequestBody NotificationService.NotificationPreferenceRequest request) {
    return ResponseEntity.ok(notificationService.updatePreferences(user.email(), request));
  }

  public record UnreadCountResponse(long count) {}

  // --- Test endpoints (dev only) ---
  @PostMapping("/test/new-property/{advertisementId}")
  @Operation(summary = "[DEV] Criar notificação de novo imóvel para o usuário atual")
  public ResponseEntity<Void> testNewProperty(
    @AuthenticationPrincipal AuthenticatedUser user,
    @PathVariable("advertisementId") @NotNull Long advertisementId) {
    notificationService.createNewPropertyNotification(currentUserId(user), advertisementId, "Teste Novo Imóvel");
    return ResponseEntity.ok().build();
  }

  @PostMapping("/test/suggestion/{advertisementId}")
  @Operation(summary = "[DEV] Criar notificação de sugestão para o usuário atual")
  public ResponseEntity<Void> testSuggestion(
    @AuthenticationPrincipal AuthenticatedUser user,
    @PathVariable("advertisementId") @NotNull Long advertisementId) {
    notificationService.createSuggestionNotification(currentUserId(user), advertisementId, "Teste Sugestão");
    return ResponseEntity.ok().build();
  }
}