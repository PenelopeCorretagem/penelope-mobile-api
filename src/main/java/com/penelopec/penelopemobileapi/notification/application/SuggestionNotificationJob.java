package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AdvertisementJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateType;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.SpringAdvertisementRepository;
import com.penelopec.penelopemobileapi.favorite.infrastructure.FavoriteJpaEntity;
import com.penelopec.penelopemobileapi.favorite.infrastructure.SpringFavoriteRepository;
import com.penelopec.penelopemobileapi.notification.config.NotificationProperties;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationPreferenceRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class SuggestionNotificationJob {

  private final SpringAdvertisementRepository advertisements;
  private final SpringFavoriteRepository favorites;
  private final NotificationRepository notifications;
  private final NotificationPreferenceRepository preferences;
  private final NotificationService notificationService;
  private final NotificationProperties properties;
  private final Clock clock;

  @Scheduled(cron = "${app.notification.scheduling.suggestion.cron:0 0 10 * * *}", zone = "${app.notification.scheduling.suggestion.zone:America/Sao_Paulo}")
  @SchedulerLock(name = "suggestionNotificationJob", lockAtMostFor = "PT20M", lockAtLeastFor = "${app.notification.scheduling.suggestion.lock-at-least-for:PT5M}")
  @Transactional
  public void sendSuggestionNotifications() {
    log.info("Starting suggestion notification job");
    try {
      int intervalDays = properties.getScheduling().getSuggestion().getIntervalDays();
      int minFavorites = properties.getScheduling().getSuggestion().getMinFavorites();
      Instant cutoff = clock.instant().minusSeconds(intervalDays * 24L * 60 * 60);

      List<AdvertisementJpaEntity> allActiveAds = advertisements.findCatalog(true, null);
      if (allActiveAds.isEmpty()) {
        log.info("No active advertisements to suggest");
        return;
      }

      Map<Long, Set<Long>> userFavorites = getUserFavorites();
      Map<Long, Set<Long>> userReceivedSuggestions = getUserReceivedSuggestions(cutoff);

      int sentCount = 0;

      for (Map.Entry<Long, Set<Long>> entry : userFavorites.entrySet()) {
        Long userId = entry.getKey();
        Set<Long> favoriteAdIds = entry.getValue();

        if (favoriteAdIds.size() < minFavorites) {
          continue;
        }

        // Check user preferences
        var prefs = preferences.findByUserId(userId).orElse(null);
        if (prefs == null || !prefs.isSuggestionsEnabled()) {
          continue;
        }

        Optional<AdvertisementJpaEntity> suggestion = findSuggestion(userId, favoriteAdIds, userReceivedSuggestions.getOrDefault(userId, Set.of()), allActiveAds);
        if (suggestion.isPresent()) {
          AdvertisementJpaEntity ad = suggestion.get();
          notificationService.createSuggestionNotification(userId, ad.getId(), ad.getEstate().getTitle());
          sentCount++;
          userReceivedSuggestions.computeIfAbsent(userId, k -> new HashSet<>()).add(ad.getId());
        }
      }

      log.info("Suggestion notification job completed. Sent {} notifications", sentCount);
    } catch (Exception e) {
      log.error("Error in suggestion notification job", e);
    }
  }

  private Map<Long, Set<Long>> getUserFavorites() {
    return favorites.findAll().stream()
      .collect(Collectors.groupingBy(
        FavoriteJpaEntity::getUserId,
        Collectors.mapping(FavoriteJpaEntity::getAdvertisementId, Collectors.toSet())
      ));
  }

  private Map<Long, Set<Long>> getUserReceivedSuggestions(Instant since) {
    return notifications.findByTypeAndCreatedAtAfter(NotificationType.SUGGESTION, since).stream()
      .filter(n -> n.getAdvertisementId() != null)
      .collect(Collectors.groupingBy(
        Notification::getUserId,
        Collectors.mapping(Notification::getAdvertisementId, Collectors.toSet())
      ));
  }

  private Optional<AdvertisementJpaEntity> findSuggestion(Long userId,
                                                          Set<Long> favoriteAdIds,
                                                          Set<Long> receivedSuggestions,
                                                          List<AdvertisementJpaEntity> allActiveAds) {
    Set<Long> excludedAdIds = new HashSet<>(favoriteAdIds);
    excludedAdIds.addAll(receivedSuggestions);

    List<AdvertisementJpaEntity> favoriteAds = favoriteAdIds.stream()
      .map(id -> advertisements.findById(id).orElse(null))
      .filter(Objects::nonNull)
      .toList();

    if (favoriteAds.isEmpty()) {
      return Optional.empty();
    }

    String primaryCity = favoriteAds.get(0).getEstate().getAddress().getCity();
    Set<EstateType> favoriteTypes = favoriteAds.stream()
      .map(ad -> ad.getEstate().getType())
      .collect(Collectors.toSet());

    BigDecimal avgPrice = favoriteAds.stream()
      .map(AdvertisementJpaEntity::getPrice)
      .reduce(BigDecimal.ZERO, BigDecimal::add)
      .divide(BigDecimal.valueOf(favoriteAds.size()), 2, BigDecimal.ROUND_HALF_UP);

    double priceTolerance = 0.20;
    BigDecimal minPrice = avgPrice.multiply(BigDecimal.valueOf(1 - priceTolerance));
    BigDecimal maxPrice = avgPrice.multiply(BigDecimal.valueOf(1 + priceTolerance));

    double avgRooms = favoriteAds.stream()
      .mapToInt(ad -> ad.getEstate().getNumberOfRooms() != null ? ad.getEstate().getNumberOfRooms() : 0)
      .average()
      .orElse(0);

    return allActiveAds.stream()
      .filter(ad -> !excludedAdIds.contains(ad.getId()))
      .filter(ad -> primaryCity.equals(ad.getEstate().getAddress().getCity()))
      .filter(ad -> favoriteTypes.contains(ad.getEstate().getType()))
      .filter(ad -> ad.getPrice().compareTo(minPrice) >= 0 && ad.getPrice().compareTo(maxPrice) <= 0)
      .filter(ad -> {
        Integer rooms = ad.getEstate().getNumberOfRooms();
        return rooms != null && Math.abs(rooms - avgRooms) <= 1;
      })
      .findFirst();
  }

  }