package com.flx.porto.roastflow.security.common;

// Actors from docs/DOMAIN.md §9; stored as VARCHAR(30) in users.role.
public enum Role {
    OWNER,
    PROCESSING_OPERATOR,
    ROASTING_OPERATOR,
    CASHIER
}
