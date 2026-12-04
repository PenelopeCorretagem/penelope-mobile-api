package com.penelopec.penelopemobileapi.catalog.web;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import javax.sql.DataSource;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
  "spring.datasource.url=jdbc:h2:mem:catalog_badge_contract;MODE=MySQL;DB_CLOSE_DELAY=-1",
  "spring.datasource.driver-class-name=org.h2.Driver",
  "spring.datasource.username=sa",
  "spring.datasource.password=",
  "app.security.token.secret=local-test-only-badge-contract-secret-2026",
  "management.health.mail.enabled=false",
  "app.badges.enabled=true",
  "app.badges.datasource.url=jdbc:h2:mem:badges_endpoint;MODE=MySQL;DB_CLOSE_DELAY=-1",
  "app.badges.datasource.username=sa",
  "app.badges.datasource.password="
})
class EducationBadgeEndpointIntegrationTest {
  private MockMvc mockMvc;
  @Autowired private WebApplicationContext context;
  @Autowired private DataSource dataSource;
  @MockitoBean private JavaMailSender mailSender;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.webAppContextSetup(context).build();
    JdbcTemplate app = new JdbcTemplate(dataSource);
    app.update("DELETE FROM anuncio WHERE id=900000000102");
    app.update("DELETE FROM empreendimento WHERE id=900000000101");
    app.update("DELETE FROM endereco WHERE id=900000000101");
    JdbcTemplate badges = new JdbcTemplate(new DriverManagerDataSource(
      "jdbc:h2:mem:badges_endpoint;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
    badges.execute("DROP TABLE IF EXISTS property_badge_score");
    badges.execute("""
      CREATE TABLE property_badge_score (
        property_id BIGINT, badge_type VARCHAR(30), score DECIMAL(5,2),
        granted BOOLEAN, calculation_status VARCHAR(40), radius_meters INT,
        rule_version VARCHAR(50), source_run_id BIGINT, evidence VARCHAR(4000),
        calculated_at TIMESTAMP, score_10 DECIMAL(3,1)
      )
      """);
    badges.update("""
      INSERT INTO property_badge_score VALUES
      (900000000101, 'EDUCATION', 71.00, TRUE, 'CALCULATED', 3000, 'education-v1', 1,
       '{"schools_within_radius":5,"nearest_meters":450.0,"distance_method":"STRAIGHT_LINE_HAVERSINE",'
       || '"school_source":"INEP_SCHOOLS","school_source_loaded_at":"2026-10-02T09:00:00"}',
       TIMESTAMP '2026-10-02 10:00:00', 7.1)
      """);
    badges.update("""
      INSERT INTO property_badge_score VALUES
      (900000000101, 'HEALTH_PRIMARY_CARE', NULL, TRUE, 'CALCULATED', 1500,
       'health-proximity-v2', 2,
       '{"facility_count_within_radius":1,"nearest_meters":375.47,'
       || '"distance_method":"STRAIGHT_LINE_HAVERSINE","source":"CNES_ESTABLISHMENTS",'
       || '"source_reference_period":"2026-09","source_reference_origin":"USER_DECLARED",'
       || '"source_loaded_at":"2026-10-06T09:00:00"}',
       TIMESTAMP '2026-10-06 10:00:00', NULL),
      (900000000101, 'HEALTH_GENERAL_HOSPITAL', NULL, FALSE, 'CALCULATED', 5000,
       'health-proximity-v2', 2,
       '{"facility_count_within_radius":0,"nearest_meters":null,'
       || '"distance_method":"STRAIGHT_LINE_HAVERSINE","source":"CNES_ESTABLISHMENTS",'
       || '"source_reference_period":"2026-09","source_reference_origin":"USER_DECLARED",'
       || '"source_loaded_at":"2026-10-06T09:00:00"}',
       TIMESTAMP '2026-10-06 10:00:00', NULL)
      """);
    badges.update("""
      INSERT INTO property_badge_score VALUES
      (900000000101, 'TRANSPORT_BUS_NEARBY', 35, TRUE, 'CALCULATED', 500,
       'transport-proximity-v2', 6, '{"nearest_meters":250,"operation_basis":"NOT_PROVIDED"}',
       CURRENT_TIMESTAMP, 3.5),
      (900000000101, 'TRANSPORT_RAIL_NEARBY', 0, FALSE, 'CALCULATED', 1000,
       'transport-proximity-v2', 6, '{"nearest_meters":null}', CURRENT_TIMESTAMP, 0),
      (900000000101, 'SAFETY_OCCURRENCES', 50, TRUE, 'CALCULATED', 500,
       'safety-occurrences-v2', 5,
       '{"statistics_year_from":2023,"statistics_year_to":2023,"historical_only":true,"occurrences_within_radius":300}',
       CURRENT_TIMESTAMP, 5)
      """);
    app.update("""
      INSERT INTO endereco (id, cidade, uf, municipio_ibge, latitude, longitude,
                            coordenada_origem, coordenada_precisao)
      VALUES (900000000101, 'São Paulo', 'SP', '3550308', -23.55, -46.63, 'GEOCODED', 'ADDRESS')
      """);
    app.update("""
      INSERT INTO empreendimento (id, titulo, descricao, area, quantidade_quartos,
                                  tipo, endereco_id)
      VALUES (900000000101, 'Unidade de teste', 'Descrição de teste', 80, 2,
              'DISPONIVEL', 900000000101)
      """);
    app.update("""
      INSERT INTO anuncio (id, empreendimento_id, preco, ativo, destaque, criado_em)
      VALUES (900000000102, 900000000101, 450000, TRUE, FALSE, CURRENT_TIMESTAMP)
      """);
  }

  @Test
  void detailJoinsAdvertisementToEstateBadgeAcrossTwoDatabases() throws Exception {
    mockMvc.perform(get("/api/v1/advertisements/900000000102").contextPath("/api"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.id").value(900000000102L))
      .andExpect(jsonPath("$.estate.id").value(900000000101L))
      .andExpect(jsonPath("$.estate.educationBadge.status").value("CALCULATED"))
      .andExpect(jsonPath("$.estate.educationBadge.score").value(71.0))
      .andExpect(jsonPath("$.estate.educationBadge.schoolsWithinRadius").value(5))
      .andExpect(jsonPath("$.estate.healthBadges[0].type").value("HEALTH_PRIMARY_CARE"))
      .andExpect(jsonPath("$.estate.healthBadges[0].granted").value(true))
      .andExpect(jsonPath("$.estate.healthBadges[0].facilitiesWithinRadius").value(1))
      .andExpect(jsonPath("$.estate.healthBadges[0].sourceReferencePeriod").value("2026-09"))
      .andExpect(jsonPath("$.estate.healthBadges[1].type").value("HEALTH_GENERAL_HOSPITAL"))
      .andExpect(jsonPath("$.estate.healthBadges[1].granted").value(false));
  }

  @Test
  void unifiedEndpointKeepsSevenCategoriesAndLegacyBinaryHealth() throws Exception {
    mockMvc.perform(get("/api/v1/estates/900000000101/badges").contextPath("/api"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.scaleMax").value(10))
      .andExpect(jsonPath("$.badges.length()").value(7))
      .andExpect(jsonPath("$.badges[0].score").value(8.0))
      .andExpect(jsonPath("$.badges[1].status").value("CALCULATED"))
      .andExpect(jsonPath("$.badges[1].reason").value("SCORE_PENDING"))
      .andExpect(jsonPath("$.badges[1].granted").value(true))
      .andExpect(jsonPath("$.badges[4].type").value("TRANSPORT_BUS_NEARBY"))
      .andExpect(jsonPath("$.badges[4].score").isEmpty())
      .andExpect(jsonPath("$.badges[4].status").value("UNAVAILABLE"))
      .andExpect(jsonPath("$.badges[4].reason").value("BELOW_MINIMUM_SCORE"))
      .andExpect(jsonPath("$.badges[4].granted").value(false))
      .andExpect(jsonPath("$.badges[5].type").value("TRANSPORT_RAIL_NEARBY"))
      .andExpect(jsonPath("$.badges[5].score").isEmpty())
      .andExpect(jsonPath("$.badges[5].status").value("UNAVAILABLE"))
      .andExpect(jsonPath("$.badges[5].granted").value(false))
      .andExpect(jsonPath("$.badges[6].type").value("SAFETY_OCCURRENCES"))
      .andExpect(jsonPath("$.badges[6].score").isEmpty())
      .andExpect(jsonPath("$.badges[6].status").value("UNAVAILABLE"))
      .andExpect(jsonPath("$.badges[6].evidence.historicalOnly").value(true))
      .andExpect(jsonPath("$.badges[6].evidence.statisticsYearFrom").value(2023))
      .andExpect(jsonPath("$.badges[6].evidence.sourceRunId").value(5));
  }

  @Test
  void invalidLegacySourceDateDoesNotBreakAdvertisementDetail() throws Exception {
    JdbcTemplate badges = new JdbcTemplate(new DriverManagerDataSource(
      "jdbc:h2:mem:badges_endpoint;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", ""));
    badges.update("UPDATE property_badge_score SET evidence=? WHERE badge_type='EDUCATION'",
      "{\"school_source_loaded_at\":\"invalid-date\"}");
    mockMvc.perform(get("/api/v1/advertisements/900000000102").contextPath("/api"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.estate.educationBadge.status").value("UNAVAILABLE"))
      .andExpect(jsonPath("$.estate.healthBadges[0].granted").value(true));
  }
}
