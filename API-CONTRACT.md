# Shared API contract – Cross-Application REST API Integration

**Teams:** 73599 (Damilare Oyefara) and 74169 (Sylvain Mwanangu)

Both applications implement the endpoints below in exactly this format. It matches the partner's
[docs/API-CONTRACT.md](https://github.com/vistula-team-project-74169/marketplace-rest-integration/blob/main/docs/API-CONTRACT.md)
(same endpoint, same field names; there `category` may also be `null`, which this app shows as "Other"). Each backend then calls the
**other** application's `GET /api/products` to show its products as "External supplier products".
The two apps may use different technologies; only this contract must match.

## 1. `GET /api/products` (required)

Returns **only the application's own products, from its own database**.
It must never include products fetched from the partner. Otherwise the two apps would call each other in a loop.

- Method and path: `GET /api/products`
- Response: `200 OK`, `Content-Type: application/json`
- Body: a JSON **array** (not wrapped in an object). An empty shop returns `[]`.

| Field | JSON type | Required | Rules |
|---|---|---|---|
| `id` | number | yes | Unique within the app |
| `name` | string | yes | Not empty, max 100 characters |
| `description` | string or `null` | no | Max 500 characters |
| `price` | number | yes | ≥ 0, at most 2 decimal places, e.g. `49.99` |
| `currency` | string | yes | ISO code, always `"PLN"` |
| `category` | string | yes | Not empty, max 50 characters |
| `stock` | number (integer) | yes | ≥ 0 |

Extra fields are allowed; the consumer ignores fields it doesn't know.

### Example

```
GET https://<app>.onrender.com/api/products
Accept: application/json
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
    "stock": 25
  },
  {
    "id": 2,
    "name": "Java Programming Textbook",
    "description": null,
    "price": 89.00,
    "currency": "PLN",
    "category": "Books",
    "stock": 8
  }
]
```

## 2. `GET /api/info` (required)

Identifies the application.

```json
{
  "studentId": "73599",
  "applicationName": "Vistula Marketplace 73599",
  "version": "1.0.0"
}
```

## 3. Rules for the consumer

When an app calls its partner's `GET /api/products`:

1. The call is made **from the backend**, never from the browser, and never directly against the partner's database.
2. It uses timeouts (connect ≤ 5 s, read ≤ 10 s), so a slow or sleeping partner can't freeze the page.
3. If the partner is down, times out, returns an error status or invalid JSON, the app **keeps working**.
   Its own products and CRUD still work, and the external section shows a clear "supplier unavailable" message.
4. Items with a missing `name` or an invalid `price` are skipped. The rest are still shown.
5. External products are read-only in the consumer. Each app edits only its own products.

## 4. Deployed URLs

| Student | Application | API base URL | Repository |
|---|---|---|---|
| 73599 | Vistula Marketplace 73599 | `https://vistula-marketplace-rest-integration.onrender.com` | `https://github.com/vistula-team-project-73599/vistula-marketplace-rest-integration` |
| 74169 | Vistula Marketplace | `https://marketplace-rest-integration.onrender.com` | `https://github.com/vistula-team-project-74169/marketplace-rest-integration` |

Each app reads the partner's base URL from an environment variable (here: `PARTNER_API_URL`; in the partner's app: `PARTNER_BASE_URL`), so it isn't hard-coded.

## 5. Quick check

```
curl https://<partner-app>/api/products
curl https://<partner-app>/api/info
```

Both must return the JSON above with status 200.
