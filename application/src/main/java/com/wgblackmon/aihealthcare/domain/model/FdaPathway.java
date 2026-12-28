package com.wgblackmon.aihealthcare.domain.model;

/**
 * FDA marketing-authorization pathway of a listed AI-enabled medical device.
 *
 * <p>Derived from the prefix of the FDA submission number: {@code K######} is a 510(k)
 * clearance, {@code DEN######} a De Novo authorization, {@code P######} a premarket approval
 * (PMA, possibly with a supplement suffix). Anything else is {@link #UNKNOWN}. Used by the
 * FDA AI Device Tracker (FDA-1) for its pathway filter; it does not describe how strong the
 * clinical evidence behind the device is.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
public enum FdaPathway {

    PREMARKET_510K("510(k)"),
    DE_NOVO("De Novo"),
    PMA("PMA"),
    UNKNOWN("Other");

    private final String displayName;

    FdaPathway(String displayName) {
        this.displayName = displayName;
    }

    /** Human-readable label for filter pills and badges. */
    public String displayName() {
        return displayName;
    }

    /**
     * Maps an FDA submission number to its pathway by prefix (case-insensitive).
     *
     * @param submissionNumber e.g. "K254302", "DEN250057", "P980016S939"; may be null
     * @return the matching pathway, or {@link #UNKNOWN} when the prefix is not recognised
     */
    public static FdaPathway fromSubmissionNumber(String submissionNumber) {
        if (submissionNumber == null) {
            return UNKNOWN;
        }
        String n = submissionNumber.trim().toUpperCase();
        if (n.startsWith("DEN")) {
            return DE_NOVO;
        }
        if (n.startsWith("K")) {
            return PREMARKET_510K;
        }
        if (n.startsWith("P")) {
            return PMA;
        }
        return UNKNOWN;
    }
}
