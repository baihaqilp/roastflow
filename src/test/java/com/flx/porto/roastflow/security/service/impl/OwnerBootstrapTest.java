package com.flx.porto.roastflow.security.service.impl;

import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.config.SecurityProperties;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OwnerBootstrapTest {

    private final PasswordEncoder passwordEncoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();

    @Mock
    private UserAccountRepository userAccountRepository;

    private OwnerBootstrap bootstrap(String username, String password) {
        SecurityProperties properties = new SecurityProperties(
                new SecurityProperties.Jwt("unused", "roastflow", Duration.ofMinutes(15), Duration.ofDays(14)),
                new SecurityProperties.BootstrapOwner(username, password),
                new SecurityProperties.LoginThrottle(5, 20, Duration.ofMinutes(15)));
        return new OwnerBootstrap(userAccountRepository, passwordEncoder, properties);
    }

    @Test
    void shouldCreateOwnerWithHashedPasswordWhenNoUsersExist() {
        when(userAccountRepository.count()).thenReturn(0L);

        bootstrap("owner", "long-enough-password").run(null);

        ArgumentCaptor<UserAccount> saved = ArgumentCaptor.forClass(UserAccount.class);
        verify(userAccountRepository).save(saved.capture());
        assertThat(saved.getValue().getRole()).isEqualTo(Role.OWNER);
        assertThat(saved.getValue().getPasswordHash()).startsWith("{bcrypt}").doesNotContain("long-enough-password");
        assertThat(passwordEncoder.matches("long-enough-password", saved.getValue().getPasswordHash())).isTrue();
    }

    @Test
    void shouldNeverTouchExistingAccounts() {
        when(userAccountRepository.count()).thenReturn(1L);

        bootstrap("owner", "long-enough-password").run(null);

        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void shouldStartWithoutOwnerWhenVariablesAreMissing() {
        when(userAccountRepository.count()).thenReturn(0L);

        bootstrap("", "").run(null);

        verify(userAccountRepository, never()).save(any());
    }

    @Test
    void shouldRefuseShortOwnerPassword() {
        when(userAccountRepository.count()).thenReturn(0L);

        assertThatThrownBy(() -> bootstrap("owner", "short").run(null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage("ROASTFLOW_OWNER_PASSWORD is invalid: Password must be at least 12 characters");
    }
}
