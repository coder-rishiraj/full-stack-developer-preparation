---
summary: Search traffic and checkout conversion are often the two numbers a commercial frontend is judged by, and both are decided by architecture rather than by last-minute tweaks. You will learn how crawlers see your pages, how rendering, metadata and URLs affect indexing, and how to design forms and checkout flows that people finish.
difficulty: intermediate
minutes: 45
objectives:
  - Explain how search engines crawl, render and index JavaScript-heavy pages and why server-rendered HTML is more reliable
  - Design per-route metadata, canonical URLs and structured data, and generate them safely
  - Choose URL and pagination patterns that avoid duplicate content and crawl waste
  - Design form and checkout flows that reduce abandonment, prevent duplicate orders and stay accessible
---

## Introduction

For many products, two flows pay the bills. Strangers find the site through search, and some of them buy. If search engines cannot see or understand the pages, the first flow dries up. If the checkout form is slow, confusing or loses input on an error, the second one leaks. Neither problem is fixed by a meta tag added the week before launch; both depend on early architectural choices: how pages render, how URLs are shaped, how forms submit and recover.

**SEO-aware frontend architecture** means designing so that every indexable page arrives as meaningful HTML with correct metadata at a stable, canonical URL, and so that the pages users act on (sign-up, checkout) convert. This lesson covers the search half in [[b6-ssr-seo]] and the conversion half in [[b6-forms-checkout-ux]]. They share one idea: the most important content and actions must work before, and without depending on, a large JavaScript bundle.

## Before you start

- **Rendering strategies** — CSR, SSR, SSG and streaming, and how to choose per route. See [[b6-rendering-strategy]].
- **Semantic HTML** — headings, links, landmarks; crawlers and assistive technology both read them. See [[b5-semantic-html]].
- **Core Web Vitals** — LCP, INP, CLS. See [[b3-core-web-vitals]].
- **Forms in the browser** — submission, validation, `FormData`. See [[b3-forms-browser]] and [[b3-form-validation]].

## The intuition

Imagine a librarian cataloguing books who has a huge queue and limited time per book. A book whose title page, contents and chapter headings are printed clearly gets catalogued correctly today. A book that arrives as a box of loose pages with assembly instructions might get assembled later, if the librarian has time, and might be catalogued wrongly. Five copies of the same book with slightly different covers waste the librarian's time and split the attention between them.

Server-rendered HTML is the clearly printed book. A client-rendered page is the box with instructions. Duplicate URLs are the five copies. The analogy holds well for crawl budget and rendering delay; where it stops is that modern crawlers *do* assemble the box, often within minutes. It is less reliable, not impossible.

## SSR, Metadata & Crawlability {#b6-ssr-seo}

**Crawlability** is whether a search engine can discover, fetch and understand a page. For a frontend it comes down to three questions: is the content in the HTML (or reliably rendered), does the page describe itself correctly with metadata, and is there exactly one URL for each piece of content?

### How a search engine processes a page

Google's documented pipeline has three stages. **Crawling**: Googlebot fetches the URL and reads the raw HTML, extracting links it finds in `<a href>` elements. **Rendering**: pages are queued for a headless, evergreen Chromium that executes JavaScript and produces the rendered DOM; this can happen seconds or longer after crawling. **Indexing**: the rendered content, title, links and structured data are analysed and stored. Bing also renders JavaScript. Many other consumers do not: link-preview bots for chat apps and social networks, and many smaller crawlers and AI agents, read only the initial HTML.

So a client-rendered page's content depends on a second, deferred stage that has its own limits: rendering has timeouts, blocked API calls (for example disallowed in `robots.txt`) produce empty pages, and errors in the bundle produce no content at all. Links that exist only as `onClick` handlers on `<div>`s are never discovered. **Server-rendered or statically generated HTML removes the dependency**: the content and links are present at the crawl stage, for every consumer.

### What must be in the server HTML

For each indexable route, the initial HTML response should contain:

- The **main content** and an `<h1>`: product name and description, article body, category listing.
- **Real links** (`<a href="/shoes/runner-x">`) to related pages, so the crawl graph is discoverable. Client routers render these as anchors and intercept the click, which works for both users and crawlers.
- A unique **`<title>`** and **`<meta name="description">`** written for that page. The title is the clickable headline in results; the description is often used as the snippet.
- A **canonical link** naming the preferred URL.
- **Open Graph and Twitter card** tags (`og:title`, `og:image`) for link previews, which almost never execute JavaScript.
- **Structured data** in JSON-LD (`<script type="application/ld+json">`) using schema.org types, which can make pages eligible for rich results such as product price and availability.
- A correct **HTTP status**: `404` for missing products, `301` for moved URLs, `410` for permanently removed items. A client-rendered "Not found" component served with `200` is a **soft 404** and wastes crawl effort.

Metadata must be generated per route on the server. Frameworks provide this: Next.js App Router `generateMetadata`, React Router `meta` exports, and React 19 itself hoists `<title>`, `<meta>` and `<link>` elements rendered anywhere in the tree into the document head. Setting `document.title` in an effect after load is too late for link-preview bots.

### Generating metadata safely

Metadata is built from data (product names, user-written descriptions), so it must be escaped. A product named `Runner "X" <Pro>` would otherwise break the attribute or inject markup. JSON-LD has its own trap: `JSON.stringify` does not escape `<`, so a value containing `</script>` would end the script element early, which is an XSS hole.

```js title="productHead.js"
function escapeHtml(s) {
  return s.replace(/[&<>"']/g, (c) =>
    ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" })[c]);
}

function productHead(product, canonical) {
  const description = product.summary.length > 155
    ? product.summary.slice(0, 154).trimEnd() + "…"
    : product.summary;
  const jsonLd = {
    "@context": "https://schema.org",
    "@type": "Product",
    name: product.name,
    offers: { "@type": "Offer", price: product.price.toFixed(2),
      priceCurrency: "GBP", availability: "https://schema.org/" +
        (product.stock > 0 ? "InStock" : "OutOfStock") },
  };
  return [
    `<title>${escapeHtml(product.name)} | Shop</title>`,
    `<meta name="description" content="${escapeHtml(description)}">`,
    `<link rel="canonical" href="${canonical}">`,
    `<meta property="og:title" content="${escapeHtml(product.name)}">`,
    // "<" escaped so a product name cannot close the script element early.
    `<script type="application/ld+json">${JSON.stringify(jsonLd)
      .replace(/</g, "\\u003c")}</script>`,
  ].join("\n");
}

console.log(productHead(
  { name: 'Runner "X" <Pro>', summary: "Light trail shoe.", price: 89, stock: 3 },
  "https://shop.example/shoes/runner-x",
));
```

```output
<title>Runner &quot;X&quot; &lt;Pro&gt; | Shop</title>
<meta name="description" content="Light trail shoe.">
<link rel="canonical" href="https://shop.example/shoes/runner-x">
<meta property="og:title" content="Runner &quot;X&quot; &lt;Pro&gt;">
<script type="application/ld+json">{"@context":"https://schema.org","@type":"Product","name":"Runner \"X\" \u003cPro>","offers":{"@type":"Offer","price":"89.00","priceCurrency":"GBP","availability":"https://schema.org/InStock"}}</script>
```

Notice that the JSON-LD contains `\u003c` instead of `<`; JSON parsers read it back as `<`, so the data is unchanged while the HTML parser never sees a tag. The description is trimmed because search engines truncate long snippets (the exact cut-off is in pixels and varies, so 155 characters is a convention, not a rule). Structured data must describe what is visible on the page: marking up a price the user cannot see violates Google's guidelines.

### One URL per piece of content

The same product often becomes reachable at many URLs: with and without `www`, with tracking parameters (`?utm_source=mail`), with a trailing slash, through two category paths. Each is a separate URL to a crawler, so ranking signals split and crawl effort is wasted. The fix is a **canonical URL**: one normalised form, used in internal links, in sitemaps and in `<link rel="canonical">`, with redirects from the obvious variants. A normaliser decides which query parameters change the content (keep them) and which do not (drop them):

```js title="canonicalUrl.js"
// Tracking and session parameters create duplicate URLs for the same page.
const IGNORED = new Set(["utm_source", "utm_medium", "utm_campaign", "gclid", "sessionid"]);
const KEPT = ["page", "colour"]; // parameters that really change the content

function canonicalUrl(raw) {
  const url = new URL(raw);
  url.hostname = url.hostname.toLowerCase().replace(/^www\./, "");
  url.protocol = "https:";
  url.hash = "";
  const kept = new URLSearchParams();
  for (const key of KEPT) {
    const v = url.searchParams.get(key);
    if (v !== null && !(key === "page" && v === "1")) kept.set(key, v);
  }
  for (const key of url.searchParams.keys()) {
    if (!KEPT.includes(key) && !IGNORED.has(key)) console.log(`  unknown param: ${key}`);
  }
  url.search = kept.toString();
  url.pathname = url.pathname.replace(/\/+$/, "") || "/";
  return url.toString();
}

for (const u of [
  "http://WWW.Shop.example/shoes/runner-x/?utm_source=mail&colour=red#reviews",
  "https://shop.example/shoes/runner-x?colour=red&gclid=abc",
  "https://shop.example/shoes?page=1",
  "https://shop.example/shoes?page=2&sort=price",
]) console.log(canonicalUrl(u));
```

```output
https://shop.example/shoes/runner-x?colour=red
https://shop.example/shoes/runner-x?colour=red
https://shop.example/shoes
  unknown param: sort
https://shop.example/shoes?page=2
```

The first two inputs collapse to the same canonical URL. `page=1` is dropped because it is the same page as the bare category. Parameters are written in a fixed order (`KEPT` order), so `?colour=red&page=2` and `?page=2&colour=red` cannot become two canonicals. The unknown `sort` parameter is dropped and logged: a sorted listing shows the same products, so it should canonicalise to the unsorted one, but an unknown parameter is worth noticing in case it does change content. Note that `new URL` already lower-cases the host, so the explicit lower-casing is defensive.

Other URL decisions with SEO consequences:

- **Use path or query URLs, not fragments**, for distinct content. Crawlers ignore everything after `#`, so hash-routed SPAs (`/#/products/1`) expose a single page ([[b3-hash-routing]]).
- **Paginate with real links** (`?page=2`) and give each page a self-referencing canonical. Infinite scroll should also update the URL and have paginated fallback links so deeper items are discoverable. Google no longer uses `rel="next"/"prev"` as an indexing signal.
- **Keep faceted filter combinations out of the index** unless they are valuable landing pages ("red running shoes"); otherwise thousands of filter combinations waste crawl budget. Use canonicals, `noindex`, or robots rules for parameter patterns.
- **Sitemaps** list canonical URLs with accurate last-modified dates; `robots.txt` controls crawling, not indexing (a blocked page can still be indexed from links; use `noindex` to keep it out, and do not block it in `robots.txt` or the crawler never sees the `noindex`).

### Performance is part of SEO

Core Web Vitals are a ranking signal within Google's page-experience systems, though content relevance matters far more. The practical effect is that the same architectural choices help both: server-rendered HTML gives an early LCP, reserved image dimensions prevent CLS, and shipping less JavaScript improves INP ([[b6-core-web-vitals-sd]]). Rendering a page's main content through streaming SSR is fine for crawlers, because the streamed chunks are part of the same HTML response.

> [!WARNING] Dynamic rendering is a workaround, not a strategy
> Serving prerendered HTML only to bots (by user-agent) was once recommended for JavaScript-heavy sites. Google now describes it as a workaround and recommends SSR, static rendering or hydration instead. Showing bots different content from users risks being treated as cloaking.

```quiz
Q: A product page is client-rendered and sets its title in a `useEffect`. Google indexes it correctly, but links shared in a chat app show a generic title. Why?
- [ ] The chat app caches titles for a week
- [x] Link-preview bots read only the initial HTML and do not run JavaScript
- [ ] `useEffect` does not run in Chromium
- [ ] The canonical URL is wrong
> Googlebot renders JavaScript in a deferred stage, so it eventually sees the title. Most preview bots fetch the HTML once and parse it without executing scripts, so they see the shell's default title. Generating metadata on the server fixes both.
```

## Forms, Checkout & Conversion UX {#b6-forms-checkout-ux}

**Conversion** is the share of visitors who complete a goal: sign up, subscribe, buy. Forms sit at the point of conversion, and checkout is the most expensive form on the web: the Baymard Institute's long-running research puts average documented cart abandonment around 70%, with complicated checkouts, forced account creation and unexpected costs among the top stated reasons. Frontend architecture influences several of those reasons directly: how long the form is, how it validates, whether it loses input, whether a double click charges twice, and whether it works with assistive technology and autofill.

### Fewer, better fields

Every field costs completion. Ask only for what the order needs, and let the browser fill the rest. Correct `autocomplete` tokens (`email`, `given-name`, `postal-code`, `cc-number`, `cc-exp`) let browsers and password managers fill the form in one tap. Correct `type` and `inputmode` attributes (`type="email"`, `inputmode="numeric"` for card numbers and codes) bring up the right mobile keyboard. Offer **guest checkout**; ask to create an account after the order, when the user has a reason. Use address lookup and wallet payments (Apple Pay, Google Pay, Payment Request API) where available, because they skip most fields entirely.

### Validation that helps

Validation timing decides whether a form feels helpful or hostile. Validating on every keystroke shows "Invalid email" while the user is still typing the first letter. Validating only on submit makes the user hunt for problems. The pattern that tests well is: **validate a field when the user leaves it (on blur), then re-validate on each change once it has shown an error**, so the error disappears as soon as it is fixed. On submit, validate everything, show an error summary at the top that links to each field, and move focus to it.

Error messages should say how to fix the problem ("Enter the 3 digits on the back of your card"), sit next to the field, and be associated with it via `aria-describedby` with `aria-invalid="true"` on the input ([[b4-accessible-forms]]). Client-side validation is a convenience only; the server validates again and its errors (card declined, item out of stock, address undeliverable) must map back to the right field or step without clearing the form.

### Never lose input, never charge twice

Two failures destroy conversion and trust. The first is lost input: a session expires, a network error occurs, or the user goes back a step, and the form is empty. Keep form state above individual steps, persist drafts (not card data) to `sessionStorage` for long forms, and on a `401` refresh the session and resubmit rather than redirecting away. Native forms with server actions also help: in React 19 a `<form action={...}>` works through progressive enhancement before hydration with frameworks that support server actions, so a user on a slow phone can submit before the bundle finishes loading ([[b4-form-actions]]).

The second is a **duplicate submission**. Users double-click, the network times out and they press "Try again", or a retry fires automatically. If each request creates an order, they are charged twice. The defence has two layers: the client prevents concurrent submits, and an **idempotency key** generated once per checkout attempt lets the server recognise repeats. Payment providers such as Stripe accept an `Idempotency-Key` header for exactly this reason.

```js title="checkout.js"
// The server remembers each idempotency key, so a repeated submit is harmless.
const orders = new Map();
async function placeOrderOnServer(key, cart) {
  if (orders.has(key)) return { ...orders.get(key), replayed: true };
  const order = { id: `ord_${orders.size + 1}`, total: cart.total };
  orders.set(key, order);
  return { ...order, replayed: false };
}

function createCheckout(cart) {
  // One key per checkout attempt, created before the first click.
  const key = crypto.randomUUID();
  let inFlight = null;
  return function submit() {
    // A double click while the first request is pending reuses the same promise.
    inFlight ??= placeOrderOnServer(key, cart).finally(() => { inFlight = null; });
    return inFlight;
  };
}

const submit = createCheckout({ total: 42 });
const [a, b] = await Promise.all([submit(), submit()]);
console.log(a, b === a ? "(same promise)" : "");
// Network dropped the response; the user presses "Try again".
console.log(await submit());
console.log("orders stored:", orders.size);
```

```output
{ id: 'ord_1', total: 42, replayed: false } (same promise)
{ id: 'ord_1', total: 42, replayed: true }
orders stored: 1
```

The two simultaneous clicks share one in-flight promise, so only one request is sent. The later "Try again" sends a second request, but with the same key, so the server returns the existing order instead of creating another; only one order is stored. In a real app the key is created when the checkout step mounts (and kept if the page reloads mid-payment), the button is disabled with a "Placing order…" label while pending, and a new key is generated only if the user changes the cart. The client-side guard alone is not enough: two tabs, a reload, or a lost response all bypass it, which is why the server-side key matters most. See [[b6-retry-fallback]] for when automatic retries are safe.

### Checkout structure and trust

Show the full cost, including shipping and tax, as early as possible; surprise costs at the last step are a leading abandonment reason. Keep a visible order summary. Split long checkouts into a few clear steps with a progress indicator, but do not split for its own sake: a single page with sections often works as well. Each step should have its own URL so the back button works and analytics can measure drop-off per step. Mark checkout and account pages `noindex`, since they have no search value.

Third-party payment fields (hosted iframes from the payment provider) keep card data off your servers, reducing your PCI DSS scope, and should be loaded early so they are ready when the user reaches the payment step. Measure the funnel: step views, field-level errors, submit failures by error kind, and time to complete, so changes are judged by data rather than taste.

```quiz
Q: Which design best prevents duplicate orders when a payment request's response is lost?
- [ ] Disable the button after the first click
- [ ] Show "Order failed" and let the user resubmit
- [x] Send an idempotency key generated once per checkout attempt, and reuse it on retries
- [ ] Retry automatically until a response arrives
> Disabling the button stops double clicks but not reloads, other tabs or a deliberate "Try again" after a lost response. An idempotency key lets the server detect that the second request is the same order and return the original result, so every path is safe.
```

## In real systems

Large e-commerce and content sites render product, category and article pages on the server or statically, with client-side navigation after load, and monitor indexing through Google Search Console coverage reports. SEO metadata is generated from the same data layer as the page, so titles and structured data cannot drift from content. Teams run automated checks in CI that fetch rendered HTML for key routes and assert a title, a canonical, an `<h1>` and a `200` status. Checkout teams A/B test field changes and watch per-step drop-off, and payment requests always carry idempotency keys.

## Trade-offs and alternatives

SSR for SEO costs server compute and adds hydration work; static generation with revalidation is usually cheaper for catalog pages. Not every route needs SEO: dashboards and checkout behind login can be client-rendered and `noindex`. Multi-step checkouts help on mobile and with analytics but add navigation; single-page checkouts are faster for returning users with saved details. Wallet payments raise conversion but depend on device support, so the card form remains necessary.

## Common mistakes

- **Content only after client fetch on indexable pages.** Crawlers may index an empty shell, and preview bots always will. Render it on the server.
- **`200` status on not-found pages.** Creates soft 404s; return a real `404` from the server.
- **Same title and description on every page.** Results become indistinguishable; generate them per route.
- **Unescaped data in meta tags or JSON-LD.** Breaks markup and opens XSS; escape attributes and `<` in JSON.
- **Blocking a page in `robots.txt` to deindex it.** The crawler cannot see `noindex`; use `noindex` and allow crawling.
- **Clearing the form on a server error, or relying only on a disabled button against double submits.** Keep state, use idempotency keys.

## Interview perspective

In a design question like "design an e-commerce product page" or "design a checkout", a strong answer mentions crawlability without being asked: product and category pages are server-rendered or static with per-route metadata, canonical URLs and structured data; checkout is `noindex` and client-driven. For checkout, cover validation timing, accessible errors, preserving input across failures, idempotent order submission, and funnel metrics. Interviewers often follow up with *"how do you handle filters in URLs?"* (keep shareable filter state in the query string, canonicalise non-valuable combinations) and *"what if the user double-clicks Pay?"* (pending state plus idempotency key).

## Practice

1. Add `brand` and `image` to the JSON-LD in `productHead`, and write a test that a product named `</script><script>alert(1)</script>` produces no closing script tag in the output.
2. Extend `canonicalUrl` so that `colour=Red` and `colour=red` produce the same URL, and decide whether that is safe.
3. Sketch the URL scheme for a store with categories, filters, sorting and pagination. Mark which combinations are indexable.
4. Design the validation behaviour for a card form: which errors appear on blur, which on submit, and which come from the server.

## Quick revision {#quick-revision}

- Google crawls HTML, renders JavaScript later in a queue, then indexes. Preview bots and many crawlers never run JS.
- Indexable routes: SSR or SSG with content, `<h1>`, real `<a href>` links, unique title and description, canonical, OG tags, JSON-LD.
- Correct status codes: `404`/`410` for missing, `301` for moved; avoid soft 404s.
- Escape metadata; escape `<` in JSON-LD. Structured data must match visible content.
- One canonical URL per content: normalise host, protocol, trailing slash, parameter set and order; drop tracking params.
- No hash routing for content; paginate with links; control faceted URLs; `robots.txt` blocks crawling, `noindex` blocks indexing.
- CWV are a ranking signal; SSR, reserved dimensions and less JS help both SEO and UX. Dynamic rendering is a workaround.
- Checkout: fewer fields, `autocomplete`/`inputmode`, guest checkout, wallets, total cost early.
- Validate on blur, then on change; error summary on submit; `aria-describedby`/`aria-invalid`; server validation authoritative.
- Preserve input on every failure; prevent concurrent submits and use idempotency keys for orders.

## Key takeaways {#key-takeaways}

- Server-rendered HTML with correct metadata is the reliable way to be understood by every crawler and preview bot.
- Duplicate URLs dilute ranking; canonicalisation is an architectural rule, enforced in links, sitemaps and tags.
- Metadata is generated from data and must be escaped like any other output.
- Checkout conversion depends on field count, validation timing, preserved input and visible costs.
- Idempotency keys make order submission safe against double clicks, reloads and lost responses.
