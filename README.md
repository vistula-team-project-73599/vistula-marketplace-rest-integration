# Vistula Marketplace 73599 – Cross-Application REST API Integration

**Student ID: 73599** (Damilare Oyefara)
**Partner's student ID: 74169** (Sylvain Mwanangu)

| | Link |
|---|---|
| **My deployed application** | https://vistula-marketplace-rest-integration.onrender.com |
| **Partner's deployed application** | https://marketplace-rest-integration.onrender.com |
| **Partner's GitHub repository** | https://github.com/vistula-team-project-74169/marketplace-rest-integration |
| My repository | https://github.com/vistula-team-project-73599/vistula-marketplace-rest-integration |
| Shared API contract | [API-CONTRACT.md](API-CONTRACT.md) (matches the partner's [docs/API-CONTRACT.md](https://github.com/vistula-team-project-74169/marketplace-rest-integration/blob/main/docs/API-CONTRACT.md)) |

[![Tests](../../actions/workflows/ci.yml/badge.svg)](../../actions/workflows/ci.yml)

## Description

An online shop that sells **its own products** and also shows **products from an external supplier**,
which is my partner's application.

- **Our products**: stored in this application's own database (PostgreSQL on Supabase). Full CRUD in the web interface and through the REST API.
- **External supplier products**: my **backend** fetches them from the partner's REST API (`GET {partner}/api/products`) and shows them in a separate, read-only section with its own colour and a "Source: partner REST API" label.
- The integration works **in both directions**: my partner's backend calls my `GET /api/products` in the same way.
- **The partner being down doesn't break this app.** If the partner's API is down, slow, returns an error or invalid JSON, our own products and CRUD keep working. The external section shows a clear message, and the last good copy if there is one.

**Technology:** Java 21, Spring Boot 3.5 (Web, Validation, Data JPA), Spring `RestClient`, Flyway, PostgreSQL (Supabase) in production, H2 locally, plain HTML/CSS/JavaScript frontend, Docker, Render, GitHub Actions.

## Architecture

```mermaid
flowchart LR
    subgraph A["Application A – 73599 (this repo)"]
        UIA["Web interface<br/>Our products | External supplier products"]
        BEA["Spring Boot backend"]
        DBA[("Supabase PostgreSQL<br/>products")]
        UIA -- "/api/products<br/>/api/external-products" --> BEA
        BEA -- JPA --> DBA
    end

    subgraph B["Application B – 74169 (partner)"]
        UIB["Web interface<br/>Our products | External supplier products"]
        BEB["Spring Boot backend"]
        DBB[("Partner's own database")]
        UIB --> BEB
        BEB --> DBB
    end

    BEA -- "GET /api/products (REST, JSON)" --> BEB
    BEB -- "GET /api/products (REST, JSON)" --> BEA
```

- Each application has **its own database**, and only its own backend can reach it. Neither app ever touches the other's database.
- The calls between the apps are **backend to backend**. The browser only talks to its own application, so no CORS is needed and the partner's address is a server setting (`PARTNER_API_URL`).
- `GET /api/products` returns **only local products**. That's why the two apps can't call each other in a loop.

### What happens on one page load

1. The browser loads `index.html` and makes two independent requests: `GET /api/products` and `GET /api/external-products`.
2. `GET /api/products`: `ProductController` → `ProductService` → `ProductRepository` → our database.
3. `GET /api/external-products`: `ExternalProductController` → `PartnerClient` → **HTTP call to the partner's** `GET /api/products` (connect timeout 5 s, read timeout 10 s).
4. `PartnerClient` checks every external item against the contract, skips invalid ones and returns the result with `available`, `stale` and `message` fields.
5. The page fills the two sections separately, so a slow partner never delays our own products.

### Handling an unavailable partner

| Situation | What the user sees | HTTP status of `/api/external-products` |
|---|---|---|
| Partner OK | Partner's products, "fetched at …" | 200, `available: true` |
| `PARTNER_API_URL` not set | "The partner's API address is not configured yet" | 200, `available: false` |
| Partner down / connection refused / timeout | "Could not be reached (it may be down or waking up)" | 200, `available: false` |
| Partner answers 4xx/5xx | "Answered with HTTP status 500" | 200, `available: false` |
| Invalid JSON, an object instead of an array, an HTML page | "Doesn't match the agreed JSON format" | 200, `available: false` |
| Some items invalid (no name, negative price) | The valid items, plus "N invalid item(s) skipped" | 200, `skippedItems: N` |
| Partner fails after a successful call | The last good copy, marked with its time (`stale: true`) | 200, `available: false`, `stale: true` |

In every case, our own products and CRUD keep working.

## REST API documentation

Base URL: `https://vistula-marketplace-rest-integration.onrender.com` (locally `http://localhost:8080`). All bodies are JSON.
The file [`api-requests.http`](api-requests.http) has all these requests, ready to run in IntelliJ.

| Method | Path | Purpose | Success |
|---|---|---|---|
| GET | `/api/info` | Identify the application (contract) | 200 |
| GET | `/api/products` | **Our** products (contract endpoint the partner calls), optional `?category=Books` | 200 |
| GET | `/api/products/{id}` | One of our products | 200 / 404 |
| POST | `/api/products` | Create a product | 201 + `Location` / 400 |
| PUT | `/api/products/{id}` | Replace a product | 200 / 400 / 404 |
| DELETE | `/api/products/{id}` | Delete a product | 204 / 404 |
| GET | `/api/external-products` | The partner's products, fetched by our backend | 200 |

### `GET /api/products`

```
GET /api/products
```
```json
[
  {
    "id": 1,
    "name": "USB-C Charger 65W",
    "description": "Fast charger for laptops and phones",
    "price": 129.99,
    "currency": "PLN",
    "category": "Electronics",
    "stock": 25,
    "updatedAt": "2026-12-25T09:00:00Z"
  }
]
```

### `POST /api/products`

```
POST /api/products
Content-Type: application/json

{"name": "Laptop Stand", "description": "Aluminium, adjustable", "price": 119.00, "category": "Electronics", "stock": 10}
```
`201 Created`, `Location: /api/products/7`
```json
{"id": 7, "name": "Laptop Stand", "description": "Aluminium, adjustable", "price": 119.00, "currency": "PLN",
 "category": "Electronics", "stock": 10, "updatedAt": "2026-12-25T09:05:12.481Z"}
```

### Validation error (`400`)

```
POST /api/products
Content-Type: application/json

{"name": "", "price": -5, "category": "", "stock": -1}
```
```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "fieldErrors": {
    "name": "Name is required",
    "price": "Price cannot be negative",
    "category": "Category is required",
    "stock": "Stock cannot be negative"
  }
}
```

### Not found (`404`)

```
GET /api/products/999
```
```json
{"status": 404, "error": "Not Found", "message": "Product 999 not found"}
```

### `PUT /api/products/{id}` and `DELETE /api/products/{id}`

```
PUT /api/products/1
Content-Type: application/json

{"name": "USB-C Charger 65W", "description": "Now with cable", "price": 124.99, "category": "Electronics", "stock": 30}
```
Returns `200` with the updated product. `DELETE /api/products/1` returns `204 No Content`.

### `GET /api/external-products`

Partner available:
```json
{
  "source": "partner-api",
  "supplierName": "Sylvain's Shop (74169)",
  "available": true,
  "stale": false,
  "message": null,
  "fetchedAt": "2026-12-25T09:10:00Z",
  "skippedItems": 0,
  "products": [
    {"id": "1", "name": "Over-ear Headphones", "description": "Noise cancelling", "price": 199.00,
     "currency": "PLN", "category": "Electronics", "stock": 4}
  ]
}
```

Partner unavailable:
```json
{
  "source": "partner-api",
  "supplierName": "Sylvain's Shop (74169)",
  "available": false,
  "stale": false,
  "message": "The partner's API could not be reached (it may be down or waking up). Try again in a minute.",
  "fetchedAt": null,
  "skippedItems": 0,
  "products": []
}
```

### `GET /api/info`

```json
{"studentId": "73599", "applicationName": "Vistula Marketplace 73599", "version": "1.0.0", "partnerStudentId": "74169"}
```

## Database

One table, created by Flyway from [`V1__create_products.sql`](src/main/resources/db/migration/V1__create_products.sql),
with six demo products from [`V2__seed_products.sql`](src/main/resources/db/migration/V2__seed_products.sql).

| Column | Type | Rules |
|---|---|---|
| `id` | BIGINT | Primary key, generated by the database |
| `name` | VARCHAR(100) | Required |
| `description` | VARCHAR(500) | Optional |
| `price` | NUMERIC(10,2) | Required, `check (price >= 0)` |
| `category` | VARCHAR(50) | Required, indexed |
| `stock` | INTEGER | Required, default 0, `check (stock >= 0)` |
| `created_at`, `updated_at` | TIMESTAMPTZ | Set automatically |

The same rules are checked twice: by Bean Validation in the API (clear 400 messages) and by the database itself (`not null`, `check`).

## Running locally

Requirements: **Java 21**. Maven is not needed, because the project includes the Maven wrapper.

```bash
git clone https://github.com/vistula-team-project-73599/vistula-marketplace-rest-integration.git
cd vistula-marketplace-rest-integration

# Windows PowerShell
.\mvnw.cmd spring-boot:run
# macOS / Linux
./mvnw spring-boot:run
```

Open http://localhost:8080. Locally the app uses an H2 file database in `./data`, created and filled by Flyway, so no setup is needed.

To show the partner's products locally, set the partner's URL before starting:

```powershell
$env:PARTNER_API_URL="https://marketplace-rest-integration.onrender.com"; .\mvnw.cmd spring-boot:run
```

In IntelliJ: open the folder, then run `MarketplaceApplication`. You can set `PARTNER_API_URL` in *Run → Edit Configurations → Environment variables*.

**Run the tests:** `./mvnw test` (Windows: `.\mvnw.cmd test`). The same tests run on GitHub Actions on every push.

### Configuration (environment variables)

| Variable | Default | Meaning |
|---|---|---|
| `PARTNER_API_URL` | *(empty)* | Partner's base URL, e.g. `https://partner-app.onrender.com` |
| `PARTNER_NAME` | `Partner supplier (74169)` | Supplier name shown in the interface |
| `PARTNER_CONNECT_TIMEOUT` / `PARTNER_READ_TIMEOUT` | `5s` / `10s` | Timeouts for the partner call |
| `DATABASE_URL`, `DB_USER`, `DB_PASSWORD` | H2 file database | Supabase PostgreSQL in production |
| `PORT` | `8080` | Set by Render |

No secret is in the repository. The database password is only set in the Render dashboard.

## Tests

20 automated tests, run with `./mvnw test` and on GitHub Actions:

- **`ProductApiTest`**: CRUD through the whole stack (MockMvc → service → H2 with the Flyway schema), the contract shape of `GET /api/products`, category filter, validation errors (`fieldErrors`), 3-decimal prices, broken JSON, wrong id type, 404s, and `/api/external-products` when no partner is configured.
- **`PartnerClientTest`**: the REST client against a **real HTTP server that plays the partner** (`FakePartner`, JDK `HttpServer`). Covers correct data with numeric and text ids, invalid items skipped, HTTP 500, broken JSON, an object instead of an array, a **timeout** (partner answers after 3 s, we give up after 1 s), connection refused, not configured, the **stale cache** while the partner is down and recovery afterwards, and URLs with a trailing `/` or `/api`.
- **`ExternalProductsApiTest`**: the whole application with the fake partner, showing that external products arrive through our backend, our `GET /api/products` never contains partner products, and our CRUD keeps working while the partner fails.

## Deployment

The app runs on **Render** (free web service, Docker) with its database on **Supabase**.

1. **Supabase:** create a project (or reuse one, see below). Open *Connect → Session pooler* and note the host, port, user and password.
2. **Render:** *New → Web Service* → this repository → *Language: Docker* → *Instance type: Free*. Add these environment variables:
   - `DATABASE_URL` = `jdbc:postgresql://<pooler-host>:5432/postgres`
   - `DB_USER` = `postgres.<project-ref>`
   - `DB_PASSWORD` = your database password
   - `PARTNER_API_URL` = the partner's deployed URL
   - `PARTNER_NAME` = e.g. `Sylvain's Shop (74169)`
3. Deploy, then open `https://vistula-marketplace-rest-integration.onrender.com/api/products`. Flyway creates the table and the demo products on the first start.

**Reusing an existing Supabase project** (e.g. the one from the A15 quiz app): the `products` table doesn't clash, but Flyway's history table would. Also set `FLYWAY_TABLE=marketplace_flyway_history` and `FLYWAY_BASELINE_ON_MIGRATE=true`.

**Free tier note:** a free Render service sleeps after 15 minutes without traffic and takes about a minute to wake up. If the partner is asleep, the first call times out and the page says the supplier is unavailable. Click **Refresh** a minute later.

## Screenshots

Actual screenshots of the deployed application (https://vistula-marketplace-rest-integration.onrender.com).

### Both sections: our products and the partner's products

![Our products and external supplier products on one page](docs/screenshots/01-both-sections.png)

### Local CRUD: a new product ("Laptop Stand") added and stored in our database

![Product created](docs/screenshots/02-create-product.png)

### Partner unavailable: a clear message, and our own products still work

![Partner unavailable](docs/screenshots/03-partner-unavailable.png)

### `GET /api/products`: the JSON our partner's backend reads

![API JSON](docs/screenshots/04-api-products-json.png)

### The partner's application showing my products as its external supplier products

![Partner shows my products](docs/screenshots/05-partner-shows-my-products.png)

## Project structure

```
src/main/java/pl/vistula/marketplace/
  product/   Product (entity), ProductRepository, ProductService, ProductDtos   – our own data
  partner/   PartnerClient (RestClient), PartnerProduct, ExternalProductsResult, PartnerProperties – the partner API
  web/       ProductController, ExternalProductController, InfoController, ApiExceptionHandler – REST endpoints
src/main/resources/
  db/migration/   Flyway SQL (schema + demo data)
  static/         index.html, app.js, style.css – the web interface
src/test/java/...  ProductApiTest, PartnerClientTest, ExternalProductsApiTest, FakePartner
```
