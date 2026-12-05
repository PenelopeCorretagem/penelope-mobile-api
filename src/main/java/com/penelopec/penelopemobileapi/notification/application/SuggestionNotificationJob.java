package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AdvertisementJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateType;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.SpringAdvertisementRepository;
import com.penelopec.penelopemobileapi.favorite.infrastructure.FavoriteJpaEntity;
import com.penelopec.penelopemobileapi.favorite.infrastructure.SpringFavoriteRepository;
import com.penelopec.penelopemobileapi.notification.config.NotificationProperties;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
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

      List<AdvertisementJpaEntity> allActiveAds = advertisements.findCatalog(true, null).stream()
        .sorted(Comparator.comparing(AdvertisementJpaEntity::getCreatedAt).reversed()
          .thenComparing(AdvertisementJpaEntity::getId))
        .toList();
      if (allActiveAds.isEmpty()) {
        log.info("No active advertisements to suggest");
        return;
      }

      Map<Long, List<FavoriteCriteria>> userFavorites = getUserFavorites();
      Map<Long, Set<Long>> userReceivedSuggestions = getUserReceivedSuggestions(cutoff);

      int createdCount = 0;

      for (Map.Entry<Long, List<FavoriteCriteria>> entry : userFavorites.entrySet()) {
        Long userId = entry.getKey();
        List<FavoriteCriteria> favoriteAds = entry.getValue();

        if (favoriteAds.size() < minFavorites) {
          continue;
        }

        Optional<AdvertisementJpaEntity> suggestion = findSuggestion(
          favoriteAds,
          userReceivedSuggestions.getOrDefault(userId, Set.of()),
          allActiveAds
        );
        if (suggestion.isPresent()) {
          AdvertisementJpaEntity ad = suggestion.get();
          if (notificationService.createSuggestionNotification(userId, ad.getId(), ad.getEstate().getTitle())) {
            createdCount++;
            userReceivedSuggestions.computeIfAbsent(userId, k -> new HashSet<>()).add(ad.getId());
          }
        }
      }

      log.info("Suggestion notification job completed. Created {} notifications", createdCount);
    } catch (Exception e) {
      log.error("Error in suggestion notification job", e);
    }
  }

  private Map<Long, List<FavoriteCriteria>> getUserFavorites() {
    Map<Long, List<FavoriteCriteria>> favoritesByUser = new HashMap<>();
    for (FavoriteJpaEntity favorite : favorites.findAll()) {
      advertisements.findById(favorite.getAdvertisementId()).ifPresent(ad -> {
        FavoriteCriteria criteria = new FavoriteCriteria(
          favorite.getAdvertisementId(),
          ad.getEstate().getAddress().getCity(),
          ad.getEstate().getType(),
          ad.getPrice(),
          ad.getEstate().getNumberOfRooms()
        );
        favoritesByUser.computeIfAbsent(favorite.getUserId(), userId -> new ArrayList<>()).add(criteria);
      });
    }
    return favoritesByUser;
  }

  private Map<Long, Set<Long>> getUserReceivedSuggestions(Instant since) {
    return notifications.findByTypeAndCreatedAtAfter(NotificationType.SUGGESTION, since).stream()
      .filter(n -> n.getAdvertisementId() != null)
      .collect(Collectors.groupingBy(
        Notification::getUserId,
        Collectors.mapping(Notification::getAdvertisementId, Collectors.toSet())
      ));
  }

  private Optional<AdvertisementJpaEntity> findSuggestion(List<FavoriteCriteria> favoriteAds,
                                                          Set<Long> receivedSuggestions,
                                                          List<AdvertisementJpaEntity> allActiveAds) {
    Set<Long> excludedAdIds = favoriteAds.stream()
      .map(FavoriteCriteria::advertisementId)
      .collect(Collectors.toSet());
    excludedAdIds.addAll(receivedSuggestions);

    return allActiveAds.stream()
      .filter(ad -> !excludedAdIds.contains(ad.getId()))
      .filter(ad -> matchesFavoriteInterest(ad, favoriteAds))
      .findFirst();
  }

  private boolean matchesFavoriteInterest(AdvertisementJpaEntity candidate, List<FavoriteCriteria> favoriteAds) {
    String city = candidate.getEstate().getAddress().getCity();
    EstateType type = candidate.getEstate().getType();
    List<FavoriteCriteria> favoritesInCity = favoriteAds.stream()
      .filter(favorite -> city.equals(favorite.city()))
      .toList();
    if (favoritesInCity.isEmpty()) {
      return false;
    }

    Set<EstateType> knownTypes = favoritesInCity.stream()
      .map(FavoriteCriteria::type)
      .filter(Objects::nonNull)
      .collect(Collectors.toSet());
    if (type != null && !knownTypes.isEmpty() && !knownTypes.contains(type)) {
      return false;
    }

    List<FavoriteCriteria> comparisonFavorites = type == null || knownTypes.isEmpty()
      ? favoritesInCity
      : favoritesInCity.stream()
        .filter(favorite -> type.equals(favorite.type()))
        .toList();

    BigDecimal avgPrice = comparisonFavorites.stream()
      .map(FavoriteCriteria::price)
      .reduce(BigDecimal.ZERO, BigDecimal::add)
      .divide(BigDecimal.valueOf(comparisonFavorites.size()), 2, RoundingMode.HALF_UP);
    BigDecimal minPrice = avgPrice.multiply(BigDecimal.valueOf(0.80));
    BigDecimal maxPrice = avgPrice.multiply(BigDecimal.valueOf(1.20));

    double avgRooms = comparisonFavorites.stream()
      .mapToInt(favorite -> favorite.rooms() != null ? favorite.rooms() : 0)
      .average()
      .orElse(0);
    Integer candidateRooms = candidate.getEstate().getNumberOfRooms();

    return candidate.getPrice().compareTo(minPrice) >= 0
      && candidate.getPrice().compareTo(maxPrice) <= 0
      && candidateRooms != null
      && Math.abs(candidateRooms - avgRooms) <= 1;
  }

  private record FavoriteCriteria(
    Long advertisementId,
    String city,
    EstateType type,
    BigDecimal price,
    Integer rooms
  ) {}
}