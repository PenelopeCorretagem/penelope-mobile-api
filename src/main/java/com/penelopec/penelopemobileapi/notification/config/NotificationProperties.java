package com.penelopec.penelopemobileapi.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

@Component
@ConfigurationProperties(prefix = "app.notification")
public class NotificationProperties {

  private Expo expo = new Expo();
  private Scheduling scheduling = new Scheduling();

  public Expo getExpo() { return expo; }
  public void setExpo(Expo expo) { this.expo = expo; }
  public Scheduling getScheduling() { return scheduling; }
  public void setScheduling(Scheduling scheduling) { this.scheduling = scheduling; }

  public static class Expo {
    private String accessToken;
    private int batchSize = 100;
    private int connectTimeoutMs = 5000;
    private int readTimeoutMs = 10000;
    private int maxRetries = 3;

    public String getAccessToken() { return accessToken; }
    public void setAccessToken(String accessToken) { this.accessToken = accessToken; }
    public int getBatchSize() { return batchSize; }
    public void setBatchSize(int batchSize) { this.batchSize = batchSize; }
    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public void setConnectTimeoutMs(int connectTimeoutMs) { this.connectTimeoutMs = connectTimeoutMs; }
    public int getReadTimeoutMs() { return readTimeoutMs; }
    public void setReadTimeoutMs(int readTimeoutMs) { this.readTimeoutMs = readTimeoutMs; }
    public int getMaxRetries() { return maxRetries; }
    public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
    public Duration getConnectTimeout() { return Duration.ofMillis(connectTimeoutMs); }
    public Duration getReadTimeout() { return Duration.ofMillis(readTimeoutMs); }
  }

  public static class Scheduling {
    private ShedLock shedlock = new ShedLock();
    private NewProperty newProperty = new NewProperty();
    private Suggestion suggestion = new Suggestion();
    private Receipts receipts = new Receipts();

    public ShedLock getShedlock() { return shedlock; }
    public void setShedlock(ShedLock shedlock) { this.shedlock = shedlock; }
    public NewProperty getNewProperty() { return newProperty; }
    public void setNewProperty(NewProperty newProperty) { this.newProperty = newProperty; }
    public Suggestion getSuggestion() { return suggestion; }
    public void setSuggestion(Suggestion suggestion) { this.suggestion = suggestion; }
    public Receipts getReceipts() { return receipts; }
    public void setReceipts(Receipts receipts) { this.receipts = receipts; }

    public static class ShedLock {
      private boolean enabled = true;
      public boolean isEnabled() { return enabled; }
      public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class NewProperty {
      private String cron = "0 */30 * * * *";
      private int maxPerUserPerDay = 2;
      public String getCron() { return cron; }
      public void setCron(String cron) { this.cron = cron; }
      public int getMaxPerUserPerDay() { return maxPerUserPerDay; }
      public void setMaxPerUserPerDay(int maxPerUserPerDay) { this.maxPerUserPerDay = maxPerUserPerDay; }
    }

    public static class Suggestion {
      private String cron = "0 0 10 * * *";
      private String zone = "America/Sao_Paulo";
      private int intervalDays = 3;
      private int minFavorites = 1;
      public String getCron() { return cron; }
      public void setCron(String cron) { this.cron = cron; }
      public String getZone() { return zone; }
      public void setZone(String zone) { this.zone = zone; }
      public int getIntervalDays() { return intervalDays; }
      public void setIntervalDays(int intervalDays) { this.intervalDays = intervalDays; }
      public int getMinFavorites() { return minFavorites; }
      public void setMinFavorites(int minFavorites) { this.minFavorites = minFavorites; }
    }

    public static class Receipts {
      private String cron = "0 */15 * * * *";
      private String zone = "America/Sao_Paulo";
      private int lookbackMinutes = 20;
      public String getCron() { return cron; }
      public void setCron(String cron) { this.cron = cron; }
      public String getZone() { return zone; }
      public void setZone(String zone) { this.zone = zone; }
      public int getLookbackMinutes() { return lookbackMinutes; }
      public void setLookbackMinutes(int lookbackMinutes) { this.lookbackMinutes = lookbackMinutes; }
    }
  }
}