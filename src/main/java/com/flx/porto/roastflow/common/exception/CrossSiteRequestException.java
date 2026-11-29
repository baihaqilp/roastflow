package com.flx.porto.roastflow.common.exception;

/** A cookie-authenticated auth request sent from another origin. Mapped to 403. */
public class CrossSiteRequestException extends RuntimeException {
    public CrossSiteRequestException(String message) {
        super(message);
    }
}
