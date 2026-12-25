// Vistula Marketplace - web interface.
// It only talks to OUR backend:
//   /api/products            -> our own products (CRUD, our database)
//   /api/external-products   -> the partner's products, fetched by our backend from the partner's REST API

const $ = (id) => document.getElementById(id);
const form = $("product-form");
const fields = ["name", "category", "price", "stock", "description"];
let editingId = null;
let ourProducts = [];

const money = (value, currency) =>
  new Intl.NumberFormat("pl-PL", { style: "currency", currency: currency || "PLN" }).format(Number(value));

async function request(path, options = {}) {
  const res = await fetch(path, {
    ...options,
    headers: { "Content-Type": "application/json", Accept: "application/json", ...(options.headers || {}) },
  });
  const text = await res.text();
  const body = text ? JSON.parse(text) : null;
  if (!res.ok) {
    const err = new Error((body && body.message) || `Request failed (${res.status})`);
    err.fieldErrors = body && body.fieldErrors;
    throw err;
  }
  return body;
}

function setStatus(id, message, kind = "") {
  const el = $(id);
  el.textContent = message;
  el.className = "status" + (kind ? " " + kind : "");
}

// ---------- Product cards (built with textContent: no HTML injection from any data) ----------

function el(tag, className, text) {
  const node = document.createElement(tag);
  if (className) node.className = className;
  if (text !== undefined && text !== null) node.textContent = text;
  return node;
}

function productCard(p, { external = false, supplier = "" } = {}) {
  const card = el("article", "card product " + (external ? "is-external" : "is-ours"));

  const top = el("div", "product-top");
  top.append(el("span", "category", p.category));
  top.append(el("span", external ? "badge badge-external small" : "badge badge-ours small",
    external ? supplier : "Our shop"));
  card.append(top);

  card.append(el("h3", "product-name", p.name));
  if (p.description) card.append(el("p", "product-desc", p.description));

  const meta = el("div", "product-meta");
  meta.append(el("span", "price", money(p.price, p.currency)));
  meta.append(el("span", p.stock > 0 ? "stock" : "stock out", p.stock > 0 ? `${p.stock} in stock` : "Out of stock"));
  card.append(meta);

  if (!external) {
    const actions = el("div", "product-actions");
    const edit = el("button", "", "Edit");
    edit.type = "button";
    edit.onclick = () => startEdit(p);
    const del = el("button", "danger", "Delete");
    del.type = "button";
    del.onclick = () => removeProduct(p);
    actions.append(edit, del);
    card.append(actions);
  }
  return card;
}

// ---------- Our products ----------

async function loadOurProducts() {
  const category = $("category-filter").value;
  const query = category ? `?category=${encodeURIComponent(category)}` : "";
  try {
    const products = await request(`/api/products${query}`);
    if (!category) {
      ourProducts = products;
      fillCategories();
    }
    const grid = $("our-products");
    grid.replaceChildren(...products.map((p) => productCard(p)));
    setStatus("ours-status", products.length ? `${products.length} product(s)` : "No products yet. Add one above.");
  } catch (e) {
    setStatus("ours-status", "Could not load our products: " + e.message, "error");
  }
}

function fillCategories() {
  const categories = [...new Set(ourProducts.map((p) => p.category))].sort();
  const filter = $("category-filter");
  const current = filter.value;
  filter.replaceChildren(new Option("All categories", ""), ...categories.map((c) => new Option(c, c)));
  filter.value = categories.includes(current) ? current : "";
  $("category-options").replaceChildren(...categories.map((c) => new Option(c)));
}

function readForm() {
  const value = (id) => $(id).value.trim();
  return {
    name: value("name"),
    category: value("category"),
    price: value("price") === "" ? null : Number(value("price")),
    stock: value("stock") === "" ? null : Number(value("stock")),
    description: value("description") || null,
  };
}

function showFieldErrors(fieldErrors, message) {
  fields.forEach((f) => $(f).removeAttribute("aria-invalid"));
  if (!fieldErrors) {
    $("form-errors").textContent = message || "";
    return;
  }
  Object.keys(fieldErrors).forEach((f) => $(f) && $(f).setAttribute("aria-invalid", "true"));
  $("form-errors").textContent = Object.values(fieldErrors).join(" · ");
}

form.addEventListener("submit", async (ev) => {
  ev.preventDefault();
  const body = readForm();
  try {
    if (editingId === null) {
      await request("/api/products", { method: "POST", body: JSON.stringify(body) });
      setStatus("ours-status", `Product "${body.name}" added.`, "ok");
    } else {
      await request(`/api/products/${editingId}`, { method: "PUT", body: JSON.stringify(body) });
      setStatus("ours-status", `Product "${body.name}" updated.`, "ok");
    }
    resetForm();
    await loadOurProducts();
  } catch (e) {
    showFieldErrors(e.fieldErrors, e.message);
  }
});

function startEdit(p) {
  editingId = p.id;
  $("name").value = p.name;
  $("category").value = p.category;
  $("price").value = p.price;
  $("stock").value = p.stock;
  $("description").value = p.description || "";
  $("form-heading").textContent = `Edit product #${p.id}`;
  $("submit-btn").textContent = "Save changes";
  $("cancel-btn").hidden = false;
  showFieldErrors(null, "");
  form.scrollIntoView({ behavior: "smooth", block: "start" });
  $("name").focus();
}

function resetForm() {
  editingId = null;
  form.reset();
  $("stock").value = 0;
  $("form-heading").textContent = "Add a product";
  $("submit-btn").textContent = "Add product";
  $("cancel-btn").hidden = true;
  showFieldErrors(null, "");
}

async function removeProduct(p) {
  if (!confirm(`Delete "${p.name}"?`)) return;
  try {
    await request(`/api/products/${p.id}`, { method: "DELETE" });
    if (editingId === p.id) resetForm();
    setStatus("ours-status", `Product "${p.name}" deleted.`, "ok");
    await loadOurProducts();
  } catch (e) {
    setStatus("ours-status", "Could not delete: " + e.message, "error");
  }
}

// ---------- External supplier products ----------

async function loadExternalProducts() {
  const button = $("refresh-external");
  button.disabled = true;
  setStatus("external-status", "Asking the partner's API…");
  try {
    const result = await request("/api/external-products");
    $("supplier-name").textContent = result.supplierName;
    const grid = $("external-products");
    grid.replaceChildren(...result.products.map((p) =>
      productCard(p, { external: true, supplier: result.supplierName })));

    const when = result.fetchedAt ? new Date(result.fetchedAt).toLocaleString() : "";
    if (result.available) {
      const skipped = result.skippedItems ? ` · ${result.skippedItems} invalid item(s) skipped` : "";
      setStatus("external-status",
        `${result.products.length} product(s) from ${result.supplierName} · fetched ${when}${skipped}`, "ok");
    } else if (result.stale) {
      setStatus("external-status",
        `Supplier unavailable: ${result.message} Showing the last copy from ${when}.`, "warn");
    } else {
      setStatus("external-status", `Supplier unavailable: ${result.message} Our own products still work.`, "warn");
    }
  } catch (e) {
    setStatus("external-status", "Could not load supplier products: " + e.message, "error");
  } finally {
    button.disabled = false;
  }
}

// When the user corrects a field, its old error disappears straight away
fields.forEach((f) =>
  $(f).addEventListener("input", () => {
    if ($(f).getAttribute("aria-invalid") !== "true") return;
    $(f).removeAttribute("aria-invalid");
    if (!fields.some((other) => $(other).getAttribute("aria-invalid") === "true")) {
      $("form-errors").textContent = "";
    }
  }));

// ---------- Start ----------
$("cancel-btn").addEventListener("click", resetForm);
$("category-filter").addEventListener("change", loadOurProducts);
$("refresh-external").addEventListener("click", loadExternalProducts);

// Both sections load independently: a slow or broken partner never delays our own products.
loadOurProducts();
loadExternalProducts();
