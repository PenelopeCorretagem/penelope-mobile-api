package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AdvertisementJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateType;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.SpringAdvertisementRepository;
import com.penelopec.penelopemobileapi.favorite.infrastructure.FavoriteJpaEntity;
import com.penelopec.penelopemobileapi.favorite.infrastructure.SpringFavoriteRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class NewPropertyNotificationJob {

  private final SpringAdvertisementRepository advertisements;
  private final SpringFavoriteRepository favorites;
  private final NotificationRepository notifications;
  private final NotificationService notificationService;
  private final Clock clock;

  @Scheduled(cron = "${app.notification.scheduling.new-property.cron:0 * * * * ?}", zone = "${app.notification.scheduling.new-property.zone:America/Sao_Paulo}")
  @SchedulerLock(name = "newPropertyNotificationJob", lockAtMostFor = "PT25M", lockAtLeastFor = "${app.notification.scheduling.new-property.lock-at-least-for:PT30S}")
  @Transactional
  public void sendNewPropertyNotifications() {
    log.info("Starting new property notification job");
    try {
      Instant now = clock.instant();
      Instant notificationCutoff = now.minusSeconds(24 * 60 * 60);
      LocalDateTime yesterday = LocalDateTime.ofInstant(notificationCutoff, ZoneId.of("America/Sao_Paulo"));

      List<AdvertisementJpaEntity> newProperties = advertisements.findByActiveTrueAndCreatedAtAfter(yesterday);
      if (newProperties.isEmpty()) {
        log.info("No new properties to notify");
        return;
      }

      Map<Long, Set<FavoriteCriteria>> userFavorites = getUserFavoriteCriteria();
      List<Long> candidateAdvertisementIds = newProperties.stream()
        .map(AdvertisementJpaEntity::getId)
        .toList();
      Map<Long, Set<Long>> userNotified = getUserNotified(candidateAdvertisementIds);

      Map<Long, Set<Long>> propertiesByUser = new HashMap<>();

      for (AdvertisementJpaEntity property : newProperties) {
        List<Long> targetUsers = selectTargetUsers(property, userFavorites, userNotified);
        if (targetUsers.isEmpty()) {
          continue;
        }

        for (Long userId : targetUsers) {
          propertiesByUser.computeIfAbsent(userId, ignored -> new HashSet<>()).add(property.getId());
        }
      }

      int createdCount = 0;
      for (Map.Entry<Long, Set<Long>> userProperties : propertiesByUser.entrySet().stream()
        .sorted(Map.Entry.comparingByKey())
        .toList()) {
        List<Long> advertisementIds = userProperties.getValue().stream().sorted().toList();
        if (notificationService.createNewPropertyNotification(userProperties.getKey(), advertisementIds)) {
          createdCount++;
        }
      }

      log.info("New property notification job completed. Created {} grouped notifications", createdCount);
    } catch (Exception e) {
      log.error("Error in new property notification job", e);
    }
  }

  private Map<Long, Set<FavoriteCriteria>> getUserFavoriteCriteria() {
    Map<Long, Set<FavoriteCriteria>> criteriaByUser = new HashMap<>();
    for (FavoriteJpaEntity favorite : favorites.findAll()) {
      advertisements.findById(favorite.getAdvertisementId()).ifPresent(ad -> {
        FavoriteCriteria criteria = new FavoriteCriteria(
          ad.getEstate().getAddress().getCity(),
          ad.getEstate().getType()
        );
        criteriaByUser.computeIfAbsent(favorite.getUserId(), userId -> new HashSet<>()).add(criteria);
      });
    }
    return criteriaByUser;
  }

  private Map<Long, Set<Long>> getUserNotified(List<Long> advertisementIds) {
    Map<Long, Set<Long>> notificationsByUser = new HashMap<>();
    for (Notification notification : notifications.findByTypeAndAdvertisementIds(
      NotificationType.NEW_PROPERTY,
      advertisementIds
    )) {
      notificationsByUser.computeIfAbsent(notification.getUserId(), userId -> new HashSet<>())
        .addAll(notification.getAdvertisementIds());
    }
    return notificationsByUser;
  }

  private List<Long> selectTargetUsers(AdvertisementJpaEntity property,
                                       Map<Long, Set<FavoriteCriteria>> userFavorites,
                                       Map<Long, Set<Long>> userNotified) {
    String propertyCity = property.getEstate().getAddress().getCity();
    EstateType propertyType = property.getEstate().getType();

    return userFavorites.entrySet().stream()
      .sorted(Map.Entry.comparingByKey())
      .filter(entry -> hasCompatibleFavorite(entry.getValue(), propertyCity, propertyType))
      .map(Map.Entry::getKey)
      .filter(userId -> {
        Set<Long> notifiedAdvertisements = userNotified.get(userId);
        return notifiedAdvertisements == null || !notifiedAdvertisements.contains(property.getId());
      })
      .limit(1000)
      .toList();
  }

  private boolean hasCompatibleFavorite(Set<FavoriteCriteria> favorites, String city, EstateType type) {
    Set<EstateType> favoriteTypesInCity = favorites.stream()
      .filter(favorite -> city.equals(favorite.city()))
      .map(FavoriteCriteria::type)
      .filter(java.util.Objects::nonNull)
      .collect(Collectors.toSet());

    if (favoriteTypesInCity.isEmpty()) {
      return favorites.stream().anyMatch(favorite -> city.equals(favorite.city()));
    }
    return type == null || favoriteTypesInCity.contains(type);
  }

  private record FavoriteCriteria(String city, EstateType type) {}
}