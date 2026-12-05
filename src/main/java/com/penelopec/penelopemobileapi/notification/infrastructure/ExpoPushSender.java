package com.penelopec.penelopemobileapi.notification.infrastructure;

import com.penelopec.penelopemobileapi.notification.config.NotificationProperties;
import com.penelopec.penelopemobileapi.notification.domain.PushSender;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.shared.core.exception.InfrastructureException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class ExpoPushSender implements PushSender {

  private static final String EXPO_PUSH_URL = "https://exp.host/--/api/v2/push/send";
  private static final String EXPO_RECEIPTS_URL = "https://exp.host/--/api/v2/push/getReceipts";
  private static final String NOTIFICATION_CHANNEL_ID = "penelope_notifications_v2";
  private static final String NOTIFICATION_SOUND = "notification_sound.wav";

  private final NotificationProperties properties;
  private final RestClient restClient;

  public ExpoPushSender(NotificationProperties properties) {
    this.properties = properties;
    this.restClient = RestClient.builder()
      .baseUrl(EXPO_PUSH_URL)
      .defaultHeader("Accept", "application/json")
      .defaultHeader("Content-Type", "application/json")
      .defaultHeader("Authorization", "Bearer " + properties.getExpo().getAccessToken())
      .requestFactory(createRequestFactory())
      .build();
  }

  private ClientHttpRequestFactory createRequestFactory() {
    var factory = new SimpleClientHttpRequestFactory();
    factory.setConnectTimeout(properties.getExpo().getConnectTimeoutMs());
    factory.setReadTimeout(properties.getExpo().getReadTimeoutMs());
    return factory;
  }

  @Override
  public PushResult send(PushMessage message) {
    List<PushResult> results = sendBatch(List.of(message));
    return results.isEmpty() ? null : results.get(0);
  }

  @Override
  public List<PushResult> sendBatch(List<PushMessage> messages) {
    if (messages.isEmpty()) {
      return List.of();
    }

    int batchSize = properties.getExpo().getBatchSize();
    List<PushResult> allResults = new ArrayList<>();

    for (int i = 0; i < messages.size(); i += batchSize) {
      List<PushMessage> batch = messages.subList(i, Math.min(i + batchSize, messages.size()));
      List<PushResult> batchResults = sendBatchInternal(batch);
      allResults.addAll(batchResults);
    }

    return allResults;
  }

  private List<PushResult> sendBatchInternal(List<PushMessage> batch) {
    List<Map<String, Object>> payload = batch.stream()
      .map(this::buildExpoMessage)
      .toList();

    try {
      ExpoResponse response = restClient.post()
        .body(payload)
        .retrieve()
        .body(ExpoResponse.class);

      if (response == null || response.data() == null) {
        log.warn("Empty response from Expo Push API");
        return batch.stream()
          .map(m -> new PushResult(null, m.token(), PushResult.Status.ERROR, "EMPTY_RESPONSE", "Empty response from Expo"))
          .toList();
      }

      List<PushResult> results = new ArrayList<>();
      for (int i = 0; i < response.data().size(); i++) {
        PushTicket ticket = response.data().get(i);
        PushMessage message = batch.get(i);
        if (ticket.status().equals("ok")) {
          results.add(new PushResult(
            ticket.id(),
            message.token(),
            PushResult.Status.OK,
            null,
            null
          ));
        } else {
          results.add(new PushResult(
            ticket.id(),
            message.token(),
            PushResult.Status.ERROR,
            ticket.details() != null ? ticket.details().error() : "UNKNOWN",
            ticket.message()
          ));
        }
      }
      return results;

    } catch (Exception e) {
      log.error("Failed to send push notifications to Expo", e);
      return batch.stream()
        .map(m -> new PushResult(
          null,
          m.token(),
          PushResult.Status.ERROR,
          "EXPO_REQUEST_FAILED",
          e.getMessage()
        ))
        .toList();
    }
  }

  private Map<String, Object> buildExpoMessage(PushMessage message) {
    Map<String, Object> data = new HashMap<>();
    data.put("notificationId", message.data().notificationId());
    data.put("type", message.data().type().name());
    if (message.data().advertisementId() != null) {
      data.put("advertisementId", message.data().advertisementId());
    }
    if (!message.data().advertisementIds().isEmpty()) {
      data.put("advertisementIds", message.data().advertisementIds());
    }
    data.put("advertisementCount", message.data().advertisementCount());
    if (message.data().url() != null) {
      data.put("url", message.data().url());
    }

    Map<String, Object> expoMessage = new HashMap<>();
    expoMessage.put("to", message.token());
    expoMessage.put("title", message.title());
    expoMessage.put("body", message.body());
    expoMessage.put("sound", NOTIFICATION_SOUND);
    expoMessage.put("channelId", NOTIFICATION_CHANNEL_ID);
    expoMessage.put("data", data);

    return expoMessage;
  }

  @Override
  public void checkReceipts(List<String> ticketIds) {
    if (ticketIds.isEmpty()) {
      return;
    }

    try {
      ReceiptsRequest request = new ReceiptsRequest(ticketIds);
      ReceiptsResponse response = restClient.post()
        .uri(EXPO_RECEIPTS_URL)
        .body(request)
        .retrieve()
        .body(ReceiptsResponse.class);

      if (response != null && response.data() != null) {
        for (Map.Entry<String, Receipt> entry : response.data().entrySet()) {
          Receipt receipt = entry.getValue();
          if (receipt.status().equals("error") && "DeviceNotRegistered".equals(receipt.details().error())) {
            log.info("Device token unregistered for ticket: {}", entry.getKey());
            // Token will be handled by caller to mark as inactive
          }
        }
      }

    } catch (Exception e) {
      log.error("Failed to check push receipts", e);
      throw new InfrastructureException("Failed to check push receipts", e);
    }
  }

  public Map<String, String> checkReceiptsWithTokens(Map<String, String> ticketToToken) {
    if (ticketToToken.isEmpty()) {
      return Map.of();
    }

    try {
      ReceiptsRequest request = new ReceiptsRequest(new ArrayList<>(ticketToToken.keySet()));
      ReceiptsResponse response = restClient.post()
        .uri(EXPO_RECEIPTS_URL)
        .body(request)
        .retrieve()
        .body(ReceiptsResponse.class);

      Map<String, String> unregisteredTokens = new HashMap<>();
      if (response != null && response.data() != null) {
        for (Map.Entry<String, Receipt> entry : response.data().entrySet()) {
          Receipt receipt = entry.getValue();
          if (receipt.status().equals("error") && "DeviceNotRegistered".equals(receipt.details().error())) {
            String token = ticketToToken.get(entry.getKey());
            if (token != null) {
              unregisteredTokens.put(entry.getKey(), token);
              log.info("Device token unregistered: {}", token);
            }
          }
        }
      }
      return unregisteredTokens;

    } catch (Exception e) {
      log.error("Failed to check push receipts", e);
      throw new InfrastructureException("Failed to check push receipts", e);
    }
  }

  // DTOs for Expo API
  private record ExpoResponse(List<PushTicket> data) {}
  private record PushTicket(String id, String status, String message, Details details) {}
  private record Details(String error) {}

  private record ReceiptsRequest(List<String> ids) {}
  private record ReceiptsResponse(Map<String, Receipt> data) {}
  private record Receipt(String status, ReceiptDetails details) {}
  private record ReceiptDetails(String error) {}
}