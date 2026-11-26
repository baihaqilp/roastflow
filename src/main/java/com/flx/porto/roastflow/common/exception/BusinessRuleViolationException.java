package com.flx.porto.roastflow.common.exception;

/** A well-formed request that breaks a business rule. Mapped to 422. */
public class BusinessRuleViolationException extends IllegalArgumentException {
    public BusinessRuleViolationException(String message) {
        super(message);
    }
}
