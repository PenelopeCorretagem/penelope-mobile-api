package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AddressJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AdvertisementJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateType;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.SpringAdvertisementRepository;
import com.penelopec.penelopemobileapi.favorite.infrastructure.FavoriteJpaEntity;
import com.penelopec.penelopemobileapi.favorite.infrastructure.SpringFavoriteRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NewPropertyNotificationJobTest {

  private static final Instant CURRENT_TIME = Instant.parse("2026-12-04T22:00:00Z");
  private final SpringAdvertisementRepository advertisements = mock(SpringAdvertisementRepository.class);
  private final SpringFavoriteRepository favorites = mock(SpringFavoriteRepository.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final NotificationService notificationService = mock(NotificationService.class);
  private final NewPropertyNotificationJob job = new NewPropertyNotificationJob(
    advertisements,
    favorites,
    notifications,
    notificationService,
    Clock.fixed(CURRENT_TIME, ZoneOffset.UTC)
  );

  @Test
  void shouldGroupAllCompatiblePropertiesIntoOneNotificationPerUser() {
    List<AdvertisementJpaEntity> newProperties = List.of(
      property(20L, "São Paulo", EstateType.DISPONIVEL),
      property(21L, "São Paulo", EstateType.DISPONIVEL),
      property(22L, "São Paulo", EstateType.DISPONIVEL),
      property(23L, "São Paulo", EstateType.DISPONIVEL)
    );
    FavoriteJpaEntity favorite = favorite(7L, 100L);
    mockInputs(newProperties, List.of(favorite), List.of(property(100L, "São Paulo", EstateType.DISPONIVEL)), List.of());
    when(notificationService.createNewPropertyNotification(7L, List.of(20L, 21L, 22L, 23L))).thenReturn(true);

    job.sendNewPropertyNotifications();

    verify(notificationService).createNewPropertyNotification(7L, List.of(20L, 21L, 22L, 23L));
    verify(notificationService, never()).createNewPropertyNotification(7L, 20L, "Novo imóvel em São Paulo!");
  }

  @Test
  void shouldCreateIndependentGroupsAndExcludePreviouslyNotifiedProperties() {
    List<AdvertisementJpaEntity> newProperties = List.of(
      property(20L, "São Paulo", EstateType.DISPONIVEL),
      property(21L, "São Paulo", EstateType.DISPONIVEL)
    );
    List<FavoriteJpaEntity> userFavorites = List.of(favorite(7L, 100L), favorite(8L, 101L), favorite(9L, 102L));
    List<AdvertisementJpaEntity> favoriteProperties = List.of(
      property(100L, "São Paulo", EstateType.DISPONIVEL),
      property(101L, "São Paulo", EstateType.DISPONIVEL),
      property(102L, "Rio de Janeiro", EstateType.DISPONIVEL)
    );
    Notification history = Notification.restoreWithAdvertisementIds(
      1L,
      7L,
      NotificationType.NEW_PROPERTY,
      "1 novo imóvel para você!",
      "Encontramos 1 imóvel compatível.",
      20L,
      List.of(20L),
      null,
      PushStatus.SKIPPED,
      CURRENT_TIME.minusSeconds(30),
      null,
      null
    );
    mockInputs(newProperties, userFavorites, favoriteProperties, List.of(history));
    when(notificationService.createNewPropertyNotification(7L, List.of(21L))).thenReturn(true);
    when(notificationService.createNewPropertyNotification(8L, List.of(20L, 21L))).thenReturn(true);

    job.sendNewPropertyNotifications();

    verify(notificationService).createNewPropertyNotification(7L, List.of(21L));
    verify(notificationService).createNewPropertyNotification(8L, List.of(20L, 21L));
    verify(notificationService, never()).createNewPropertyNotification(9L, List.of(20L, 21L));
  }

  @Test
  void shouldSkipPreviouslyGroupedPropertiesAndNotifyLaterNewProperties() {
    Instant cutoff = CURRENT_TIME.minusSeconds(24 * 60 * 60);
    LocalDateTime propertiesCutoff = LocalDateTime.ofInstant(cutoff, ZoneId.of("America/Sao_Paulo"));
    List<AdvertisementJpaEntity> firstRunProperties = List.of(
      property(20L, "São Paulo", EstateType.DISPONIVEL),
      property(21L, "São Paulo", EstateType.DISPONIVEL)
    );
    List<AdvertisementJpaEntity> laterRunProperties = List.of(
      property(20L, "São Paulo", EstateType.DISPONIVEL),
      property(21L, "São Paulo", EstateType.DISPONIVEL),
      property(22L, "São Paulo", EstateType.DISPONIVEL)
    );
    FavoriteJpaEntity favorite = favorite(7L, 100L);
    mockInputs(firstRunProperties, List.of(favorite), List.of(property(100L, "São Paulo", EstateType.DISPONIVEL)), List.of());
    Notification previousGroup = Notification.restoreWithAdvertisementIds(
      1L,
      7L,
      NotificationType.NEW_PROPERTY,
      "2 novos imóveis para você!",
      "Confira as novidades.",
      20L,
      List.of(20L, 21L),
      null,
      PushStatus.SKIPPED,
      CURRENT_TIME.minusSeconds(30),
      null,
      null
    );
    when(advertisements.findByActiveTrueAndCreatedAtAfter(propertiesCutoff))
      .thenReturn(firstRunProperties, firstRunProperties, laterRunProperties);
    when(notifications.findByTypeAndAdvertisementIds(NotificationType.NEW_PROPERTY, List.of(20L, 21L)))
      .thenReturn(List.of(), List.of(previousGroup));
    when(notifications.findByTypeAndAdvertisementIds(NotificationType.NEW_PROPERTY, List.of(20L, 21L, 22L)))
      .thenReturn(List.of(previousGroup));
    when(notificationService.createNewPropertyNotification(7L, List.of(20L, 21L))).thenReturn(true);
    when(notificationService.createNewPropertyNotification(7L, List.of(22L))).thenReturn(true);

    job.sendNewPropertyNotifications();
    job.sendNewPropertyNotifications();
    job.sendNewPropertyNotifications();

    verify(notificationService).createNewPropertyNotification(7L, List.of(20L, 21L));
    verify(notificationService).createNewPropertyNotification(7L, List.of(22L));
  }

  @Test
  void shouldNotNotifyUsersWhenNoFavoriteMatchesThePropertyCity() {
    AdvertisementJpaEntity newProperty = property(20L, "São Paulo", EstateType.DISPONIVEL);
    FavoriteJpaEntity favorite = favorite(8L, 102L);
    mockInputs(
      List.of(newProperty),
      List.of(favorite),
      List.of(property(102L, "Rio de Janeiro", EstateType.DISPONIVEL)),
      List.of()
    );

    job.sendNewPropertyNotifications();

    verify(notificationService, never()).createNewPropertyNotification(8L, List.of(20L));
  }

  private void mockInputs(
    List<AdvertisementJpaEntity> newProperties,
    List<FavoriteJpaEntity> userFavorites,
    List<AdvertisementJpaEntity> favoriteProperties,
    List<Notification> history
  ) {
    Instant cutoff = CURRENT_TIME.minusSeconds(24 * 60 * 60);
    when(advertisements.findByActiveTrueAndCreatedAtAfter(
      LocalDateTime.ofInstant(cutoff, ZoneId.of("America/Sao_Paulo"))
    )).thenReturn(newProperties);
    when(favorites.findAll()).thenReturn(userFavorites);
    for (AdvertisementJpaEntity favoriteProperty : favoriteProperties) {
      when(advertisements.findById(favoriteProperty.getId())).thenReturn(Optional.of(favoriteProperty));
    }
    List<Long> advertisementIds = newProperties.stream().map(AdvertisementJpaEntity::getId).toList();
    when(notifications.findByTypeAndAdvertisementIds(NotificationType.NEW_PROPERTY, advertisementIds))
      .thenReturn(history);
  }

  private FavoriteJpaEntity favorite(Long userId, Long advertisementId) {
    FavoriteJpaEntity favorite = new FavoriteJpaEntity();
    favorite.setUserId(userId);
    favorite.setAdvertisementId(advertisementId);
    return favorite;
  }

  private AdvertisementJpaEntity property(Long id, String city, EstateType type) {
    AddressJpaEntity address = mock(AddressJpaEntity.class);
    when(address.getCity()).thenReturn(city);

    EstateJpaEntity estate = mock(EstateJpaEntity.class);
    when(estate.getAddress()).thenReturn(address);
    when(estate.getType()).thenReturn(type);

    AdvertisementJpaEntity property = mock(AdvertisementJpaEntity.class);
    when(property.getId()).thenReturn(id);
    when(property.getEstate()).thenReturn(estate);
    return property;
  }
}
