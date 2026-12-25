package pl.vistula.marketplace.partner;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import pl.vistula.marketplace.partner.ExternalProductsResult.ExternalProduct;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Calls the partner's REST API (GET {baseUrl}/api/products) from OUR backend.
 *
 * <p>The browser never talks to the partner, and we never touch the partner's database.
 * Every kind of failure (not configured, timeout, connection refused, error status, invalid JSON)
 * becomes an "unavailable" result instead of an exception, so our own pages and CRUD keep working.
 * The last successful answer is kept in memory and shown, marked as stale, while the partner is down.
 */
@Component
public class PartnerClient {

    private static final Logger log = LoggerFactory.getLogger(PartnerClient.class);
    private static final String DEFAULT_CURRENCY = "PLN";

    private final String baseUrl;
    private final String supplierName;
    private final RestClient restClient;

    /** Last good answer from the partner: shown when the partner is temporarily unavailable. */
    private final AtomicReference<Snapshot> lastGood = new AtomicReference<>();

    private record Snapshot(List<ExternalProduct> products, int skipped, Instant fetchedAt) {
    }

    public PartnerClient(PartnerProperties properties) {
        this.baseUrl = normalise(properties.baseUrl());
        this.supplierName = properties.name() == null || properties.name().isBlank()
                ? "Partner supplier" : properties.name();

        // Timeouts: a slow or sleeping partner must not block our page
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.connectTimeout());
        factory.setReadTimeout(properties.readTimeout());

        this.restClient = RestClient.builder()
                .requestFactory(factory)
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public ExternalProductsResult fetchProducts() {
        if (baseUrl.isEmpty()) {
            return unavailable("The partner's API address is not configured yet (PARTNER_API_URL).");
        }
        String url = baseUrl + "/api/products";
        try {
            PartnerProduct[] body = restClient.get().uri(url).retrieve().body(PartnerProduct[].class);
            if (body == null) {
                return unavailable("The partner answered with an empty body instead of a JSON array.");
            }

            List<ExternalProduct> valid = new ArrayList<>();
            int skipped = 0;
            for (PartnerProduct p : body) {
                ExternalProduct product = validate(p);
                if (product == null) {
                    skipped++;
                } else {
                    valid.add(product);
                }
            }
            if (skipped > 0) {
                log.warn("Skipped {} invalid product(s) from the partner at {}", skipped, url);
            }

            Snapshot snapshot = new Snapshot(List.copyOf(valid), skipped, Instant.now());
            lastGood.set(snapshot);
            return new ExternalProductsResult(ExternalProductsResult.SOURCE, supplierName, true, false, null,
                    snapshot.fetchedAt(), skipped, snapshot.products());

        } catch (RestClientResponseException e) {
            // The partner answered, but with an error status (4xx/5xx)
            log.warn("Partner API {} answered {}", url, e.getStatusCode());
            return unavailable("The partner's API answered with HTTP status " + e.getStatusCode().value() + ".");
        } catch (ResourceAccessException e) {
            // No answer at all: connection refused, unknown host or timeout
            log.warn("Partner API {} could not be reached: {}", url, e.getMessage());
            return unavailable("The partner's API could not be reached (it may be down or waking up). Try again in a minute.");
        } catch (RestClientException e) {
            // An answer that is not the JSON array from the contract (HTML page, object, broken JSON...)
            log.warn("Partner API {} returned data in an unexpected format: {}", url, e.getMessage());
            return unavailable("The partner's API returned data that doesn't match the agreed JSON format.");
        }
    }

    /** Checks one external item against the contract; returns null if it can't be shown. */
    static ExternalProduct validate(PartnerProduct p) {
        if (p == null || p.name() == null || p.name().isBlank()) {
            return null;
        }
        BigDecimal price = p.price();
        if (price == null || price.signum() < 0) {
            return null;
        }
        String currency = p.currency() == null || p.currency().isBlank() ? DEFAULT_CURRENCY : p.currency();
        String category = p.category() == null || p.category().isBlank() ? "Other" : p.category();
        int stock = p.stock() == null || p.stock() < 0 ? 0 : p.stock();
        return new ExternalProduct(p.id(), p.name().trim(), p.description(), price, currency, category, stock);
    }

    private ExternalProductsResult unavailable(String message) {
        Snapshot cached = lastGood.get();
        if (cached == null) {
            return new ExternalProductsResult(ExternalProductsResult.SOURCE, supplierName, false, false, message,
                    null, 0, List.of());
        }
        // Show the last good copy, clearly marked as stale
        return new ExternalProductsResult(ExternalProductsResult.SOURCE, supplierName, false, true, message,
                cached.fetchedAt(), cached.skipped(), cached.products());
    }

    /** "https://x.onrender.com/" and " https://x.onrender.com/api " both become "https://x.onrender.com". */
    static String normalise(String url) {
        if (url == null) {
            return "";
        }
        String u = url.trim();
        while (u.endsWith("/")) {
            u = u.substring(0, u.length() - 1);
        }
        if (u.endsWith("/api")) {
            u = u.substring(0, u.length() - 4);
        }
        return u;
    }
}
