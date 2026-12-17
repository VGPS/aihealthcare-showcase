package com.wgblackmon.aihealthcare.infrastructure.ingestion.h1b;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Configuration properties for the H-1B LCA disclosure harvester.
 *
 * <p>Bound to the {@code aihealthcare.h1b-lca} prefix in
 * {@code application.yml}. DOL publishes a new quarterly file on an
 * irregular schedule within each quarter, so a monthly check is more than
 * sufficient to catch a new release promptly without wasted bandwidth on a
 * 150–240MB file that changes at most 4 times a year.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-16
 * @updated 2026-12-16
 */
@Component
@ConfigurationProperties(prefix = "aihealthcare.h1b-lca")
public class H1bLcaHarvestProperties {

    private boolean enabled = true;
    private String schedule = "0 0 7 1 * *";
    private List<String> healthcareNaicsPrefixes = new ArrayList<>(List.of("621", "622", "623"));

    public boolean isEnabled()                                     { return enabled; }
    public void setEnabled(boolean enabled)                        { this.enabled = enabled; }

    public String getSchedule()                                    { return schedule; }
    public void setSchedule(String schedule)                       { this.schedule = schedule; }

    public List<String> getHealthcareNaicsPrefixes()               { return healthcareNaicsPrefixes; }
    public void setHealthcareNaicsPrefixes(List<String> prefixes)  { this.healthcareNaicsPrefixes = prefixes; }
}
