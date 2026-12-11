---
summary: Amazon CloudFront is AWS's content delivery network, which caches responses at edge locations near users so pages load faster and your origin does less work. You will learn distributions, origins, cache behaviors and cache keys, how TTLs and invalidation keep content fresh, and how to serve a private S3 bucket over HTTPS with Origin Access Control.
difficulty: intermediate
minutes: 55
objectives:
  - Trace a request through a CloudFront edge location, regional edge cache and origin, and explain hits, misses and the Age header
  - Design cache behaviors and cache keys that separate static assets, HTML and APIs safely
  - Choose TTLs and a cache-busting strategy, and explain why hashed filenames beat invalidations
  - Configure HTTPS with an ACM certificate in us-east-1 and the right viewer and origin protocol policies
  - Lock an S3 origin to CloudFront using Origin Access Control and explain how it replaces OAI
---

## Introduction

A user in Sydney opens your React app, whose files live in an S3 bucket in `us-east-1`. Each request crosses the Pacific: a round trip of roughly 200 milliseconds before a single byte arrives, multiplied by the TLS handshake and every file the page needs. Users in Virginia get the same files in 10 milliseconds. Meanwhile your bucket or ALB serves every request from every user, including the millionth download of the same logo.

A **Content Delivery Network (CDN)** fixes both problems by keeping copies of responses in many places close to users. The first Sydney user's request for `app.3f9a1c.js` travels to Virginia; the copy that comes back is stored in Sydney, and every later Sydney user gets it from there. Users get lower latency, your origin gets a fraction of the traffic, and large traffic spikes land on the CDN's capacity instead of yours.

**Amazon CloudFront** is AWS's CDN. It runs hundreds of edge locations worldwide plus a smaller set of larger regional caches. Beyond caching it terminates TLS close to users, speaks HTTP/2 and HTTP/3 to browsers, absorbs much of the load of a DDoS attack, can run small functions on each request, and can keep an S3 bucket entirely private while still serving its files. It sits in front of most static websites on AWS and many APIs.

## Before you start

- [[c4-http-caching]] and [[c4-cache-control]] — `Cache-Control`, `max-age`, `s-maxage`, `ETag`. CloudFront obeys these, so this lesson builds directly on them.
- [[c4-cdn]] or [[d5-cdn]] — the general CDN idea, if you have not met it.
- [[c15-s3]] and [[c15-s3-static-hosting]] — buckets, objects and bucket policies.
- [[c15-load-balancers]] — an ALB is the usual dynamic origin.
- [[c4-tls]] — certificates and SNI.

## The intuition

Picture a publisher with one central warehouse and a network of local bookshops. When a customer asks a shop for a book it does not stock, the shop orders one from the warehouse, sells it, and keeps a copy on its shelf for the next customer. Popular books end up in every shop; obscure ones stay in the warehouse. Each copy has a "sell by" date, after which the shop checks with the warehouse whether a new edition exists.

The warehouse is the **origin**, the shops are **edge locations**, the shelf copy is a **cached object**, and the sell-by date is its **TTL**. The analogy has two limits. A bookshop's shelf is permanent until the book sells out, while an edge cache evicts objects that are rarely requested even before their TTL ends, so "cached for a year" means "*at most* a year". And a bookshop sells the same book to everyone, while a CDN must be told when a response is personal, or it will happily hand one customer's account page to the next.

## Distributions and the request path

You configure CloudFront by creating a **distribution**. A distribution has a domain name such as `d111111abcdef8.cloudfront.net`, optionally your own names (`www.example.com`), one or more **origins**, and **cache behaviors** that map URL paths to origins and caching rules. It is a global resource: there is no region to choose, and changes deploy to all edge locations over a few minutes.

When a viewer requests `https://www.example.com/static/app.3f9a1c.js`:

1. DNS resolves `www.example.com` (an alias record in [[c15-route53]]) to addresses of a nearby edge location.
2. The edge terminates TLS and matches the path to a cache behavior, which defines the **cache key**.
3. If the edge has a fresh copy for that key, it returns it: a **cache hit**.
4. Otherwise it asks a **regional edge cache**, a larger, longer-retention cache shared by many edge locations. Hit there, and the object travels back and is stored at the edge.
5. Otherwise the regional cache fetches from the **origin**, stores the response and passes it back.

```mermaid title="Request path through CloudFront"
sequenceDiagram
  participant V as Viewer (Sydney)
  participant E as Edge location
  participant R as Regional edge cache
  participant O as Origin (S3, us-east-1)
  V->>E: GET /static/app.3f9a1c.js
  alt hit at edge
    E-->>V: 200, X-Cache Hit from cloudfront
  else miss at edge
    E->>R: forward
    alt hit at regional cache
      R-->>E: object
    else miss
      R->>O: GET /static/app.3f9a1c.js
      O-->>R: 200, Cache-Control max-age=31536000
    end
    E-->>V: 200, X-Cache Miss from cloudfront
  end
```

Two response headers make this visible. `X-Cache: Hit from cloudfront` or `Miss from cloudfront` says what happened at the edge (`RefreshHit` means the edge revalidated with the origin and got `304 Not Modified`). `Age: 512` on a hit is how many seconds the object has been in cache. A third, `X-Amz-Cf-Pop`, names the edge location, which helps when users in different places see different content.

An optional **Origin Shield** adds one more designated regional cache in front of the origin, so that misses from all over the world collapse into one place. It costs extra and is worth it for origins that are expensive to hit, such as image processing or live video packaging.

## CDN Caching & Origins {#c15-cloudfront-cdn-basics}

**CDN caching** in CloudFront means storing an origin's responses at edge locations and serving later identical requests from that copy until it expires. Three decisions control it: which **origin** a request goes to, which parts of the request form the **cache key** (what counts as "identical"), and how long the copy stays fresh (**TTL**). Getting these right is the difference between a CDN that serves 95% of traffic from the edge, one that passes every request through, and one that serves stale or private data.

### Origins

An **origin** is where CloudFront fetches content on a miss. There are two families:

- **S3 bucket origins** use the bucket's REST endpoint (`my-bucket.s3.us-east-1.amazonaws.com`). CloudFront can sign requests to it, which is what lets the bucket stay private (next section).
- **Custom origins** are any HTTP server reachable on the internet: an ALB, an API Gateway endpoint, an S3 *website* endpoint, an EC2 instance, or a server outside AWS. Since 2024 CloudFront can also reach ALBs and EC2 instances in private subnets through **VPC origins**.

An **origin group** pairs a primary and secondary origin for **origin failover**: if the primary returns one of the status codes you list (for example 500, 502, 503, 504) or cannot be reached, CloudFront retries the request against the secondary. This applies to `GET`, `HEAD` and `OPTIONS` requests.

### Cache behaviors

A **cache behavior** is a path pattern plus everything CloudFront should do for matching requests: which origin, which HTTP methods are allowed, the viewer protocol policy, the cache policy, the origin request policy, and attached functions. Behaviors are evaluated in order and the first matching path pattern wins; the **default behavior** (`*`) catches everything else.

A typical single-page app with an API:

| Order | Path pattern | Origin | Caching |
|---|---|---|---|
| 1 | `/api/*` | ALB | Disabled; all headers, cookies and query strings forwarded |
| 2 | `/static/*` | S3 | Long TTL, cache key is path only |
| default | `*` | S3 | Short TTL (for `index.html`) |

One distribution, one domain, no CORS configuration needed between the app and its API because they share an origin from the browser's point of view.

### The cache key

The **cache key** is the set of request properties that identify a cached object. By default it is the domain and path, so `/logo.png` is one object no matter who asks. A **cache policy** adds selected query strings, headers and cookies to the key.

Every extra element divides the cache. Include the `Accept-Language` header and you store one copy per language string browsers send, and there are thousands of variants. Include all query strings, and `?utm_source=newsletter` and `?utm_source=twitter` become separate misses for the same page. The rule is to put into the key exactly what changes the response, and nothing else.

That is separate from what the origin *receives*. An **origin request policy** forwards headers, cookies or query strings to the origin without putting them in the cache key, for example a `CloudFront-Viewer-Country` header the origin uses for logging. Values that are in the cache key are always forwarded.

AWS provides managed policies for the common cases. `CachingOptimized` keys on path only (plus compression support), with minimum TTL 1 second, default 86,400 seconds (24 hours) and maximum 31,536,000 seconds (one year). `CachingDisabled` sets all TTLs to 0, used for APIs. `AllViewerExceptHostHeader` is a common origin request policy for API Gateway and ALB origins.

> [!WARNING] Personalised responses and the cache key
> If `/api/me` is cached with a key that ignores the `Authorization` header or session cookie, the first user's profile is served to everyone who asks next. Either disable caching for personalised paths, or have the origin send `Cache-Control: private` or `no-store`, which CloudFront respects. Never cache a response that sets a cookie for a user unless the key includes that user's identity.

### TTLs: who decides how long

Each object's lifetime comes from the origin's headers, bounded by the cache policy's minimum and maximum TTL:

- If the origin sends `Cache-Control: max-age` or `s-maxage` (which wins for shared caches like CloudFront), or `Expires`, CloudFront uses that value, clamped to the policy's minimum and maximum.
- If the origin sends nothing, CloudFront uses the policy's **default TTL**.
- `Cache-Control: no-cache`, `no-store` or `private` mean CloudFront does not cache the object if the policy's minimum TTL is 0. A minimum TTL above 0 overrides them, which is why `CachingOptimized` with min TTL 1 will hold even `no-cache` responses for a second.

After an object's TTL expires, CloudFront does not throw it away immediately. On the next request it revalidates with the origin using `If-None-Match` or `If-Modified-Since`; a `304` refreshes the copy without transferring the body.

Some status codes are cached too. Error responses such as `404` or `503` are cached for 10 seconds by default (the error caching minimum TTL, configurable per status code), so a short origin outage does not stampede the origin with retries.

### Static versus dynamic content

The strongest strategy for static assets is **content-hashed filenames** with a one-year TTL. Build tools such as Vite and webpack name files after a hash of their contents: `app.3f9a1c.js`. When the code changes, the file name changes, so the old cached object is never asked for again and the new name is a guaranteed miss on first request. Serve these with `Cache-Control: public, max-age=31536000, immutable` (see [[b3-cache-busting]]).

The entry point that references those names, `index.html`, cannot be renamed, so it gets a short TTL (`max-age=60`, or `no-cache` with revalidation through ETag) so a deployment is visible within a minute.

Dynamic API responses are usually not cached (`CachingDisabled`). CloudFront still helps them: TLS terminates near the user, CloudFront keeps persistent connections to the origin across AWS's network, and HTTP/2 or HTTP/3 to the browser reduces connection setup. For read-heavy public endpoints (product catalog, exchange rates), a few seconds of caching with a key that includes the relevant query strings can remove most origin load.

### Invalidation

An **invalidation** tells CloudFront to discard objects matching paths such as `/index.html` or `/docs/*` at every edge before their TTL expires. The next request for those paths is a miss. Invalidations usually complete in a minute or two, but are not instant, and they cost money past a free allowance: the first 1,000 paths per month are free, then a charge per path, where a wildcard path such as `/*` counts as one path.

```bash title="invalidate.sh"
aws cloudfront create-invalidation \
  --distribution-id E1ABCDEF2GHIJK \
  --paths "/index.html" "/manifest.json"
```

Invalidation is the right tool for mistakes ("we published the wrong PDF") and for the few files that cannot be versioned. It is the wrong tool as the main deploy mechanism: invalidating `/*` on every deploy throws away the cache for all assets, sends a burst of misses to the origin, and still leaves a window where some edges have new HTML pointing at old assets or the reverse. Hashed filenames avoid both.

### Edge functions

**CloudFront Functions** are lightweight JavaScript functions that run at edge locations on viewer request and viewer response events, with sub-millisecond execution limits. Use them for URL rewrites (`/about` → `/about/index.html`), header manipulation, redirects and simple token checks. **Lambda@Edge** runs Node.js or Python functions at regional edge caches, can also handle origin request and origin response events, can make network calls, and is slower and more expensive per call. Choose CloudFront Functions unless you need network access, the body, or the origin-side events.

### Measuring success

The key metric is the **cache hit ratio**: the share of requests served from cache. CloudFront reports it in the console and in CloudWatch additional metrics. A low ratio for static content usually means the cache key includes something it should not (a header, all cookies, tracking query strings), or the origin sends `no-cache`. Standard logs (to S3) and real-time logs (to Kinesis) include the `x-edge-result-type` field (`Hit`, `Miss`, `RefreshHit`, `Error`) per request, which is how you find out which paths miss.

## HTTPS, OAI/OAC & Static Assets {#c15-cloudfront-https-oai}

This section covers the security half of a CloudFront setup. **HTTPS** in CloudFront involves two connections: viewer to edge, using a certificate for your domain, and edge to origin. **Origin Access Control (OAC)** is the mechanism that lets CloudFront read from a private S3 bucket, so the bucket is never public and the only way to its files is through the distribution. The older **Origin Access Identity (OAI)** did the same job and is now legacy. Together they are the standard recipe for hosting a static site or single-page app on AWS.

### Viewer-side HTTPS

Every distribution gets a certificate for `*.cloudfront.net`, so `https://d111111abcdef8.cloudfront.net` works immediately. To use your own domain:

1. Request a public certificate in **AWS Certificate Manager (ACM) in the `us-east-1` region**, covering `example.com` and `www.example.com`. CloudFront only uses certificates from `us-east-1`, whatever region your origin is in. A certificate in `eu-west-1` does not appear in the distribution settings.
2. Validate it with DNS records in Route 53.
3. Add the names as **alternate domain names** on the distribution and select the certificate.
4. Create Route 53 alias `A` and `AAAA` records from those names to the distribution.

CloudFront serves custom certificates with **SNI** by default at no extra charge. A dedicated-IP option for clients without SNI support exists, at a large monthly fee, and is almost never needed now.

The **viewer protocol policy** on each behavior chooses what happens to plain HTTP: `allow-all`, `https-only` (HTTP gets `403`), or `redirect-to-https` (HTTP gets `301` to the HTTPS URL), which is the usual choice. A **security policy** sets the minimum TLS version for viewers; `TLSv1.2_2021` is the recommended default. Response headers policies can add `Strict-Transport-Security` and other security headers to every response, with no origin change.

### Origin-side protocol

For **custom origins**, the **origin protocol policy** is `http-only`, `https-only` or `match-viewer`. With HTTPS, the origin's certificate must be valid for the origin domain name you configured (or for the `Host` header, if you forward it) and chain to a trusted authority; unlike an ALB talking to its targets, CloudFront validates it. A common error is pointing CloudFront at an ALB's `*.elb.amazonaws.com` name over HTTPS when the ALB's certificate is for `api.example.com`: the names do not match and CloudFront returns `502`. Use an origin name the certificate covers, such as `origin-api.example.com` aliased to the ALB.

For **S3 REST origins**, CloudFront uses HTTPS to S3 automatically.

You can also ensure an ALB only accepts traffic from CloudFront: allow inbound traffic only from the AWS-managed prefix list `com.amazonaws.global.cloudfront.origin-facing` in the ALB's security group, and add a secret custom header in the origin settings that an ALB rule requires. The prefix list blocks the open internet; the header stops someone else's distribution from using your ALB as its origin.

### Why the bucket must not be public

The simplest way to serve files from S3 is to make the bucket public. Then anyone can fetch files directly from `my-bucket.s3.amazonaws.com`, bypassing CloudFront: no edge caching, no WAF rules, no geo restrictions, no signed URLs, and egress billed from S3. Public buckets are also the most common cause of AWS data leaks, which is why new buckets have Block Public Access on by default ([[c15-s3-security]]). What you want is a private bucket that trusts exactly one caller: your distribution.

### Origin Access Control

With **OAC**, CloudFront signs each request to S3 with AWS Signature Version 4, as the CloudFront service principal. The bucket policy allows `s3:GetObject` to `cloudfront.amazonaws.com`, but only when the request comes from your specific distribution:

```json title="bucket-policy.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "AllowCloudFrontServicePrincipalReadOnly",
      "Effect": "Allow",
      "Principal": { "Service": "cloudfront.amazonaws.com" },
      "Action": "s3:GetObject",
      "Resource": "arn:aws:s3:::my-site-bucket/*",
      "Condition": {
        "StringEquals": {
          "AWS:SourceArn": "arn:aws:cloudfront::111122223333:distribution/E1ABCDEF2GHIJK"
        }
      }
    }
  ]
}
```

The `Condition` is the critical part. Without it, any CloudFront distribution in any AWS account could read your bucket, because they all sign as the same service principal. With it, only distribution `E1ABCDEF2GHIJK` qualifies. Block Public Access stays on, since this policy grants access to a service principal with a source condition, not to the public.

If objects are encrypted with a customer-managed KMS key (SSE-KMS), the key policy must also allow `kms:Decrypt` for the CloudFront service principal with the same source ARN condition. OAC supports that; OAI did not.

### OAI and why it was replaced

**Origin Access Identity (OAI)** was the original approach: a special CloudFront user that you granted access in the bucket policy. AWS introduced OAC in 2022 and now recommends it for all new distributions. OAC supports SSE-KMS encrypted objects, works in all AWS regions including those launched after December 2022, supports `PUT` and `DELETE` through CloudFront when you need them, and uses short-lived credentials and standard IAM service-principal policies. Existing OAI setups still work and migrate by creating an OAC, attaching it to the origin, and updating the bucket policy; you will still find OAI in older tutorials and interview questions, so know both names.

### Hosting a single-page app

Put it together for a React or Vue SPA built with Vite:

1. Build; upload `dist/` to a private bucket. Hashed files under `/assets/` get `Cache-Control: public, max-age=31536000, immutable`; `index.html` gets `Cache-Control: no-cache` (or `max-age=60`).
2. Create a distribution with the bucket's REST endpoint as origin and OAC enabled; apply the OAC bucket policy.
3. Set the **default root object** to `index.html` so `https://example.com/` serves it.
4. Client-side routing means `/orders/42` has no file in S3. With OAC, S3 returns `403` for a missing object (it does not reveal whether keys exist to callers without `s3:ListBucket`). Add **custom error responses** mapping `403` and `404` to `/index.html` with status `200`, so the SPA's router takes over. (This also turns genuine missing asset errors into HTML responses; a CloudFront Function that rewrites only extension-less paths to `/index.html` is more precise.)
5. Viewer protocol policy `redirect-to-https`; ACM certificate in `us-east-1`; Route 53 aliases.
6. On each deploy, upload new hashed assets first, then `index.html`, and invalidate only `/index.html` if its TTL is not already short.

Uploading assets before HTML matters: if the new HTML arrives first, a user can receive HTML referring to `app.9b2e7d.js` before that file exists.

Note that the S3 *website* endpoint is a custom origin, not an S3 origin, and cannot use OAC; it also does not support HTTPS. Use the REST endpoint with OAC, and replace website-endpoint features (index documents in subdirectories, redirects) with default root object, error responses or CloudFront Functions.

### Private content: signed URLs and cookies

For content only some users may download, such as paid videos or invoices, CloudFront supports **signed URLs** (one URL, one file) and **signed cookies** (one cookie, many files, such as all segments of a video). Your backend signs a policy (resource, expiry, optionally an IP range) with a private key; the public key is registered in a **key group** trusted by the behavior. CloudFront checks the signature at the edge and refuses unsigned or expired requests with `403`. This is distinct from OAC: OAC controls who may read the *origin* (CloudFront only), signed URLs control which *viewers* CloudFront serves. S3 presigned URLs are a different mechanism that bypasses CloudFront.

### Other edge controls

**AWS WAF** web ACLs attach to a distribution to block common exploits, rate-limit IPs or block bots before requests reach your origin. **Geo restriction** allows or blocks countries per distribution. **AWS Shield Standard** DDoS protection applies automatically. **Price classes** restrict which edge locations you pay for: `PriceClass_100` uses only the cheapest regions (North America, Europe, Israel), reducing cost at the price of higher latency for users elsewhere.

## In real systems

A typical web product has one distribution per site: `example.com` with S3 (OAC) for the SPA, `/api/*` to an ALB with caching disabled, managed `CachingOptimized` for assets, a response headers policy adding HSTS, WAF with AWS managed rules, standard logs to S3 and an alarm on 5xx error rate. CI uploads hashed assets with long TTLs and a short-TTL `index.html`. Media products add signed cookies for premium content and Origin Shield for video. Teams track the cache hit ratio, and when it drops after a release, look first for a new header or query string in the cache key.

## Trade-offs and alternatives

CloudFront lowers latency and origin load, adds TLS, HTTP/3 and DDoS absorption at the edge, and makes a private S3 bucket servable. Its costs are configuration complexity (cache keys are easy to get wrong in both directions), stale content when TTLs or invalidations are misjudged, harder debugging because behaviour differs by edge location, and the risk of caching private data. Pricing is per request and per byte to viewers; data transfer from AWS origins to CloudFront is free, which often makes CloudFront cheaper than serving directly from S3 or an ALB.

Alternatives: serving straight from S3 or an ALB is fine for internal tools and single-region audiences. Third-party CDNs (Cloudflare, Fastly, Akamai) offer similar features with different edge programming models. For purely dynamic, non-cacheable global traffic, AWS Global Accelerator speeds up TCP and UDP over AWS's backbone without caching.

## Common mistakes

**Long TTL on `index.html`.** Users keep loading the old app after a deploy. Short TTL or `no-cache` on HTML, long TTL only on hashed assets.

**Certificate in the wrong region.** CloudFront only lists ACM certificates from `us-east-1`.

**Public bucket behind CloudFront.** The CDN can be bypassed. Private bucket, Block Public Access on, OAC with a source ARN condition.

**OAC policy without the `AWS:SourceArn` condition.** Any distribution can read the bucket.

**Caching personalised API responses.** A cache key without the user's identity serves one user's data to another. Disable caching or use `Cache-Control: private`.

**Forwarding everything into the cache key.** All headers or cookies in the key drive the hit ratio near zero.

**Invalidating `/*` on every deploy.** Expensive at scale, empties the cache, and races with asset uploads. Version filenames.

**SPA deep links return `AccessDenied` XML.** Missing objects give `403` under OAC; map 403/404 to `/index.html`, or rewrite with a function.

## Interview perspective

**"Serve a React app globally on AWS."** Private S3 with OAC, CloudFront with ACM in `us-east-1`, Route 53 alias, hashed assets with year-long TTL, short TTL on `index.html`, error responses or a function for client routes, `/api/*` behavior to an ALB without caching.

**"How do you deploy without users seeing stale content?"** Hashed filenames, upload order, short TTL HTML, targeted invalidation only where needed. Mention that invalidation is not instant and has a cost beyond the free tier.

**"OAI versus OAC?"** Both restrict S3 to CloudFront; OAC is the current mechanism using SigV4 and service-principal policies with a source ARN, adding SSE-KMS, all-region support and write methods.

**Follow-ups:** what goes in a cache key and why, signed URLs versus S3 presigned URLs, how to cache an API safely, and how CloudFront's TTL interacts with `Cache-Control`.

```quiz
Q: Your hashed assets have a 1-year TTL and `index.html` has a 24-hour TTL. After a deploy, what do users see?
- [ ] The new version immediately, because the asset filenames changed
- [x] Many users keep getting the old `index.html`, which still references the old asset names, for up to a day
- [ ] A mix of new HTML with missing assets
- [ ] An error, because the old assets were deleted from the cache
> The asset names only matter once the browser receives HTML that refers to them. Edges hold the old `index.html` until its TTL expires, so the old app keeps loading. Give `index.html` a short TTL or `no-cache`, or invalidate only that path.
```

```quiz
Q: What does the `AWS:SourceArn` condition in an OAC bucket policy prevent?
- [ ] Viewers downloading files without a signed URL
- [x] Other CloudFront distributions, including ones in other accounts, reading the bucket
- [ ] CloudFront caching the objects
- [ ] Unencrypted HTTP requests to S3
> With OAC every distribution signs as the same `cloudfront.amazonaws.com` service principal. The source ARN condition limits access to your distribution. Viewer access control is the job of signed URLs or cookies, not OAC.
```

```quiz
Q: A cache policy includes all cookies in the cache key for `/static/*`. What is the most likely effect?
- [ ] Better security for static files
- [ ] No effect, because static files ignore cookies
- [x] A very low cache hit ratio, because every distinct cookie value creates a separate cache entry
- [ ] CloudFront rejects requests that carry cookies
> Each unique combination of key values is a separate object. Session and analytics cookies differ per user, so nearly every request misses and goes to the origin. Static assets should be keyed on path only.
```

## Practice

1. Write the behaviors, cache policies and origins for a site with a Vite SPA in S3, `/api/*` on an ALB, and `/media/*` paid videos in a second bucket.
2. Given an origin that sends `Cache-Control: max-age=600` and a cache policy with minimum 0, default 86,400 and maximum 3,600, how long is an object cached? What if the origin sends no `Cache-Control`?
3. Your cache hit ratio dropped from 92% to 40% after a release. List three changes that could cause it and how you would confirm each from logs.
4. Write the deployment script steps for the SPA in the right order, and say which step needs an invalidation and why.

## Quick revision {#quick-revision}

- Distribution: domain, alternate names, origins, ordered cache behaviors (first path match wins, default `*`). Global; changes deploy in minutes.
- Path: edge → regional edge cache → (Origin Shield) → origin. `X-Cache` Hit/Miss/RefreshHit; `Age` seconds in cache.
- Origins: S3 REST (OAC), custom (ALB, API Gateway, S3 website, any HTTP), VPC origins; origin groups for failover on listed status codes.
- Cache key = path + what the cache policy adds. Origin request policy forwards without keying. Key only what changes the response.
- TTL: origin `s-maxage`/`max-age`/`Expires` clamped by policy min/max; default TTL if absent. `CachingOptimized` 1 s / 24 h / 1 year. Errors cached 10 s by default.
- Hashed filenames + `immutable` year TTL; short TTL or `no-cache` HTML. Invalidation: not instant, 1,000 free paths/month, wildcard counts as one.
- CloudFront Functions (viewer events, light) vs Lambda@Edge (all four events, network access).
- HTTPS: ACM cert in `us-east-1`, SNI, `redirect-to-https`, TLSv1.2_2021; origin cert must match origin name.
- OAC: SigV4 as `cloudfront.amazonaws.com`, bucket policy with `AWS:SourceArn`; supports SSE-KMS; replaces legacy OAI.
- SPA: default root object, 403/404 → `/index.html` 200 (or function), upload assets before HTML.
- Signed URLs/cookies with key groups control viewer access; WAF, geo restriction, price classes.

## Key takeaways {#key-takeaways}

- CloudFront serves cached copies from edges near users, cutting latency and origin load; misses fall through regional caches to the origin.
- The cache key and TTL decide everything: key only what varies the response, and let hashed filenames, not invalidations, handle freshness for assets.
- Never let a personalised response be cached under a shared key.
- Custom-domain HTTPS needs an ACM certificate in `us-east-1`, and HTTPS origins need certificates that match their origin names.
- Keep S3 origins private with OAC and a source ARN condition; OAI is the older mechanism it replaces.
