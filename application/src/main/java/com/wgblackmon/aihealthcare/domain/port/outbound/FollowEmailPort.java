package com.wgblackmon.aihealthcare.domain.port.outbound;

import com.wgblackmon.aihealthcare.domain.model.FollowAlertArticle;

import java.util.List;

/**
 * Outbound port for the two emails a follower ever receives: the confirmation link and the alert.
 *
 * <p>Implementations build the full URLs from the tokens, so the domain never knows the site's
 * base URL. Both methods return {@code false} on any send failure rather than throwing.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-29
 * @updated 2026-12-29
 */
public interface FollowEmailPort {

    /**
     * Sends the double opt-in confirmation email.
     *
     * @return {@code true} if the mail server accepted the message
     */
    boolean sendConfirmation(String email, String companyName, String confirmToken);

    /**
     * Sends an alert listing new articles about the followed company, with an unsubscribe link.
     *
     * @return {@code true} if the mail server accepted the message
     */
    boolean sendAlert(String email, String companyName, List<FollowAlertArticle> articles,
                      String unsubscribeToken);
}
