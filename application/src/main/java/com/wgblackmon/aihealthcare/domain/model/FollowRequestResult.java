package com.wgblackmon.aihealthcare.domain.model;

/**
 * Outcome of a visitor's request to follow a company by email.
 *
 * <p>{@code CONFIRMATION_SENT} and {@code ALREADY_ACTIVE} are shown to the visitor with the same
 * wording, so the form cannot be used to learn whether an address is already followed.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public enum FollowRequestResult {
    CONFIRMATION_SENT,
    ALREADY_ACTIVE,
    INVALID_EMAIL,
    LIMIT_REACHED,
    SEND_FAILED
}
