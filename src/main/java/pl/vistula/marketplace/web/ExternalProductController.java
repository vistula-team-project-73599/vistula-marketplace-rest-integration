package pl.vistula.marketplace.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import pl.vistula.marketplace.partner.ExternalProductsResult;
import pl.vistula.marketplace.partner.PartnerClient;

/**
 * GET /api/external-products: our backend calls the partner's API and passes the result to our web interface.
 * Always answers 200; whether the partner was reachable is in the "available" field,
 * so the page can show a clear message instead of breaking.
 */
@RestController
public class ExternalProductController {

    private final PartnerClient partnerClient;

    public ExternalProductController(PartnerClient partnerClient) {
        this.partnerClient = partnerClient;
    }

    @GetMapping("/api/external-products")
    public ExternalProductsResult externalProducts() {
        return partnerClient.fetchProducts();
    }
}
