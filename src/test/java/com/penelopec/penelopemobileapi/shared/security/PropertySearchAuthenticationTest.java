package com.penelopec.penelopemobileapi.shared.security;

import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.penelopec.penelopemobileapi.search.PropertySearchController;
import com.penelopec.penelopemobileapi.search.PropertySearchInterpretationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PropertySearchController.class)
@Import({
    SecurityConfiguration.class,
    BearerTokenAuthenticationFilter.class,
    PropertySearchAuthenticationTest.TestBeans.class
})
@DisplayName("Autenticação da interpretação de pesquisa")
class PropertySearchAuthenticationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    @DisplayName("Deve negar interpretação de pesquisa para usuário não autenticado")
    void shouldRejectUnauthenticatedInterpretationRequests() throws Exception {
        mockMvc.perform(post("/v1/property-search/interpret"))
            .andExpect(status().isForbidden());
    }

    @TestConfiguration
    @EnableWebSecurity
    static class TestBeans {

        @Bean
        PropertySearchInterpretationService propertySearchInterpretationService() {
            return mock(PropertySearchInterpretationService.class);
        }
    }
}
