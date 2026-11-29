package com.flx.porto.roastflow.common.exception;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders
                .standaloneSetup(new ThrowingController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturn404WhenResourceNotFound() throws Exception {
        mockMvc.perform(get("/test/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Lot not found: 42"))
                .andExpect(jsonPath("$.path").value("/test/not-found"))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void shouldReturn409WhenDuplicateResource() throws Exception {
        mockMvc.perform(get("/test/duplicate"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Lot already exists: GB-1"));
    }

    @Test
    void shouldReturn409WhenStateTransitionIsInvalid() throws Exception {
        mockMvc.perform(get("/test/invalid-state"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("Conflict"))
                .andExpect(jsonPath("$.message").value("Batch is not DRYING"));
    }

    @Test
    void shouldReturn422WhenBusinessRuleIsViolated() throws Exception {
        mockMvc.perform(get("/test/business-rule"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.message").value("Weight exceeds remaining"));
    }

    @Test
    void shouldReturn409WithoutLeakingSqlWhenDataIntegrityIsViolated() throws Exception {
        mockMvc.perform(get("/test/data-integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Request conflicts with existing data"));
    }

    @Test
    void shouldReturn409WithoutLeakingSqlWhenLockIsNotAcquired() throws Exception {
        mockMvc.perform(get("/test/lock-timeout"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Resource is being modified by another request; retry later"));
    }

    @Test
    void shouldReturn404WhenNoHandlerMatchesPath() throws Exception {
        mockMvc.perform(get("/test/does-not-exist"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Resource not found"));
    }

    @Test
    void shouldReturn500WhenGenericIllegalArgumentIsThrown() throws Exception {
        // A plain JDK exception is a bug, not a client error, so it must not become a 4xx.
        mockMvc.perform(get("/test/plain-illegal-argument"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }

    @Test
    void shouldReturn500WithoutLeakingDetailsWhenUnexpectedErrorOccurs() throws Exception {
        mockMvc.perform(get("/test/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("An unexpected error occurred"));
    }

    // Nested in a test class, so Spring Boot's TestTypeExcludeFilter keeps it out of other contexts.
    @Test
    void shouldReturn400WhenARequiredParameterIsMissing() throws Exception {
        mockMvc.perform(get("/test/needs-param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Missing parameter 'from'"));
    }

    @RestController
    static class ThrowingController {

        @GetMapping("/test/needs-param")
        void needsParam(@org.springframework.web.bind.annotation.RequestParam String from) {
        }

        @GetMapping("/test/not-found")
        void notFound() {
            throw new ResourceNotFoundException("Lot not found: 42");
        }

        @GetMapping("/test/duplicate")
        void duplicate() {
            throw new DuplicateResourceException("Lot already exists: GB-1");
        }

        @GetMapping("/test/invalid-state")
        void invalidState() {
            throw new InvalidStateTransitionException("Batch is not DRYING");
        }

        @GetMapping("/test/business-rule")
        void businessRule() {
            throw new BusinessRuleViolationException("Weight exceeds remaining");
        }

        @GetMapping("/test/data-integrity")
        void dataIntegrity() {
            throw new DataIntegrityViolationException("duplicate key value violates unique constraint");
        }

        @GetMapping("/test/lock-timeout")
        void lockTimeout() {
            throw new CannotAcquireLockException("ERROR: canceling statement due to lock timeout");
        }

        @GetMapping("/test/plain-illegal-argument")
        void plainIllegalArgument() {
            throw new IllegalArgumentException("internal detail");
        }

        @GetMapping("/test/unexpected")
        void unexpected() {
            throw new RuntimeException("connection pool exhausted");
        }
    }
}
