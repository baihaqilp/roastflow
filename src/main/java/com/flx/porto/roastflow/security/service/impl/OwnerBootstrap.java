package com.flx.porto.roastflow.security.service.impl;

import com.flx.porto.roastflow.common.exception.BusinessRuleViolationException;
import com.flx.porto.roastflow.security.common.Role;
import com.flx.porto.roastflow.security.config.SecurityProperties;
import com.flx.porto.roastflow.security.model.UserAccount;
import com.flx.porto.roastflow.security.repository.UserAccountRepository;
import com.flx.porto.roastflow.security.service.PasswordPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// Creates the first OWNER from environment variables on an empty users table; there is no public sign-up.
@Component
public class OwnerBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(OwnerBootstrap.class);

    private final UserAccountRepository userAccountRepository;
    private final PasswordEncoder passwordEncoder;
    private final SecurityProperties properties;

    public OwnerBootstrap(UserAccountRepository userAccountRepository, PasswordEncoder passwordEncoder,
                          SecurityProperties properties) {
        this.userAccountRepository = userAccountRepository;
        this.passwordEncoder = passwordEncoder;
        this.properties = properties;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {

        if (userAccountRepository.count() > 0) {
            return;
        }

        SecurityProperties.BootstrapOwner owner = properties.bootstrapOwner();
        if (owner == null || isBlank(owner.username()) || isBlank(owner.password())) {
            log.warn("No users exist and ROASTFLOW_OWNER_USERNAME/ROASTFLOW_OWNER_PASSWORD are not set; nobody can log in");
            return;
        }

        try {
            PasswordPolicy.validate(owner.password());
        } catch (BusinessRuleViolationException e) {
            throw new IllegalStateException("ROASTFLOW_OWNER_PASSWORD is invalid: " + e.getMessage(), e);
        }

        userAccountRepository.save(new UserAccount(owner.username(), passwordEncoder.encode(owner.password()), Role.OWNER));
        log.info("Created initial OWNER account '{}'", owner.username());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
