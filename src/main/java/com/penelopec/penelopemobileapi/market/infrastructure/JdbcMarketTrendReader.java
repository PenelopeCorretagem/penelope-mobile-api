package com.penelopec.penelopemobileapi.market.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.penelopec.penelopemobileapi.market.application.MarketForecastResponse;
import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse;
import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse.Neighborhood;
import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse.Snapshot;
import com.penelopec.penelopemobileapi.market.application.MarketTrendResponse.Year;
import com.zaxxer.hikari.HikariDataSource;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class JdbcMarketTrendReader implements AutoCloseable {
  private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

  private final HikariDataSource source;
  private final JdbcTemplate jdbc;

  public JdbcMarketTrendReader(HikariDataSource source) {
    this.source = source;
    this.jdbc = new JdbcTemplate(source);
    this.jdbc.setQueryTimeout(3);
  }

  public Optional<Snapshot> findSnapshot() {
    return jdbc.query("""
      SELECT r.id, r.rule_version, r.start_year, r.through_year, r.payment_cutoff
      FROM itbi_trend_run r
      JOIN (
        SELECT trend_run_id, MAX(transaction_year) AS last_year
        FROM itbi_neighborhood_year
        WHERE nominal_change_pct IS NOT NULL
        GROUP BY trend_run_id
      ) eligible ON eligible.trend_run_id = r.id
      WHERE r.rule_version IN ('itbi-apartments-v2', 'itbi-apartments-v1', 'itbi-apartments-v3')
      ORDER BY CASE r.rule_version WHEN 'itbi-apartments-v2' THEN 0
                                   WHEN 'itbi-apartments-v1' THEN 1 ELSE 2 END,
               eligible.last_year DESC, r.start_year ASC, r.payment_cutoff DESC, r.id DESC
      LIMIT 1
      """, (row, index) -> new Snapshot(
      row.getLong("id"), row.getString("rule_version"), row.getInt("start_year"),
      row.getInt("through_year"), row.getString("payment_cutoff")
    )).stream().findFirst();
  }

  public List<Neighborhood> findNeighborhoods(Snapshot snapshot) {
    return jdbc.query("""
      SELECT DISTINCT neighborhood_key, neighborhood
      FROM itbi_neighborhood_year
      WHERE trend_run_id = ?
      ORDER BY neighborhood_key
      """, (row, index) -> new Neighborhood(row.getString("neighborhood_key"), row.getString("neighborhood")),
      snapshot.id());
  }

  public Optional<MarketTrendResponse> findSeries(Snapshot snapshot, String key) {
    return jdbc.query("""
      SELECT neighborhood_key, neighborhood, transaction_year, sample_count, guide_count, median_price_sqm,
             comparison_year, nominal_change_pct, status, comparison_status
      FROM itbi_neighborhood_year
      WHERE trend_run_id = ? AND neighborhood_key = ?
      ORDER BY transaction_year
      """, rows -> {
      if (!rows.next()) {
        return Optional.empty();
      }
      var neighborhood = new Neighborhood(rows.getString("neighborhood_key"), rows.getString("neighborhood"));
      var years = new ArrayList<Year>();
      do {
        years.add(new Year(
          rows.getInt("transaction_year"), rows.getInt("sample_count"),
          rows.getObject("guide_count", Integer.class), rows.getBigDecimal("median_price_sqm"),
          rows.getObject("comparison_year", Integer.class), rows.getBigDecimal("nominal_change_pct"),
          rows.getString("status"), rows.getString("comparison_status")
        ));
      } while (rows.next());
      return Optional.of(new MarketTrendResponse(snapshot, neighborhood, List.copyOf(years)));
    }, snapshot.id(), key);
  }

  public Optional<MarketForecastResponse> findForecast(String key) {
    return findSnapshot().flatMap(snapshot -> findForecast(snapshot.id(), key));
  }

  private Optional<MarketForecastResponse> findForecast(long trendRunId, String key) {
    return jdbc.query("""
      SELECT f.forecast_run_id, t.id AS trend_run_id, t.rule_version, t.start_year,
             t.through_year AS trend_through_year, t.payment_cutoff,
             f.neighborhood_key, f.neighborhood, r.model_version, f.through_year,
             f.target_year, f.sample_count, f.base_median_price_sqm,
             f.predicted_change_pct, f.predicted_median_price_sqm,
             f.recommendation_signal, r.backtest_metrics
      FROM itbi_neighborhood_forecast f
      JOIN itbi_forecast_run r ON r.id = f.forecast_run_id
      JOIN itbi_trend_run t ON t.id = r.trend_run_id
      WHERE t.id = ? AND f.neighborhood_key = ?
      ORDER BY r.id DESC
      LIMIT 1
      """, (row, index) -> {
      Map<String, Object> metrics;
      try {
        metrics = OBJECT_MAPPER.readValue(
          row.getString("backtest_metrics"), new TypeReference<>() {}
        );
      } catch (JsonProcessingException exception) {
        throw new DataRetrievalFailureException("Métricas de backtest inválidas", exception);
      }
      return new MarketForecastResponse(
        row.getLong("forecast_run_id"),
        new Snapshot(
          row.getLong("trend_run_id"), row.getString("rule_version"),
          row.getInt("start_year"), row.getInt("trend_through_year"),
          row.getString("payment_cutoff")
        ),
        new Neighborhood(row.getString("neighborhood_key"), row.getString("neighborhood")),
        row.getString("model_version"), row.getInt("through_year"), row.getInt("target_year"),
        row.getInt("sample_count"), row.getBigDecimal("base_median_price_sqm"),
        row.getBigDecimal("predicted_change_pct"),
        row.getBigDecimal("predicted_median_price_sqm"),
        row.getString("recommendation_signal"), metrics
      );
    }, trendRunId, key).stream().findFirst();
  }

  @Override
  public void close() {
    source.close();
  }
}
