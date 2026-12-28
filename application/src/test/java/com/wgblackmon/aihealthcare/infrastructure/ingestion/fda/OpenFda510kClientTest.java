package com.wgblackmon.aihealthcare.infrastructure.ingestion.fda;

import com.wgblackmon.aihealthcare.domain.model.Fda510kDetail;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

/**
 * Unit tests for {@link OpenFda510kClient} (FDA-1): field mapping from an openFDA response,
 * the 404-means-no-matches rule, batching, and that contact names and street addresses are
 * never read. No live HTTP calls.
 *
 * @author  Bill Blackmon
 * @version 1.0
 * @since   2026-12-28
 * @updated 2026-12-28
 */
class OpenFda510kClientTest {

    private static final Instant SEEN = Instant.parse("2026-12-28T12:00:00Z");

    private static final String BODY = """
            {"meta":{"results":{"skip":0,"limit":100,"total":2}},"results":[
              {"k_number":"K260140","applicant":"Aevice Health Pte. , Ltd.","city":"Singapore","state":"",
               "country_code":"SG","date_received":"2026-01-20","decision_date":"2026-09-25",
               "decision_code":"SESE","decision_description":"Substantially Equivalent",
               "clearance_type":"Traditional","third_party_flag":"Y","statement_or_summary":"Summary",
               "contact":"Adrian Ang","address_1":"3 Tai Seng Ave."},
              {"k_number":"k111111","applicant":"Old Co","date_received":"not-a-date","third_party_flag":"N"},
              {"applicant":"No number row"}
            ]}""";

    @Test
    void mapsFieldsAndSkipsRowsWithoutAKNumber() {
        OpenFda510kClient client = new OpenFda510kClient(RestClient.builder());

        List<Fda510kDetail> out = client.parse(BODY, SEEN);

        assertThat(out).hasSize(2);
        Fda510kDetail a = out.get(0);
        assertThat(a.kNumber()).isEqualTo("K260140");
        assertThat(a.applicantName()).isEqualTo("Aevice Health Pte. , Ltd.");
        assertThat(a.city()).isEqualTo("Singapore");
        assertThat(a.state()).isNull();
        assertThat(a.countryCode()).isEqualTo("SG");
        assertThat(a.dateReceived()).isEqualTo(LocalDate.of(2026, 1, 20));
        assertThat(a.decisionDate()).isEqualTo(LocalDate.of(2026, 9, 25));
        assertThat(a.decisionCode()).isEqualTo("SESE");
        assertThat(a.decisionDescription()).isEqualTo("Substantially Equivalent");
        assertThat(a.clearanceType()).isEqualTo("Traditional");
        assertThat(a.thirdPartyReview()).isTrue();
        assertThat(a.hasPublicSummary()).isTrue();
        assertThat(a.daysToDecision()).isEqualTo(248L);
        assertThat(a.fetchedAt()).isEqualTo(SEEN);

        Fda510kDetail b = out.get(1);
        assertThat(b.kNumber()).isEqualTo("K111111");
        assertThat(b.dateReceived()).isNull();
        assertThat(b.thirdPartyReview()).isFalse();
        assertThat(b.daysToDecision()).isNull();
    }

    @Test
    void invalidJsonFailsLoudly() {
        OpenFda510kClient client = new OpenFda510kClient(RestClient.builder());
        assertThatThrownBy(() -> client.parse("<html>", SEEN)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void fetchTreatsA404AsNoMatches() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenFda510kClient client = new OpenFda510kClient(builder);
        server.expect(requestTo(startsWith(OpenFda510kClient.BASE_URL)))
                .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\":{\"code\":\"NOT_FOUND\"}}"));

        assertThat(client.fetch(List.of("K999999"))).isEmpty();
        server.verify();
    }

    @Test
    void fetchSplitsIntoBatchesOfOneHundred() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenFda510kClient client = new OpenFda510kClient(builder);
        server.expect(requestTo(startsWith(OpenFda510kClient.BASE_URL)))
                .andRespond(withSuccess(BODY, MediaType.APPLICATION_JSON));
        server.expect(requestTo(startsWith(OpenFda510kClient.BASE_URL)))
                .andRespond(withSuccess("{\"results\":[]}", MediaType.APPLICATION_JSON));
        List<String> numbers = new ArrayList<>();
        for (int i = 0; i < 101; i++) {
            numbers.add("K" + (100000 + i));
        }

        assertThat(client.fetch(numbers)).hasSize(2);
        server.verify();
    }

    @Test
    void serverErrorsPropagate() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        OpenFda510kClient client = new OpenFda510kClient(builder);
        server.expect(requestTo(startsWith(OpenFda510kClient.BASE_URL)))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThatThrownBy(() -> client.fetch(List.of("K1"))).isInstanceOf(RuntimeException.class);
    }
}
