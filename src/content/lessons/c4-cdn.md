---
summary: A Content Delivery Network (CDN) is a worldwide fleet of caching reverse proxies that serves your content from a location near each user. You will learn how edge caches decide what to store and for how long, how origin shield protects your servers, how to update cached content safely, and how anycast and geo-routing send each user to a nearby edge.
difficulty: intermediate
minutes: 50
objectives:
  - Explain why distance dominates latency for global users and how a CDN shortens it
  - Predict whether an edge will cache a response from its Cache-Control headers and cache key
  - Design a tiered cache with origin shield and estimate how it reduces origin load
  - Choose between versioned asset URLs, purges and short TTLs for updating content
  - Compare anycast and DNS-based geo-routing and describe how each fails over
---

## Introduction

Light in optical fibre travels about 200,000 km per second, roughly two thirds of its speed in a vacuum. A user in Sydney talking to a server in Frankfurt is about 16,500 km away in a straight line and further along real cable routes, so one round trip takes at least 165 ms and in practice often 250 ms or more. Opening an HTTPS connection costs one round trip for TCP and at least one more for TLS 1.3 before the first byte of the page is even requested; a page that then fetches its scripts, styles and images adds more. No amount of server tuning removes that delay, because it is physics.

A **Content Delivery Network (CDN)** removes most of it by moving content closer. A CDN operates hundreds of data centres around the world, called **Points of Presence (PoPs)** or **edge locations**. Each runs [[c4-reverse-proxies|reverse proxies]] with large caches. The user's request goes to a nearby PoP — maybe 10 ms away — which answers from its cache when it can, and otherwise fetches from your server, called the **origin**, and keeps a copy for the next user.

That one idea delivers several benefits:

- **Lower latency** — handshakes and cached responses happen over a short distance.
- **Less origin load** — most requests for popular content never reach your servers.
- **Resilience** — the CDN absorbs traffic spikes and many denial-of-service attacks with its far larger capacity, and can serve stale content if the origin is down.
- **Edge features** — TLS termination near the user, compression, image resizing, web application firewalls and small edge functions.

Well-known CDNs include Cloudflare, Akamai, Fastly, Amazon CloudFront ([[c15-cloudfront]]), Google Cloud CDN and Azure Front Door. They differ in features and pricing, but the mechanisms in this lesson are shared.

## Before you start

- [[c4-http-caching]] and [[c4-cache-control]] — the `Cache-Control` directives a CDN obeys. This lesson recaps the ones that matter at the edge.
- [[c4-etag-last-modified]] — conditional requests, used when a cached copy must be revalidated.
- [[c4-dns]] — how a name becomes an address, since DNS is one of the two ways users are steered to a PoP.
- [[c4-reverse-proxies]] — a CDN edge is a reverse proxy with a cache.

## The intuition

Think of a publisher with one warehouse and bookshops in every city. A reader asking a local shop for a popular book gets it immediately from the shelf. If the shop does not have it, it orders from the warehouse, and keeps a copy or two because someone else will probably ask. The warehouse only hears from shops, not from millions of readers. When a new edition comes out, the publisher has a problem: shops still hold the old one. It can recall the old copies (purge), wait for them to sell out (expiry), or give the new edition a different ISBN so nobody can confuse the two (versioning).

The analogy breaks in one useful way: a CDN copy costs almost nothing to make, so an edge can hold content for *every* reader nearby, but it can only serve what your headers say is safe to share. A shop would never hand reader A's personal letter to reader B; a misconfigured CDN can, which is why most of this lesson is about rules.

```mermaid title="Request path through a CDN"
flowchart LR
    U1[User in Sydney] --> E1["Edge PoP Sydney"]
    U2[User in Tokyo] --> E2["Edge PoP Tokyo"]
    E1 -- miss --> S["Shield PoP Singapore"]
    E2 -- miss --> S
    S -- miss --> O["Origin in Frankfurt"]
```

## Edge caching and origin shield {#c4-edge-cache}

**Edge caching** means storing responses in the CDN's PoPs so that later requests for the same content are answered there without contacting the origin. A request answered from the cache is a **cache hit**; one that has to go to the origin is a **cache miss**. The share of requests that are hits is the **cache hit ratio**, the number that decides how much a CDN helps.

### The cache key

To know whether it has a response already, the edge computes a **cache key** from the request — by default, roughly the host and the full URL including the query string. Two requests with the same key get the same cached response.

The cache key is where many problems start:

- If `?utm_source=newsletter` is part of the key, every marketing link creates its own cache entry for the same page, and the hit ratio collapses. CDNs let you drop or allow-list query parameters in the key.
- If the response varies by something that is *not* in the key — language, device, logged-in user — the edge will serve one user's variant to everyone. The origin must declare this with the `Vary` response header (for example `Vary: Accept-Encoding`), which adds the named request headers to the key, or the CDN must be configured to include them. `Vary: Cookie` or `Vary: User-Agent` technically works but splits the cache into so many variants that it is nearly useless. See [[c4-vary]].

### What the edge stores, and for how long

The CDN follows HTTP caching rules (RFC 9111), and most also let you override them in CDN configuration. The directives that matter at the edge:

| Response header | Meaning for a shared cache such as a CDN |
|---|---|
| `Cache-Control: public, max-age=31536000, immutable` | May store; fresh for one year; the content at this URL will never change |
| `Cache-Control: max-age=60, s-maxage=600` | Browsers keep it 60 s; shared caches keep it 600 s (`s-maxage` applies only to shared caches) |
| `Cache-Control: no-cache` | May store, but must revalidate with the origin before every use |
| `Cache-Control: private, max-age=300` | Only the user's own browser may store it; a CDN must not |
| `Cache-Control: no-store` | Nobody may store it |
| `Cache-Control: max-age=60, stale-while-revalidate=30` | After 60 s, may serve stale for up to 30 s more while refetching in the background |
| `Cache-Control: max-age=60, stale-if-error=86400` | If the origin errors, may serve stale for up to a day |

`stale-while-revalidate` and `stale-if-error` come from RFC 5861; most major CDNs honour them, but check your provider. Some CDNs also accept a CDN-only header — `CDN-Cache-Control` (RFC 9213) or vendor headers like `Surrogate-Control` — so you can give the edge a long lifetime while browsers get a short one.

The program below applies the main precedence rules to four header values. It is deliberately simplified — it ignores `Expires`, heuristic freshness for responses with no lifetime at all, and malformed input — but it shows how a shared cache reads the directives.

```java title="Main.java"
import java.util.*;

public class Main {
    // How long a shared cache (CDN) may serve a stored response without asking the origin.
    static long sharedTtl(String cacheControl) {
        Map<String, Long> d = new HashMap<>();
        for (String part : cacheControl.split(",")) {
            String[] kv = part.trim().toLowerCase().split("=");
            d.put(kv[0], kv.length > 1 ? Long.parseLong(kv[1]) : -1L);
        }
        if (d.containsKey("private") || d.containsKey("no-store")) return -1; // not storable
        if (d.containsKey("no-cache")) return 0;          // store, but revalidate each time
        if (d.containsKey("s-maxage")) return d.get("s-maxage"); // wins in shared caches
        return d.getOrDefault("max-age", 0L);
    }

    public static void main(String[] args) {
        String[] headers = {
            "public, max-age=31536000, immutable",
            "max-age=60, s-maxage=600",
            "no-cache",
            "private, max-age=300",
        };
        for (String h : headers) {
            long ttl = sharedTtl(h);
            String verdict = ttl < 0 ? "not stored" : ttl == 0 ? "revalidate" : ttl + "s";
            System.out.printf("%-38s -> %s%n", h, verdict);
        }
    }
}
```

```output
public, max-age=31536000, immutable    -> 31536000s
max-age=60, s-maxage=600               -> 600s
no-cache                               -> revalidate
private, max-age=300                   -> not stored
```

Notice the order of the checks. `private` and `no-store` are tested first because they forbid storage whatever else is present. `s-maxage` beats `max-age` for a shared cache, which is why the second header gives 600 seconds at the edge even though browsers will only keep it for 60.

### Revalidation

When a cached copy's lifetime runs out, it becomes **stale**, not useless. If the stored response had an `ETag` or `Last-Modified`, the edge sends a **conditional request** (`If-None-Match: "v7"`). If nothing changed, the origin replies `304 Not Modified` with no body, and the edge refreshes the copy's lifetime. That costs a round trip to the origin but not the transfer. See [[c4-etag-last-modified]].

### What a CDN caches: static and dynamic content

**Static assets** — JavaScript bundles, stylesheets, fonts, images, video segments, downloads — are the same for everyone and change only on deploy. They are the ideal CDN content and routinely reach hit ratios above 95%.

**Dynamic but shared** content — a product page, a news front page, a public API response — can be cached for seconds to minutes. Even `s-maxage=5` on a page receiving 1,000 requests per second means the origin sees about one request every 5 seconds per edge instead of 1,000 per second. This is called **micro-caching**.

**Personalised** content — a user's account page, their cart, anything that depends on a cookie or `Authorization` header — must not be shared. Mark it `private` or `no-store`. The CDN can still help by terminating TLS close to the user and keeping warm, reused connections to the origin over its own network, which shortens the slow part of the trip even with no caching at all.

> [!WARNING] The most damaging CDN bug
> If a personalised response is cached at the edge, the next user requesting that URL receives the first user's data. This has caused real incidents in which customers saw other customers' account details. Mark personalised responses `private` or `no-store` at the origin, and do not configure the CDN to ignore `Cache-Control` or cookies on routes that can return personal data. See [[c4-cache-privacy]].

### Origin shield and tiered caching

A CDN with 300 PoPs has a hidden problem: each PoP has its own cache. When a new file is published, up to 300 PoPs may each miss and each fetch it from the origin. For a popular file whose cache entry expires everywhere at about the same time, the origin sees a burst of identical requests from every PoP.

**Tiered caching** adds a middle layer. Edges that miss do not go to the origin; they ask a **parent** or **shield** PoP, which has its own cache. Only the shield goes to the origin. **Origin shield** is the name CloudFront and others use for designating one shield PoP (usually near the origin) through which all origin traffic passes; Fastly calls it *shielding*, Akamai *tiered distribution*, Cloudflare *tiered cache*.

Work through the arithmetic. A file with a 10-minute TTL is requested at 200 PoPs:

- **Without a shield:** each PoP misses once per 10 minutes, so the origin sees up to 200 requests per 10 minutes for that file.
- **With a shield:** the 200 edges miss into the shield, which misses once per 10 minutes, so the origin sees about **1** request per 10 minutes.

Shields also **collapse** simultaneous requests: if 50 edge misses for the same object arrive at the shield while it is already fetching it, the shield sends one request to the origin and answers all 50 from that one response. Edges do the same for their own users. This protects the origin from a **cache stampede**, where an expiring popular item triggers a flood of identical origin requests (see [[d5-cache-stampede]]).

The trade-offs: a miss that goes through the shield takes an extra hop, so the first request for an object may be slightly slower; the shield PoP is extra load the CDN may charge for; and if the shield is far from some edges, their misses travel further. For origins that are small, expensive to run, or slow, a shield is almost always worth it.

## Invalidation, purge and versioned assets {#c4-cache-invalidation}

**Cache invalidation** is the problem of making caches stop serving content that has changed. A CDN's strength — copies of your content in hundreds of places, each trusted for its TTL — becomes a weakness the moment you deploy a fix: the old version keeps being served until each copy expires or is removed. There are three tools, and good systems use all three for different kinds of content.

### Tool 1: versioned asset URLs (the default for static files)

The most reliable way to update a cached file is to **never update it**. Instead, publish the new content at a **new URL**. Build tools (Vite, webpack, Gradle plugins) put a hash of the file's content into its name:

```text
Before the deploy:  /assets/app.3f9a1c.js
After the deploy:   /assets/app.b72e04.js
```

The HTML page refers to the current name. Because a given URL's content can never change, it can be cached by browsers and CDNs for a year, marked `immutable`:

```http
GET /assets/app.b72e04.js HTTP/1.1

HTTP/1.1 200 OK
Cache-Control: public, max-age=31536000, immutable
```

This removes the invalidation problem for assets entirely. There is no window in which a user receives new HTML with an old script, or the reverse, as long as the HTML is fresh. It also makes rollbacks instant (the old files are still there) and lets old and new versions coexist during a gradual rollout. A content hash is better than a version counter or a `?v=2` query parameter: it changes only when the content changes, so unchanged files stay cached across deploys, and some caches are configured to ignore query strings.

The page that *references* the assets — `index.html`, or the server-rendered HTML — cannot be versioned, because users reach it by a fixed URL. Give it a short lifetime or `no-cache` with an `ETag`, so every visit checks for a new version cheaply.

> [!TIP] Keep old assets for a while
> Delete old hashed files a few deploys later, not immediately. A user who loaded the old HTML a minute before the deploy will still request the old script names, and a `404` for them breaks the page.

### Tool 2: purge (for content that must change in place)

A **purge** (or **invalidation**) is an instruction to the CDN, through its API or console, to remove or mark stale its cached copies of certain content in every PoP. The next request becomes a miss and fetches the new version. You purge when content must keep its URL: a corrected article, a replaced product image, a public API response after a data fix, or an emergency removal of something that should never have been published.

CDNs offer different granularity:

- **By URL or path** — `/products/42`, or a wildcard such as `/products/*` on CDNs that support it.
- **By tag** (Fastly *surrogate keys*, Cloudflare and Akamai *cache tags*) — the origin labels responses with a header like `Surrogate-Key: product-42 category-shoes`, and one purge of `product-42` removes every page that showed that product, whatever its URL. This is how large sites keep long TTLs on dynamic pages and still update them within seconds of a change.
- **Everything** — the emergency button, which sends the whole site's traffic to the origin at once.

Purges are not instant or free. Propagation to every PoP takes from well under a second to a few minutes depending on the provider and method, and some charge for them: CloudFront, for instance, includes a monthly allowance of invalidation paths and bills beyond it, counting a wildcard as one path. A purge also removes copies only from the CDN — **browsers that already stored the response keep it** for its own `max-age`. That is why `s-maxage` (long, at the edge, purgeable) combined with a short `max-age` (browser) is a common pattern for content that changes in place.

> [!MISTAKE] "Purge everything" after every deploy
> Purging the whole cache on each release turns every PoP cold at once and sends a traffic spike to the origin exactly when new code is running for the first time. Versioned assets need no purge; purge only the URLs or tags whose content actually changed.

### Tool 3: short TTLs and stale serving

For content that changes often and where slight staleness is acceptable — a stock-count badge, a "trending" list — skip explicit invalidation and use a short lifetime: `s-maxage=30, stale-while-revalidate=30`. Users get a response that is at most about a minute old; the edge refreshes in the background, so nobody waits for the origin. Adding `stale-if-error` lets the edge keep serving the last good copy if the origin fails, turning an origin outage into slightly old content instead of errors.

### Choosing

| Content | Strategy | Example headers |
|---|---|---|
| Built JS, CSS, fonts, images | Content-hashed file names, cache forever | `public, max-age=31536000, immutable` |
| HTML entry page | Always revalidate | `no-cache` with `ETag` |
| Shared pages and public API data that change in place | Long edge TTL, short browser TTL, purge by URL or tag on change | `max-age=60, s-maxage=86400` |
| Frequently changing, staleness acceptable | Short TTL with stale serving | `s-maxage=30, stale-while-revalidate=30` |
| Personal data | Never cache at the edge | `private` or `no-store` |

The general theory of cache invalidation, including database-backed caches, is in [[d5-cache-invalidation]]; CDN-specific TTL design is in [[d5-cdn-ttl-invalidation]].

## Anycast and geo-routing {#c4-anycast-geo-routing}

A CDN only lowers latency if each user actually reaches a *nearby* PoP. **Request routing** is how the CDN steers users, and there are two main techniques: **anycast**, which uses the internet's routing system, and **DNS-based geo-routing**, which gives different users different addresses. Both also provide failover when a PoP goes down.

### Anycast

Normally one IP address belongs to one machine or location; this is **unicast**. With **anycast**, the *same* IP address is announced from many locations at once. Every CDN PoP tells its neighbouring networks, using the **Border Gateway Protocol (BGP)** (see [[c4-ospf-bgp]]), "I can deliver traffic for `198.51.100.0/24`." Each router on the internet picks the route it prefers — usually the one with the shortest path through networks — so a user in Tokyo naturally reaches the Tokyo PoP and a user in Paris reaches the Paris PoP, while both connect to the same address.

```mermaid title="One anycast address, many locations"
flowchart LR
    T[User in Tokyo] --> RT[ISP routers] --> PT["Tokyo PoP announces 198.51.100.0/24"]
    P[User in Paris] --> RP[ISP routers] --> PP["Paris PoP announces 198.51.100.0/24"]
```

Anycast has attractive properties:

- **Simple for clients.** DNS can return one fixed address everywhere; no resolver tricks are needed.
- **Fast failover.** If a PoP fails, it stops announcing the prefix, and routers converge on the next best PoP — typically within seconds to a few minutes, with no DNS caches to wait out.
- **Attack absorption.** A distributed denial-of-service attack from bots worldwide is split across every PoP near the bots, instead of concentrating on one site. See [[c4-ddos-syn-flood]].

Its limits come from what BGP optimises. "Shortest" means fewest networks and the ISPs' own policies, not the fewest kilometres or milliseconds, so some users land on a PoP that is not the closest. And because the internet's routes can change mid-connection, a long-lived TCP connection could in principle be moved to a different PoP that knows nothing about it, breaking the connection. In practice routes are stable enough that anycast works well for HTTP, and providers engineer around the rare cases. Anycast was first used widely for DNS: the DNS root servers and large public resolvers such as `1.1.1.1` and `8.8.8.8` are anycast. Among CDNs, Cloudflare uses anycast across its whole network.

### DNS-based geo-routing

The other approach makes the **DNS answer** depend on where the request seems to come from. When a user resolves `cdn.shop.example`, the CDN's authoritative DNS server looks at the source of the query and returns the address of a PoP it judges best — by geography, measured latency, PoP load or health. Amazon CloudFront has traditionally used this approach, and DNS services such as Amazon Route 53 offer geolocation and latency-based routing policies for your own regions.

```mermaid title="DNS-based geo-routing"
sequenceDiagram
    participant B as Browser in Madrid
    participant R as ISP resolver in Madrid
    participant D as CDN authoritative DNS
    B->>R: cdn.shop.example?
    R->>D: cdn.shop.example? (from a Madrid resolver)
    D-->>R: 203.0.113.40 (Madrid PoP), TTL 60
    R-->>B: 203.0.113.40
    B->>B: connect to Madrid PoP
```

The strength of DNS routing is control: the CDN can make decisions with full knowledge of PoP load, health and measured performance, and can direct users anywhere, not only where BGP happens to lead. Its weaknesses come from DNS itself:

- **The DNS server sees the resolver, not the user.** A user in Madrid using a public resolver whose nearest instance is in another city may be sent to a PoP near the resolver. The **EDNS Client Subnet** extension (RFC 7871) lets resolvers pass a truncated client subnet to fix this, but not all resolvers send it, partly for privacy reasons.
- **Caching slows failover.** Answers are cached for their TTL — CDNs use short TTLs such as 20 to 60 seconds — and some resolvers and clients hold answers longer than told. When a PoP fails, users who cached its address keep trying it until their cache expires. See [[c4-dns-cache-ttl]].

### Combining them

Real CDNs often mix both: DNS chooses a region or a cluster, and anycast or local load balancing chooses the machines inside it. Large CDNs also run their own backbone, so once a request reaches the nearest PoP, any trip to the shield or origin travels over the CDN's managed network rather than the public internet.

The same two techniques also route users to *your own* regions in a multi-region deployment: latency- or geolocation-based DNS records (Route 53, Cloud DNS) send users to the nearest healthy region, and anycast-based services (such as AWS Global Accelerator or a cloud's global load balancer) give one static address in front of several regions. That is the global layer above the regional [[c4-load-balancers|load balancers]].

| | Anycast | DNS geo-routing |
|---|---|---|
| How users are steered | BGP routes to the nearest announcing PoP | Authoritative DNS returns a PoP address per query |
| What decides "nearest" | Network path and ISP policy | Resolver location (or client subnet), latency data, load |
| Failover speed | Seconds to minutes (route withdrawal) | Bounded by DNS TTL and resolver caching |
| Load awareness | Limited (cannot easily shift some users) | Fine-grained |
| Client sees | One address worldwide | Different addresses in different places |

## In real systems

A typical setup for a web application: the domain's DNS points `www` and `static` at the CDN; the CDN terminates TLS with your certificate and forwards misses to an origin — a load balancer for the app and object storage (such as Amazon S3) for static files. Build output is uploaded with hashed names and year-long `immutable` headers; HTML is served with `no-cache`; public pages get a short `s-maxage`; account pages and APIs that use cookies or tokens are `private` or bypass the cache entirely. The origin is locked down so it accepts traffic only from the CDN (by IP allow-list, a secret header, or the provider's private origin access feature, such as CloudFront's origin access control for S3), otherwise attackers could bypass the CDN's protection. See [[c15-cloudfront-cdn-basics]] and [[d5-cdn]] for the AWS service and the system-design view.

Engineers watch the cache hit ratio (overall and per path), origin request rate, edge `5xx` versus origin `5xx`, and the response headers CDNs add for debugging (names vary: `Age`, `X-Cache: Hit from cloudfront`, `CF-Cache-Status: HIT`). A sudden drop in hit ratio usually means a cache-key change (a new query parameter, a new `Vary`) or a deploy that changed asset names without the HTML being updated.

## Trade-offs and alternatives

A CDN gives global latency, origin offload and attack absorption for a modest price per gigabyte, and for static assets there is little reason not to use one. Its costs are a new place for bugs that only appear in production (personal data cached, stale content after deploys, wrong cache keys), less direct visibility (you debug through response headers and provider logs), dependence on a provider whose outages become yours, and egress pricing that can surprise you at high volume.

For a purely regional audience close to the origin, a CDN adds less: latency gains are small, though offload and protection still help. Content that is entirely personalised gains mostly from edge TLS termination and connection reuse, not caching. Some teams run a **multi-CDN** setup, with DNS steering between two providers, to survive a provider outage, at the cost of keeping configuration and purges in sync across both.

## Common mistakes

- **Caching personalised responses.** One user's data is served to others. Mark them `private` or `no-store` and never force-cache cookie-bearing routes.
- **Long TTLs on unversioned files.** `app.js` cached for a year cannot be updated without purges, and browsers keep it anyway. Use content-hashed names.
- **Caching `index.html` for a long time.** Users keep loading old HTML that points to old assets. Use `no-cache` with an `ETag`.
- **Tracking parameters in the cache key.** Every campaign link is a miss. Strip or allow-list query parameters.
- **Purging everything on every deploy.** Cold caches everywhere and an origin spike. Version assets; purge only what changed.
- **Leaving the origin publicly reachable.** Attackers go around the CDN. Accept origin traffic only from the CDN.
- **Assuming a purge clears browsers.** It clears the CDN only. Keep browser `max-age` short for content that changes in place.

## Interview perspective

**"How does a CDN make a site faster?"** Shorter distance for handshakes and cached responses, origin offload, connection reuse over the CDN's network. Mention cache hit ratio as the measure.

**"How do you deploy a new frontend without users getting stale files?"** Content-hashed asset names cached forever, HTML with `no-cache`, keep old assets for a while. Strong answers explain why `?v=2` is weaker.

**"What is origin shield?"** A designated mid-tier cache through which edge misses pass, collapsing many PoP misses into one origin request. Give the 200-to-1 arithmetic.

**"Anycast versus DNS routing?"** Same address announced everywhere and chosen by BGP, versus different answers per resolver. Compare failover speed (route withdrawal versus TTL) and the resolver-location problem.

**Follow-up: "A user reports seeing someone else's account page."** Personalised response cached at the edge: check `Cache-Control`, `Vary`, CDN overrides; purge immediately; fix the headers.

## Practice

1. For each response, write the `Cache-Control` header you would send and justify it: a hashed CSS file, the site's `index.html`, a product page that changes a few times a day, a user's order history, a JSON list of today's top 10 products.
2. A file with a 5-minute edge TTL is requested from 120 PoPs. Estimate origin requests per hour for that file with and without an origin shield. What does request collapsing add?
3. A marketing team adds `?ref=...` to every link and the hit ratio drops from 92% to 40%. Explain why and fix it.
4. Your CDN uses DNS routing with a 60-second TTL and a PoP goes down. Describe what users experience over the next few minutes, and how the same failure would look with anycast.

```quiz
Q: A response carries `Cache-Control: max-age=60, s-maxage=3600`. How long may a CDN edge serve it without revalidating?
- [ ] 60 seconds, because `max-age` always applies
- [x] 3,600 seconds, because `s-maxage` overrides `max-age` for shared caches
- [ ] Forever, until purged
- [ ] It may not store it, because two lifetimes conflict
> `s-maxage` applies only to shared caches such as CDNs and takes precedence over `max-age` there. Browsers, which are private caches, ignore `s-maxage` and keep the response for 60 seconds.
```

```quiz
Q: Why can `app.b72e04.js` safely be cached for a year with `immutable`?
- [ ] Because JavaScript rarely changes
- [ ] Because the CDN purges it automatically on deploy
- [x] Because the name contains a hash of the content, so new content always gets a new URL
- [ ] Because browsers revalidate immutable files daily
> Content-hashed names mean the content at a URL can never change; a new build produces a new name and the HTML points to it. No purge is needed, and unchanged files keep their names and stay cached across deploys.
```

```quiz
Q: 200 edge PoPs each miss on the same object once per TTL. With an origin shield in front of the origin, roughly how many origin fetches happen per TTL?
- [ ] 200
- [ ] 100
- [x] About 1
- [ ] 0, because the shield never contacts the origin
> All edge misses go to the shield, which fetches from the origin once per TTL and collapses simultaneous misses. It still has to fetch at least once, so the answer is not zero.
```

```quiz
Q: A PoP fails. Why does an anycast CDN usually recover faster than one relying on DNS geo-routing?
- [ ] Anycast uses UDP, which has no connections to break
- [x] The failed PoP's route is withdrawn and routers move traffic elsewhere, with no DNS caches holding the old address
- [ ] DNS routing cannot detect failed PoPs
- [ ] Anycast clients retry three times automatically
> With anycast the address stays the same and only the route changes, so recovery follows BGP convergence. With DNS routing, resolvers and clients may keep using the cached address of the dead PoP until the TTL (or longer, if they ignore it) expires.
```

## Quick revision {#quick-revision}

- CDN: worldwide PoPs running caching reverse proxies; users hit a nearby edge; misses go to the origin. Benefits: latency, origin offload, attack absorption, edge TLS and features.
- Cache key: host + URL (+ query) by default; `Vary` adds request headers. Strip tracking parameters; avoid `Vary: Cookie`/`User-Agent`.
- Shared-cache rules: `private`/`no-store` → not stored; `no-cache` → store but revalidate; `s-maxage` beats `max-age` at the edge; `immutable` for never-changing URLs; `stale-while-revalidate`, `stale-if-error` (RFC 5861); `CDN-Cache-Control` (RFC 9213) for CDN-only lifetimes.
- Stale copies revalidate with `If-None-Match` → `304`.
- Static assets: high hit ratio. Shared dynamic: micro-cache seconds to minutes. Personal: never cache at edge — the worst CDN bug is serving one user's data to another.
- Origin shield / tiered cache: edges miss into one shield, which fetches once; also collapses concurrent misses (stampede protection). Cost: extra hop on misses.
- Invalidation tools: content-hashed URLs with year-long `immutable` (default for assets, keep old files a while); purge by URL, wildcard or tag/surrogate key (not instant, may cost, does not clear browsers); short TTL + stale serving.
- HTML entry page: `no-cache` + `ETag`. Never purge everything on routine deploys.
- Anycast: one IP announced via BGP from all PoPs; nearest by network path; fast failover by route withdrawal; spreads DDoS. Used by root DNS, `1.1.1.1`, Cloudflare.
- DNS geo-routing: answer depends on resolver location (EDNS Client Subnet helps); fine control over load; failover limited by TTL and caching.
- Lock the origin so only the CDN can reach it.

## Key takeaways {#key-takeaways}

- A CDN beats the speed of light by moving TLS handshakes and cached content close to users; the cache hit ratio measures how much it helps.
- The origin's `Cache-Control`, `Vary` and the CDN's cache-key rules decide what is shared, so personalised responses must be explicitly marked private.
- Origin shield turns misses from hundreds of PoPs into roughly one origin request and protects against stampedes.
- Version static assets by content hash and cache them forever; reserve purges for content that must change in place, and remember purges do not reach browsers.
- Anycast steers users through internet routing and fails over quickly; DNS geo-routing offers finer control but is bounded by resolver location and caching.
