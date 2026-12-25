package pl.vistula.marketplace;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The whole application with a fake partner on a real port:
 * GET /api/external-products goes through our backend to the partner's GET /api/products.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:externaltest;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.partner.name=Sylvain's Shop (74169)",
        "app.partner.read-timeout=1s"
})
@AutoConfigureMockMvc
class ExternalProductsApiTest {

    static final FakePartner PARTNER;

    static {
        try {
            PARTNER = new FakePartner();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void partnerUrl(DynamicPropertyRegistry registry) {
        registry.add("app.partner.base-url", PARTNER::baseUrl);
    }

    @AfterAll
    static void stopPartner() {
        PARTNER.close();
    }

    @Autowired
    MockMvc mvc;

    @Test
    void externalProductsComeFromThePartnerAndOurOwnStaySeparate() throws Exception {
        PARTNER.mode = FakePartner.Mode.OK;

        mvc.perform(get("/api/external-products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("partner-api"))
                .andExpect(jsonPath("$.supplierName").value("Sylvain's Shop (74169)"))
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.products.length()").value(2))
                .andExpect(jsonPath("$.products[0].name").value("Partner Headphones"));

        // Our contract endpoint returns ONLY our own products: no partner product leaks in (no loop between apps)
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Partner Headphones')]").isEmpty());
    }

    @Test
    void whenThePartnerFailsOurOwnFeaturesKeepWorking() throws Exception {
        PARTNER.mode = FakePartner.Mode.SERVER_ERROR;

        mvc.perform(get("/api/external-products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.message").isString());

        // Local CRUD is unaffected
        mvc.perform(get("/api/products")).andExpect(status().isOk());
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Works Offline", "price": 1.00, "category": "Test", "stock": 1}
                        """))
                .andExpect(status().isCreated());
    }
}
