package pl.vistula.marketplace;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import pl.vistula.marketplace.partner.ExternalProductsResult;
import pl.vistula.marketplace.partner.PartnerClient;
import pl.vistula.marketplace.partner.PartnerProperties;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The partner REST client against a real (fake) partner server: the happy path and every failure we handle.
 * No Spring context is needed, so these tests are fast.
 */
class PartnerClientTest {

    private FakePartner partner;

    @BeforeEach
    void start() throws IOException {
        partner = new FakePartner();
    }

    @AfterEach
    void stop() {
        partner.close();
    }

    private static PartnerClient client(String baseUrl) {
        return new PartnerClient(new PartnerProperties(baseUrl, "Test Supplier", Duration.ofSeconds(1), Duration.ofSeconds(1)));
    }

    @Test
    void readsTheProductsOfThePartner() {
        ExternalProductsResult result = client(partner.baseUrl()).fetchProducts();

        assertThat(result.available()).isTrue();
        assertThat(result.stale()).isFalse();
        assertThat(result.source()).isEqualTo("partner-api");
        assertThat(result.supplierName()).isEqualTo("Test Supplier");
        assertThat(result.fetchedAt()).isNotNull();
        assertThat(result.products()).hasSize(2);
        assertThat(result.products().get(0).name()).isEqualTo("Partner Headphones");
        assertThat(result.products().get(0).id()).isEqualTo("1");      // numeric id accepted
        assertThat(result.products().get(1).id()).isEqualTo("p-2");    // text id accepted
        assertThat(result.products().get(1).price()).isEqualByComparingTo(new BigDecimal("149.50"));
    }

    @Test
    void skipsInvalidItemsAndKeepsTheValidOnes() {
        partner.mode = FakePartner.Mode.MIXED_VALID_AND_INVALID;
        ExternalProductsResult result = client(partner.baseUrl()).fetchProducts();

        assertThat(result.available()).isTrue();
        assertThat(result.skippedItems()).isEqualTo(2);  // empty name + negative price
        assertThat(result.products()).extracting(ExternalProductsResult.ExternalProduct::name)
                .containsExactly("Good One", "No Category Or Stock");
        // Missing optional fields get safe defaults
        assertThat(result.products().get(1).currency()).isEqualTo("PLN");
        assertThat(result.products().get(1).category()).isEqualTo("Other");
        assertThat(result.products().get(1).stock()).isZero();
    }

    @Test
    void partnerErrorStatusMeansUnavailable() {
        partner.mode = FakePartner.Mode.SERVER_ERROR;
        ExternalProductsResult result = client(partner.baseUrl()).fetchProducts();

        assertThat(result.available()).isFalse();
        assertThat(result.message()).contains("500");
        assertThat(result.products()).isEmpty();
    }

    @Test
    void brokenJsonMeansUnavailable() {
        partner.mode = FakePartner.Mode.NOT_JSON;
        ExternalProductsResult result = client(partner.baseUrl()).fetchProducts();

        assertThat(result.available()).isFalse();
        assertThat(result.message()).contains("agreed JSON format");
    }

    @Test
    void objectInsteadOfArrayMeansUnavailable() {
        partner.mode = FakePartner.Mode.JSON_OBJECT;
        ExternalProductsResult result = client(partner.baseUrl()).fetchProducts();

        assertThat(result.available()).isFalse();
        assertThat(result.message()).contains("agreed JSON format");
    }

    @Test
    void slowPartnerTimesOut() {
        partner.mode = FakePartner.Mode.SLOW;   // answers after 3 s, our read timeout is 1 s
        long start = System.nanoTime();
        ExternalProductsResult result = client(partner.baseUrl()).fetchProducts();
        long millis = (System.nanoTime() - start) / 1_000_000;

        assertThat(result.available()).isFalse();
        assertThat(result.message()).contains("could not be reached");
        assertThat(millis).isLessThan(2900);   // we gave up before the partner answered
    }

    @Test
    void partnerDownMeansUnavailable() throws IOException {
        ExternalProductsResult result = client(FakePartner.unreachableUrl()).fetchProducts();

        assertThat(result.available()).isFalse();
        assertThat(result.message()).contains("could not be reached");
        assertThat(result.products()).isEmpty();
    }

    @Test
    void notConfiguredMeansUnavailable() {
        ExternalProductsResult result = client("  ").fetchProducts();

        assertThat(result.available()).isFalse();
        assertThat(result.message()).contains("PARTNER_API_URL");
    }

    @Test
    void showsTheLastGoodCopyWhilePartnerIsDown() {
        PartnerClient client = client(partner.baseUrl());
        ExternalProductsResult first = client.fetchProducts();          // partner OK -> cached
        assertThat(first.available()).isTrue();

        partner.mode = FakePartner.Mode.SERVER_ERROR;                    // partner breaks
        ExternalProductsResult second = client.fetchProducts();

        assertThat(second.available()).isFalse();
        assertThat(second.stale()).isTrue();
        assertThat(second.products()).hasSize(2);
        assertThat(second.fetchedAt()).isEqualTo(first.fetchedAt());

        partner.mode = FakePartner.Mode.OK;                              // partner recovers
        ExternalProductsResult third = client.fetchProducts();
        assertThat(third.available()).isTrue();
        assertThat(third.stale()).isFalse();
    }

    @Test
    void trailingSlashOrApiInTheUrlIsAccepted() {
        assertThat(client(partner.baseUrl() + "/").fetchProducts().available()).isTrue();
        assertThat(client(partner.baseUrl() + "/api").fetchProducts().available()).isTrue();
    }
}
