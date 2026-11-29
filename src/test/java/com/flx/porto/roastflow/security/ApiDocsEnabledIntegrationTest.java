package com.flx.porto.roastflow.security;

import com.flx.porto.roastflow.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"springdoc.api-docs.enabled=true", "springdoc.swagger-ui.enabled=true"})
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ApiDocsEnabledIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldServeSpecWithBearerSchemeWhenDocsAreEnabled() throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("RoastFlow API"))
                .andExpect(jsonPath("$.components.securitySchemes.bearer-jwt.scheme").value("bearer"))
                .andExpect(jsonPath("$.security[0].bearer-jwt").exists())
                .andExpect(jsonPath("$.paths['/api/v1/purchases'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/processing-batches/{id}/complete'].post").exists())
                .andExpect(jsonPath("$.paths['/api/v1/inventory/reconciliation'].get").exists());
    }

    @Test
    void shouldMarkOnlyLoginRefreshAndLogoutAsNotNeedingTokenWhenDocsAreEnabled() throws Exception {

        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/api/v1/auth/login'].post.security", empty()))
                .andExpect(jsonPath("$.paths['/api/v1/auth/refresh'].post.security", empty()))
                .andExpect(jsonPath("$.paths['/api/v1/auth/logout'].post.security", empty()))
                .andExpect(jsonPath("$.paths['/api/v1/auth/change-password'].post.security").doesNotExist());
    }

    @Test
    void shouldServeSwaggerUiWithoutTokenWhenDocsAreEnabled() throws Exception {

        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    // The frontend generates its TypeScript types from this file (npm run gen:api), so they follow the real controllers.
    @Test
    void shouldExportSpecForFrontendTypes() throws Exception {
        String spec = mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        java.nio.file.Path target = java.nio.file.Path.of("target", "openapi", "openapi.json");
        java.nio.file.Files.createDirectories(target.getParent());
        java.nio.file.Files.writeString(target, spec);
        org.assertj.core.api.Assertions.assertThat(spec).contains("\"/api/v1/processing-batches/methods\"");
    }

    @Test
    void shouldStillRequireTokenForApiWhenDocsAreEnabled() throws Exception {

        mockMvc.perform(get("/api/v1/purchases")).andExpect(status().isUnauthorized());
    }
}
