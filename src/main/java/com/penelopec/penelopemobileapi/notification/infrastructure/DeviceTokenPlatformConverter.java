package com.penelopec.penelopemobileapi.notification.infrastructure;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;

@Converter(autoApply = true)
public class DeviceTokenPlatformConverter implements AttributeConverter<DeviceTokenJpaEntity.Platform, String> {

  @Override
  public String convertToDatabaseColumn(DeviceTokenJpaEntity.Platform attribute) {
    return attribute != null ? attribute.name().toLowerCase() : null;
  }

  @Override
  public DeviceTokenJpaEntity.Platform convertToEntityAttribute(String dbData) {
    if (dbData == null) return null;
    return DeviceTokenJpaEntity.Platform.valueOf(dbData.toUpperCase());
  }
}