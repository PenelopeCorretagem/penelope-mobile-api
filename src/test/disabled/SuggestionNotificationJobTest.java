package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AdvertisementJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateType;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AddressJpaEntity;
import com.penelopec.penelopemobileapi.favorite.infrastructure.FavoriteJpaEntity;
import com.penelopec.penelopemobileapi.notification.config.NotificationProperties;
import com.penelopec.penelopemobileapi.notification.domain.DeviceToken;
import com.penelopec.penelopemobileapi.notification.domain.DeviceTokenRepository;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SuggestionNotificationJobTest {

  private static final Instant CURRENT_TIME = Instant.parse("2026-09-11T14:00:00Z");
  private static final Clock FIXED_CLOCK = Clock.fixed(CURRENT_TIME, ZoneOffset.UTC);

  private final AdvertisementRepository advertisements = mock(AdvertisementRepository.class);
  private final FavoriteRepository favorites = mock(FavoriteRepository.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final DeviceTokenRepository deviceTokens = mock(DeviceTokenRepository.class);
  private final NotificationService notificationService = mock(NotificationService.class);
  private final NotificationProperties properties = new NotificationProperties();
  private SuggestionNotificationJob job;

  interface AdvertisementRepository {
    List<AdvertisementJpaEntity> findCatalog(boolean active, EstateType type);
    Optional<AdvertisementJpaEntity> findById(Long id);
  }

  interface FavoriteRepository {
    List<FavoriteJpaEntity> findAll();
  }

  @BeforeEach
  void setUp() {
    properties.getScheduling().getSuggestion().setIntervalDays(3);
    properties.getScheduling().getSuggestion().setMinFavorites(1);
    job = new SuggestionNotificationJob(advertisements, favorites, notifications, deviceTokens, notificationService, properties, FIXED_CLOCK);
  }

  @Test
  void shouldNotSuggestWhenNoActiveAds() {
    when(advertisements.findCatalog(true, null)).thenReturn(List.of());

    job.sendSuggestionNotifications();

    verify(notificationService, org.mockito.Mockito.never()).createSuggestionNotification(anyLong(), anyLong(), any());
  }

  @Test
  void shouldNotSuggestWhenUserHasLessThanMinFavorites() {
    AddressJpaEntity address = new AddressJpaEntity();
    address.setCity("São Paulo");
    address.setState("SP");

    EstateJpaEntity estate = new EstateJpaEntity();
    estate.setTitle("Apartamento Teste");
    estate.setAddress(address);
    estate.setType(EstateType.DISPONIVEL);
    estate.setNumberOfRooms(2);

    AdvertisementJpaEntity ad1 = new AdvertisementJpaEntity();
    ad1.setId(1L);
    ad1.setEstate(estate);
    ad1.setPrice(BigDecimal.valueOf(500000));
    ad1.setActive(true);

    when(advertisements.findCatalog(true, null)).thenReturn(List.of(ad1));
    when(favorites.findAll()).thenReturn(List.of()); // No favorites

    job.sendSuggestionNotifications();

    verify(notificationService, org.mockito.Mockito.never()).createSuggestionNotification(anyLong(), anyLong(), any());
  }

  @Test
  void shouldFindSuggestionBasedOnFavorites() {
    AddressJpaEntity address = new AddressJpaEntity();
    address.setCity("São Paulo");
    address.setState("SP");

    EstateJpaEntity estate = new EstateJpaEntity();
    estate.setTitle("Apartamento Favorito");
    estate.setAddress(address);
    estate.setType(EstateType.DISPONIVEL);
    estate.setNumberOfRooms(2);

    AdvertisementJpaEntity favoriteAd = new AdvertisementJpaEntity();
    favoriteAd.setId(1L);
    favoriteAd.setEstate(estate);
    favoriteAd.setPrice(BigDecimal.valueOf(500000));
    favoriteAd.setActive(true);

    EstateJpaEntity estate2 = new EstateJpaEntity();
    estate2.setTitle("Apartamento Sugerido");
    estate2.setAddress(address);
    estate2.setType(EstateType.DISPONIVEL);
    estate2.setNumberOfRooms(2);

    AdvertisementJpaEntity suggestionAd = new AdvertisementJpaEntity();
    suggestionAd.setId(2L);
    suggestionAd.setEstate(estate2);
    suggestionAd.setPrice(BigDecimal.valueOf(550000));
    suggestionAd.setActive(true);

    when(advertisements.findCatalog(true, null)).thenReturn(List.of(favoriteAd, suggestionAd));
    when(favorites.findAll()).thenReturn(List.of(new FavoriteJpaEntity(1L, 1L)));
    when(advertisements.findById(1L)).thenReturn(Optional.of(favoriteAd));
    when(notifications.findByTypeAndCreatedAtAfter(any(), any())).thenReturn(List.of());
    when(deviceTokens.findActiveByUserId(1L)).thenReturn(List.of(DeviceToken.create(1L, "token", DeviceToken.Platform.IOS, CURRENT_TIME)));
    when(notificationService.createSuggestionNotification(1L, 2L, "Apartamento Sugerido")).thenReturn(null);

    job.sendSuggestionNotifications();

    verify(notificationService).createSuggestionNotification(1L, 2L, "Apartamento Sugerido");
  }
}