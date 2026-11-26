package com.flx.porto.roastflow.common.exception;

/** An action that the resource's current status does not allow. Mapped to 409. */
public class InvalidStateTransitionException extends IllegalStateException {
    public InvalidStateTransitionException(String message) {
        super(message);
    }
}
