package com.penelopec.penelopemobileapi.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.deeplink")
public class DeepLinkProperties {

  private String scheme = "penelope";
  private String advertisementPath = "imoveis/detalhes-imovel";

  public String getScheme() { return scheme; }
  public void setScheme(String scheme) { this.scheme = scheme; }
  public String getAdvertisementPath() { return advertisementPath; }
  public void setAdvertisementPath(String advertisementPath) { this.advertisementPath = advertisementPath; }

  public String buildAdvertisementDeepLink(Long advertisementId) {
    return String.format("%s://%s/%d", scheme, advertisementPath, advertisementId);
  }
}