package com.penelopec.penelopemobileapi.notification.application;

import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AddressJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.AdvertisementJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateJpaEntity;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.EstateType;
import com.penelopec.penelopemobileapi.catalog.infrastructure.persistence.SpringAdvertisementRepository;
import com.penelopec.penelopemobileapi.favorite.infrastructure.FavoriteJpaEntity;
import com.penelopec.penelopemobileapi.favorite.infrastructure.SpringFavoriteRepository;
import com.penelopec.penelopemobileapi.notification.config.NotificationProperties;
import com.penelopec.penelopemobileapi.notification.domain.Notification;
import com.penelopec.penelopemobileapi.notification.domain.NotificationRepository;
import com.penelopec.penelopemobileapi.notification.domain.NotificationType;
import com.penelopec.penelopemobileapi.notification.domain.PushStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SuggestionNotificationJobTest {

  private static final Instant CURRENT_TIME = Instant.parse("2026-12-04T22:00:00Z");
  private static final Long USER_ID = 1L;

  private final SpringAdvertisementRepository advertisements = mock(SpringAdvertisementRepository.class);
  private final SpringFavoriteRepository favorites = mock(SpringFavoriteRepository.class);
  private final NotificationRepository notifications = mock(NotificationRepository.class);
  private final NotificationService notificationService = mock(NotificationService.class);
  private final NotificationProperties properties = new NotificationProperties();
  private final SuggestionNotificationJob job = new SuggestionNotificationJob(
    advertisements,
    favorites,
    notifications,
    notificationService,
    properties,
    Clock.fixed(CURRENT_TIME, ZoneOffset.UTC)
  );

  @Test
  void shouldUseAllFavoriteCitiesAndTypesAndExcludeRecentOrFavoritedProperties() {
    AdvertisementJpaEntity favoriteInSaoPaulo = property(
      1L, "São Paulo", EstateType.DISPONIVEL, 500_000, 2, "2026-12-01T10:00:00"
    );
    AdvertisementJpaEntity favoriteInRio = property(
      2L, "Rio de Janeiro", EstateType.LANCAMENTO, 300_000, 3, "2026-12-01T11:00:00"
    );
    AdvertisementJpaEntity recentSuggestion = property(
      4L, "Rio de Janeiro", EstateType.LANCAMENTO, 320_000, 3, "2026-12-04T21:00:00"
    );
    AdvertisementJpaEntity wrongFavoriteType = property(
      5L, "Rio de Janeiro", EstateType.DISPONIVEL, 310_000, 3, "2026-12-04T20:00:00"
    );
    AdvertisementJpaEntity suggestionInSaoPaulo = property(
      3L, "São Paulo", EstateType.DISPONIVEL, 550_000, 2, "2026-12-04T19:00:00"
    );

    when(advertisements.findCatalog(true, null)).thenReturn(List.of(
      favoriteInSaoPaulo,
      favoriteInRio,
      recentSuggestion,
      wrongFavoriteType,
      suggestionInSaoPaulo
    ));
    when(favorites.findAll()).thenReturn(List.of(favorite(USER_ID, 1L), favorite(USER_ID, 2L)));
    when(advertisements.findById(1L)).thenReturn(Optional.of(favoriteInSaoPaulo));
    when(advertisements.findById(2L)).thenReturn(Optional.of(favoriteInRio));
    when(notifications.findByTypeAndCreatedAtAfter(
      NotificationType.SUGGESTION,
      CURRENT_TIME.minusSeconds(3 * 24 * 60 * 60)
    )).thenReturn(List.of(Notification.restore(
      10L,
      USER_ID,
      NotificationType.SUGGESTION,
      "Sugestão",
      "Imóvel sugerido",
      4L,
      null,
      PushStatus.SKIPPED,
      CURRENT_TIME.minusSeconds(60),
      null
    )));
    when(notificationService.createSuggestionNotification(USER_ID, 3L, "Imóvel 3")).thenReturn(true);
    job.sendSuggestionNotifications();

    verify(notificationService).createSuggestionNotification(
      USER_ID,
      3L,
      "Imóvel 3"
    );
    verify(advertisements).findCatalog(true, null);
  }

  private FavoriteJpaEntity favorite(Long userId, Long advertisementId) {
    FavoriteJpaEntity favorite = new FavoriteJpaEntity();
    favorite.setUserId(userId);
    favorite.setAdvertisementId(advertisementId);
    return favorite;
  }

  private AdvertisementJpaEntity property(
    Long id,
    String city,
    EstateType type,
    long price,
    int rooms,
    String createdAt
  ) {
    AddressJpaEntity address = mock(AddressJpaEntity.class);
    when(address.getCity()).thenReturn(city);

    EstateJpaEntity estate = mock(EstateJpaEntity.class);
    when(estate.getAddress()).thenReturn(address);
    when(estate.getType()).thenReturn(type);
    when(estate.getNumberOfRooms()).thenReturn(rooms);
    when(estate.getTitle()).thenReturn("Imóvel " + id);

    AdvertisementJpaEntity property = mock(AdvertisementJpaEntity.class);
    when(property.getId()).thenReturn(id);
    when(property.getEstate()).thenReturn(estate);
    when(property.getPrice()).thenReturn(BigDecimal.valueOf(price));
    when(property.getCreatedAt()).thenReturn(LocalDateTime.parse(createdAt));
    return property;
  }
}
