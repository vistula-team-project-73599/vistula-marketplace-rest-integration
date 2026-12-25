package pl.vistula.marketplace.partner;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Response of GET /api/external-products: the partner's products plus information about the call,
 * so the web interface can tell the user where the data came from and whether the supplier is reachable.
 *
 * @param source       always "partner-api": these products did NOT come from our database
 * @param supplierName the partner's name, shown in the web interface
 * @param available    true if the partner answered correctly on this request
 * @param stale        true if the partner failed now and we show the last good copy instead
 * @param message      why the partner is unavailable (null when available)
 * @param fetchedAt    when the products shown were fetched from the partner (null if never)
 * @param skippedItems how many items in the partner's answer were invalid and left out
 * @param products     the products to show (empty when unavailable and nothing was cached)
 */
public record ExternalProductsResult(
        String source,
        String supplierName,
        boolean available,
        boolean stale,
        String message,
        Instant fetchedAt,
        int skippedItems,
        List<ExternalProduct> products) {

    public static final String SOURCE = "partner-api";

    /** A partner product after validation, in the same shape as our own products. */
    public record ExternalProduct(
            String id,
            String name,
            String description,
            BigDecimal price,
            String currency,
            String category,
            int stock) {
    }
}
