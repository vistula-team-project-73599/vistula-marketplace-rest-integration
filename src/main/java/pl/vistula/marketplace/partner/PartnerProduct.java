package pl.vistula.marketplace.partner;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

/**
 * One product exactly as the PARTNER sends it (see API-CONTRACT.md).
 * Everything is nullable on purpose: we don't trust external data and check it in PartnerClient.
 * id is a String so that both numeric ids (1) and text ids ("p-1") are accepted.
 * Unknown extra fields are ignored.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record PartnerProduct(
        String id,
        String name,
        String description,
        BigDecimal price,
        String currency,
        String category,
        Integer stock) {
}
