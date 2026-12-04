package com.penelopec.penelopemobileapi.notification.web;

import com.penelopec.penelopemobileapi.notification.application.DeviceTokenService;
import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.shared.security.AuthenticatedUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/v1/devices")
@RequiredArgsConstructor
@Validated
@Tag(name = "Device Tokens", description = "Gerenciamento de tokens de push (Expo)")
public class DeviceTokenController {

  private final DeviceTokenService deviceTokenService;

  @PostMapping
  @Operation(summary = "Registrar ou atualizar token de push do dispositivo")
  public ResponseEntity<Void> registerToken(
    @AuthenticationPrincipal AuthenticatedUser user,
    @Valid @RequestBody RegisterDeviceTokenRequest request) {
    deviceTokenService.registerToken(user.email(), request.expoPushToken(), request.platform());
    return ResponseEntity.noContent().build();
  }

  @DeleteMapping("/{token}")
  @Operation(summary = "Remover token de push do dispositivo")
  public ResponseEntity<Void> unregisterToken(
    @AuthenticationPrincipal AuthenticatedUser user,
    @PathVariable("token") @NotBlank String expoPushToken) {
    deviceTokenService.unregisterToken(user.email(), expoPushToken);
    return ResponseEntity.noContent().build();
  }

  @GetMapping
  @Operation(summary = "Listar tokens de push do usuário autenticado")
  public ResponseEntity<List<DeviceTokenResponse>> getTokens(
    @AuthenticationPrincipal AuthenticatedUser user) {
    List<DeviceToken> tokens = deviceTokenService.getUserTokens(user.email());
    List<DeviceTokenResponse> response = tokens.stream()
      .map(t -> new DeviceTokenResponse(t.getExpoPushToken(), t.getPlatform().name(), t.isActive(), t.getLastSeenAt()))
      .toList();
    return ResponseEntity.ok(response);
  }

  public record RegisterDeviceTokenRequest(
    @NotBlank String expoPushToken,
    @NotNull String platform
  ) {}

  public record DeviceTokenResponse(
    String expoPushToken,
    String platform,
    boolean active,
    java.time.Instant lastSeenAt
  ) {}
}