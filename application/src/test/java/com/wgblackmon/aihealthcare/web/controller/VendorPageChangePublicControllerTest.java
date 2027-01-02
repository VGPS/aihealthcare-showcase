package com.wgblackmon.aihealthcare.web.controller;

import com.wgblackmon.aihealthcare.domain.model.VendorPageChange;
import com.wgblackmon.aihealthcare.domain.port.outbound.ApiKeyPort;
import com.wgblackmon.aihealthcare.domain.port.outbound.VendorPageChangePort;
import com.wgblackmon.aihealthcare.infrastructure.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/**
 * MockMvc slice tests for the public {@link VendorPageChangePublicController}.
 *
 * <p>No authentication is required because the route is permitAll(). Verifies that the page
 * renders, that the vendor filter narrows the list, and that the changed lines reach the HTML.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2027-01-01
 * @updated 2027-01-01
 */
@Import(SecurityConfig.class)
@WebMvcTest(VendorPageChangePublicController.class)
class VendorPageChangePublicControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ApiKeyPort apiKeyPort;

    @MockitoBean
    private VendorPageChangePort port;

    private VendorPageChange change(String id, String vendor, String added, String removed) {
        return new VendorPageChange(id, "https://example.com/" + id, vendor, "Title " + id,
                Instant.parse("2027-01-01T12:30:00Z"), List.of(added), List.of(removed), 1, 1, "a", "b");
    }

    @Test
    void get_history_returns200WithModelAttributes() throws Exception {
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of(
                change("1", "Vendor A", "fresh sentence appears", "dropped clause gone")));

        mockMvc.perform(get("/vendor-changes"))
               .andExpect(status().isOk())
               .andExpect(view().name("vendor-changes-public"))
               .andExpect(model().attribute("totalCount", 1))
               .andExpect(model().attribute("changes", hasSize(1)))
               .andExpect(content().string(containsString("fresh sentence appears")))
               .andExpect(content().string(containsString("dropped clause gone")))
               .andExpect(content().string(containsString("2027-01-01 12:30 UTC")))
               .andExpect(content().string(containsString("earlier version, date not recorded")));
    }

    @Test
    void get_history_showsEarlierVersionDateAndHighlightsChangedWord() throws Exception {
        VendorPageChange c = new VendorPageChange("9", "https://example.com/9", "Vendor A", "Title 9",
                Instant.parse("2027-01-01T12:30:00Z"),
                List.of("We collect personal information"), List.of("We collect personal data"), 1, 1,
                "a", "b", com.wgblackmon.aihealthcare.domain.model.PageChangeSource.LIVE, null,
                Instant.parse("2026-11-05T08:00:00Z"));
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of(c));

        mockMvc.perform(get("/vendor-changes"))
               .andExpect(status().isOk())
               .andExpect(content().string(containsString("earlier version, 2026-11-05 08:00 UTC")))
               .andExpect(content().string(containsString("font-semibold underline")));
    }

    @Test
    void get_withVendorFilter_narrowsList() throws Exception {
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of(
                change("1", "Vendor A", "a-add", "a-rem"),
                change("2", "Vendor B", "b-add", "b-rem")));

        mockMvc.perform(get("/vendor-changes").param("vendor", "Vendor B"))
               .andExpect(status().isOk())
               .andExpect(model().attribute("changes", hasSize(1)))
               .andExpect(model().attribute("totalCount", 2))
               .andExpect(model().attribute("activeVendor", "Vendor B"));
    }

    @Test
    void get_archiveChange_isLabeledAndLinksToTheArchivedCopy() throws Exception {
        VendorPageChange archived = new VendorPageChange("9", "https://example.com/9", "Vendor A", "Title 9",
                Instant.parse("2024-02-15T00:00:00Z"), List.of("x"), List.of("y"), 1, 1, "a", "b",
                com.wgblackmon.aihealthcare.domain.model.PageChangeSource.ARCHIVE,
                "https://web.archive.org/web/20240215000000/https://example.com/9");
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of(archived));

        mockMvc.perform(get("/vendor-changes"))
               .andExpect(status().isOk())
               .andExpect(content().string(containsString("Archive snapshot")))
               .andExpect(content().string(containsString("View archived copy")))
               .andExpect(content().string(containsString("https://web.archive.org/web/20240215000000/")))
               .andExpect(content().string(containsString("Archived by")));
    }

    @Test
    void get_liveChange_isNotLabeledAsArchive() throws Exception {
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of(
                change("1", "Vendor A", "fresh sentence appears", "dropped clause gone")));

        mockMvc.perform(get("/vendor-changes"))
               .andExpect(status().isOk())
               .andExpect(content().string(org.hamcrest.Matchers.not(containsString("View archived copy"))));
    }

    @Test
    void get_withNoChanges_showsEmptyState() throws Exception {
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of());

        mockMvc.perform(get("/vendor-changes"))
               .andExpect(status().isOk())
               .andExpect(content().string(containsString("No changes recorded yet")));
    }

    @Test
    void anonymousVisitor_seesShortPublicMenu() throws Exception {
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of());

        mockMvc.perform(get("/vendor-changes"))
               .andExpect(status().isOk())
               .andExpect(content().string(containsString("Sign In")))
               .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Content ▾"))));
    }

    @Test
    @org.springframework.security.test.context.support.WithMockUser
    void signedInUser_seesFullMemberMenu() throws Exception {
        when(port.findRecent(VendorPageChangePublicController.MAX_CHANGES)).thenReturn(List.of());

        mockMvc.perform(get("/vendor-changes"))
               .andExpect(status().isOk())
               .andExpect(content().string(containsString("Content ▾")))
               .andExpect(content().string(containsString("Payer AI Litigation")))
               .andExpect(content().string(containsString("Vendor Page Changes")));
    }
}
