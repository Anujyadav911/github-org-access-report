package com.github.accessreport.exception;

/**
 * Thrown when the requested GitHub organization does not exist or is not
 * accessible with the configured token.
 */
public class OrganizationNotFoundException extends RuntimeException {

    public OrganizationNotFoundException(String message) {
        super(message);
    }
}
