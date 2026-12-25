package pl.vistula.marketplace;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasKey;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Our own products API through the whole stack (controller -> service -> H2 database with the Flyway schema).
 * No partner is configured here: our CRUD must work without it.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:producttest;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
        "app.partner.base-url="
})
@AutoConfigureMockMvc
class ProductApiTest {

    @Autowired
    MockMvc mvc;

    private static final String VALID = """
            {"name": "Test Lamp", "description": "LED desk lamp", "price": 99.99, "category": "Home", "stock": 3}
            """;

    @Test
    void seededProductsFollowTheContract() throws Exception {
        mvc.perform(get("/api/products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(6)))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].name").isString())
                .andExpect(jsonPath("$[0].price").isNumber())
                .andExpect(jsonPath("$[0].currency").value("PLN"))
                .andExpect(jsonPath("$[0].category").isString())
                .andExpect(jsonPath("$[0].stock").isNumber());
    }

    @Test
    void createReadUpdateDelete() throws Exception {
        // CREATE -> 201 + Location
        String created = mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content(VALID))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.name").value("Test Lamp"))
                .andExpect(jsonPath("$.currency").value("PLN"))
                .andReturn().getResponse().getContentAsString();
        long id = ((Number) JsonPath.read(created, "$.id")).longValue();

        // READ
        mvc.perform(get("/api/products/" + id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.price").value(99.99))
                .andExpect(jsonPath("$.stock").value(3));

        // UPDATE
        mvc.perform(put("/api/products/" + id).contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "Test Lamp XL", "description": null, "price": 120.00, "category": "Home", "stock": 0}
                        """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Test Lamp XL"))
                .andExpect(jsonPath("$.stock").value(0));

        // DELETE -> 204, then 404
        mvc.perform(delete("/api/products/" + id)).andExpect(status().isNoContent());
        mvc.perform(get("/api/products/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void filterByCategory() throws Exception {
        mvc.perform(get("/api/products").param("category", "books"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(2)))
                .andExpect(jsonPath("$[*].category", everyItem(is("Books"))));
    }

    @Test
    void invalidProductIsRejectedWithFieldErrors() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "", "price": -5, "category": "", "stock": -1}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.fieldErrors", hasKey("name")))
                .andExpect(jsonPath("$.fieldErrors", hasKey("price")))
                .andExpect(jsonPath("$.fieldErrors", hasKey("category")))
                .andExpect(jsonPath("$.fieldErrors", hasKey("stock")));
    }

    @Test
    void priceWithThreeDecimalsIsRejected() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "X", "price": 1.999, "category": "Y", "stock": 1}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors", hasKey("price")));
    }

    @Test
    void brokenJsonAndWrongIdGiveClearErrors() throws Exception {
        mvc.perform(post("/api/products").contentType(MediaType.APPLICATION_JSON).content("{not json"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/abc")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/products/999999")).andExpect(status().isNotFound());
        mvc.perform(delete("/api/products/999999")).andExpect(status().isNotFound());
    }

    @Test
    void infoIdentifiesTheApplication() throws Exception {
        mvc.perform(get("/api/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.studentId").value("73599"))
                .andExpect(jsonPath("$.partnerStudentId").value("74169"));
    }

    @Test
    void externalSectionSaysNotConfiguredButOurApiStillWorks() throws Exception {
        mvc.perform(get("/api/external-products"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("partner-api"))
                .andExpect(jsonPath("$.available").value(false))
                .andExpect(jsonPath("$.products.length()").value(0));
        mvc.perform(get("/api/products")).andExpect(status().isOk());
    }
}
