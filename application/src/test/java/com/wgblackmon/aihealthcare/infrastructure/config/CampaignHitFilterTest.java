package com.wgblackmon.aihealthcare.infrastructure.config;

import com.wgblackmon.aihealthcare.domain.model.CampaignHit;
import com.wgblackmon.aihealthcare.domain.port.outbound.CampaignHitPort;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link CampaignHitFilter}.
 *
 * <p>Drives the filter with mock servlet objects. Checks that a tagged browser GET is recorded,
 * that untagged, non-GET, bot, error-status and rate-limited requests are not, and that a
 * storage failure never breaks the response.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-31
 * @updated 2026-12-31
 */
class CampaignHitFilterTest {

    private static final String BROWSER = "Mozilla/5.0 (Windows NT 10.0) AppleWebKit/537.36 Chrome/120.0 Safari/537.36";

    private CampaignHitPort port;
    private CampaignHitFilter filter;

    @BeforeEach
    void setUp() {
        port = mock(CampaignHitPort.class);
        filter = new CampaignHitFilter(port, new RateLimiter(60));
    }

    private MockHttpServletResponse run(CampaignHitFilter f, MockHttpServletRequest request, int status) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = (req, res) -> ((MockHttpServletResponse) res).setStatus(status);
        f.doFilter(request, response, chain);
        return response;
    }

    private MockHttpServletRequest tagged(String ua) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/liability");
        request.setQueryString("utm_source=linkedin&utm_medium=post&utm_campaign=test");
        request.addHeader("User-Agent", ua);
        return request;
    }

    @Test
    void taggedBrowserGet_isRecorded() throws Exception {
        MockHttpServletResponse response = run(filter, tagged(BROWSER), 200);

        ArgumentCaptor<CampaignHit> captor = ArgumentCaptor.forClass(CampaignHit.class);
        verify(port).save(captor.capture());
        assertThat(captor.getValue().path()).isEqualTo("/liability");
        assertThat(captor.getValue().source()).isEqualTo("linkedin");
        assertThat(captor.getValue().campaign()).isEqualTo("test");
        assertThat(response.getStatus()).isEqualTo(200);
    }

    @Test
    void untaggedRequest_isIgnored() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/liability");
        request.addHeader("User-Agent", BROWSER);

        run(filter, request, 200);

        verify(port, never()).save(any());
    }

    @Test
    void postRequest_isIgnored() throws Exception {
        MockHttpServletRequest request = tagged(BROWSER);
        request.setMethod("POST");

        run(filter, request, 200);

        verify(port, never()).save(any());
    }

    @Test
    void botUserAgent_isIgnored() throws Exception {
        run(filter, tagged("LinkedInBot/1.0 (compatible; Mozilla/5.0)"), 200);

        verify(port, never()).save(any());
    }

    @Test
    void errorStatus_isIgnored() throws Exception {
        run(filter, tagged(BROWSER), 404);
        run(filter, tagged(BROWSER), 500);

        verify(port, never()).save(any());
    }

    @Test
    void redirectStatus_isRecorded() throws Exception {
        run(filter, tagged(BROWSER), 302);

        verify(port).save(any());
    }

    @Test
    void globalRateCap_stopsRecordingPastTheLimit() throws Exception {
        CampaignHitFilter capped = new CampaignHitFilter(port, new RateLimiter(2));

        for (int i = 0; i < 5; i++) {
            run(capped, tagged(BROWSER), 200);
        }

        verify(port, org.mockito.Mockito.times(2)).save(any());
    }

    @Test
    void storageFailure_doesNotBreakTheResponse() throws Exception {
        doThrow(new RuntimeException("db down")).when(port).save(any());

        MockHttpServletResponse response = run(filter, tagged(BROWSER), 200);

        assertThat(response.getStatus()).isEqualTo(200);
    }
}
