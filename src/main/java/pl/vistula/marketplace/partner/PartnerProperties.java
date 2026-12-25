package pl.vistula.marketplace.partner;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Settings for the partner application, from application.properties (app.partner.*),
 * which reads them from environment variables (PARTNER_API_URL, PARTNER_NAME, ...).
 *
 * @param baseUrl        the partner's base URL, e.g. https://partner-app.onrender.com (empty = not configured)
 * @param name           shown in the web interface as the supplier's name
 * @param connectTimeout how long to wait for the connection to open
 * @param readTimeout    how long to wait for the answer once connected
 */
@ConfigurationProperties(prefix = "app.partner")
public record PartnerProperties(String baseUrl, String name, Duration connectTimeout, Duration readTimeout) {
}
