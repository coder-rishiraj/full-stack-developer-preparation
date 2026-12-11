---
summary: Amazon Route 53 is AWS's DNS service: it hosts the records that turn your domain names into addresses, and it can answer differently depending on weights, latency, location and health. You will learn hosted zones, record types and alias records, every routing policy, and how health-checked DNS failover works, including why it is never instant.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how a DNS query reaches Route 53 through delegation, and the difference between a registrar, a public hosted zone and a private hosted zone
  - Choose the right record type, and explain why an alias record (not a CNAME) points a zone apex at an ALB or CloudFront
  - Compare simple, weighted, latency, failover, geolocation, geoproximity, multivalue and IP-based routing and pick one for a scenario
  - Configure health checks and failover records, and calculate how long failover takes from interval, threshold and TTL
  - Debug common DNS problems such as wrong delegation, cached answers and apex CNAMEs
---

## Introduction

Your API runs behind a load balancer whose DNS name is `web-alb-1234567890.eu-west-1.elb.amazonaws.com`. Nobody wants to type that, and you cannot print it on a business card, because it changes if you ever rebuild the load balancer. You want customers to use `api.example.com`, and you want that name to keep working when you move the service, add a second region, or run a new version for 5% of users.

The **Domain Name System (DNS)** is the internet's mechanism for turning names into addresses. Somebody has to run the **authoritative** servers for `example.com`, the ones that hold its records and give the final answer. **Amazon Route 53** is AWS's service for that. It also registers domain names, checks the health of your endpoints, and, unusually for DNS, can give different answers to different clients: closer regions, weighted splits, or a backup when the primary is down. The name comes from TCP and UDP port 53, where DNS lives.

For a backend engineer, Route 53 is where a deployment becomes reachable by name, where multi-region failover is wired up, and where a surprising number of "the site is down" incidents turn out to be: a cached record, a wrong name server, a TTL of a day.

## Before you start

- [[c4-dns]] and [[c4-recursive-iterative-dns]] — how resolvers walk from the root to an authoritative server. This lesson assumes you know what a resolver is.
- [[c4-dns-records]] and [[c4-dns-cache-ttl]] — record types and caching by TTL.
- [[c15-load-balancers]] — the most common thing a Route 53 record points at.
- [[c15-vpc]] — for private hosted zones.

## The intuition

DNS is like a company switchboard directory. The directory does not connect your call; it tells you which extension to dial, and you dial it yourself. Route 53 is a directory that can be smart about the answer: it can tell callers in Europe to dial the Dublin office and callers in Asia the Tokyo office, or tell everyone to dial the backup office because the main one is not answering.

Where the analogy breaks matters more than where it works. Callers write the answer down and reuse it for a while (the **TTL**), and while they do, the directory has no way to tell them it changed. Route 53 only influences the *next* lookup. That single fact is behind every limit of DNS-based traffic management in this lesson.

## How a query reaches Route 53

When a browser needs `api.example.com`, it asks a **recursive resolver** (your ISP's, `8.8.8.8`, or in a VPC the Route 53 Resolver at the VPC's base address plus two). If the answer is not cached, the resolver asks a root server, which refers it to the `.com` servers, which refer it to the **name servers for `example.com`**. If those name servers belong to Route 53, Route 53 answers, and the resolver caches the answer for the record's TTL.

The step "the `.com` servers refer it to Route 53" is called **delegation**, and it is configured at the **registrar**, the company you bought the domain from. Route 53 can be your registrar too, but does not need to be. Three separate things are involved:

| Thing | What it is | Where it lives |
|---|---|---|
| Domain registration | Your right to `example.com`, renewed yearly | Any registrar, including Route 53 Domains |
| Delegation | NS records in the `.com` zone naming your name servers | Set through the registrar |
| Hosted zone | The records for `example.com` and its subdomains | Route 53 |

When you create a **public hosted zone** for `example.com`, Route 53 assigns it four name servers from different top-level domains, something like `ns-123.awsdns-15.com`, `ns-987.awsdns-03.net`, `ns-1500.awsdns-44.org` and `ns-1800.awsdns-33.co.uk`, and creates matching NS and SOA records in the zone. Nothing resolves until you copy those four names into the registrar's name server settings. Forgetting that step, or deleting and re-creating a hosted zone (which assigns *new* name servers) without updating the registrar, is the classic reason a domain stops resolving.

A **private hosted zone** holds records that only resolve inside the VPCs you associate with it, for example `db.internal.example.com` pointing at a private IP. Queries from those VPCs to the Route 53 Resolver see the private records; the internet sees nothing. If a public and private zone share a name, VPC clients see the private one. The VPC must have `enableDnsHostnames` and `enableDnsSupport` turned on. **Route 53 Resolver endpoints** extend this to hybrid networks: inbound endpoints let on-premises DNS servers query VPC names, outbound endpoints and forwarding rules let VPC clients resolve on-premises names.

Route 53's name servers run on a global **anycast** network, so the same addresses are served from many locations, and AWS's service level agreement for Route 53 DNS queries is 100% availability. A hosted zone costs a monthly fee plus a charge per million queries, with alias queries to most AWS resources free (see below).

## Records & Routing Policies {#c15-route53-records-routing}

A **record** (or record set) in a Route 53 hosted zone is one entry in the zone: a name such as `api.example.com`, a type such as `A`, a TTL, and the value returned. A **routing policy** is what Route 53 does when *several* records share the same name and type: answer with all of them, pick one by weight, pick the lowest-latency region, pick by the client's location, or pick the healthy one. Records give names their answers; routing policies let one name have different answers for different queries.

### Record types you will use

| Type | Value | Typical use |
|---|---|---|
| `A` | IPv4 address(es) | Name to server or load balancer |
| `AAAA` | IPv6 address(es) | Same for IPv6 |
| `CNAME` | Another domain name | `www.example.com` → `example.netlify.app` |
| `MX` | Priority and mail server | Email delivery |
| `TXT` | Text | Domain verification, SPF, DKIM, DMARC |
| `CAA` | Which certificate authorities may issue | Restrict certificate issuance |
| `NS`, `SOA` | Name servers and zone metadata | Created with the zone; also used to delegate subdomains |
| `SRV` | Host and port for a service | Some protocols such as SIP, LDAP |
| `PTR` | Name for an IP | Reverse DNS |

The **TTL** on each record is how many seconds resolvers may cache the answer. A TTL of 300 means a change you make now may not be seen by some clients for up to five minutes. Low TTLs (30–60 s) make changes and failover take effect sooner, at the price of more queries (cost, and a few milliseconds more for clients that miss the cache). High TTLs (hours) are fine for records that never change, such as `MX`. A useful habit: lower a record's TTL a day before a planned migration, migrate, then raise it again.

### Alias records

A **CNAME** says "this name is really that other name; go and look that up". Two limits make it awkward on AWS. A CNAME cannot exist at the **zone apex**, the bare `example.com`, because the DNS standard forbids a CNAME alongside other records at the same name, and the apex must always have its SOA and NS records. And a CNAME costs the client an extra lookup.

Route 53's answer is the **alias record**, an AWS extension. An alias is an `A` or `AAAA` record whose value is an AWS resource rather than an address: an ALB, NLB or Classic Load Balancer, a CloudFront distribution, an S3 website endpoint, an API Gateway custom domain, a VPC interface endpoint, a Global Accelerator, or another record in the same hosted zone. When a query arrives, Route 53 looks up the resource's current IP addresses itself and returns them directly as an ordinary `A` answer. To the client it is indistinguishable from a plain `A` record.

That gives three benefits. It works at the apex, so `example.com` can point at CloudFront. It tracks the resource's changing IPs automatically, which a hard-coded `A` record could never do for an ALB. And Route 53 does not charge for alias queries to AWS resources such as load balancers, CloudFront and S3, while CNAME queries are charged. The trade-off is that you cannot set an alias record's TTL; it uses the target's (60 seconds for ELB, for example). An alias also has an **Evaluate target health** option, discussed in the next section.

```bash title="alias-to-alb.sh"
aws route53 change-resource-record-sets --hosted-zone-id Z0123456789ABC \
  --change-batch '{
    "Changes": [{
      "Action": "UPSERT",
      "ResourceRecordSet": {
        "Name": "api.example.com",
        "Type": "A",
        "AliasTarget": {
          "HostedZoneId": "Z32O12XQLNTSW2",
          "DNSName": "web-alb-1234567890.eu-west-1.elb.amazonaws.com",
          "EvaluateTargetHealth": true
        }
      }
    }]
  }'
```

The `HostedZoneId` inside `AliasTarget` is not your zone; it is the fixed zone ID AWS publishes for load balancers in that region (`Z32O12XQLNTSW2` is the ALB value for `eu-west-1`). `UPSERT` creates the record or replaces it. Changes are applied atomically per batch and usually propagate to all Route 53 name servers within about a minute; `get-change` reports `INSYNC` when done.

### Routing policies

Every record has a routing policy. If several records share a name and type, each needs a policy other than simple and a unique **set identifier**.

**Simple.** One record, possibly with several values. Route 53 returns all values in random order and the client usually picks the first. No health checks. This is the default and covers most records.

**Weighted.** Several records, each with a weight from 0 to 255. Route 53 answers each query with one record chosen with probability weight ÷ sum of weights. With weights 95 and 5, about 5% of *DNS queries* get the canary. Weight 0 removes a record from rotation (unless all are 0). Used for gradual migrations, blue/green cut-overs and canaries between whole stacks. Because resolvers cache answers and many users sit behind one resolver, the split of *users* is coarser than the split of queries; for precise per-request splits use ALB weighted target groups ([[c15-lb-tls-listeners]]).

**Latency.** One record per AWS region where you run the service, each tagged with its region. Route 53 answers with the region that has the lowest measured network latency from the client's resolver, based on AWS's latency data, not on a live probe of your endpoint. A user in Frankfurt typically gets `eu-central-1`.

**Failover.** A primary and a secondary record. Route 53 returns the primary while it is healthy and the secondary otherwise. Covered in detail in the next section.

**Geolocation.** Records for continents, countries or (for the US) states, plus a default. Answers are chosen by where the client's resolver (or the client subnet, if the resolver sends EDNS Client Subnet) is located. Used for legal or content reasons: EU users to an EU-hosted stack, a country to a localized site. Without a default record, clients from unmatched locations get no answer.

**Geoproximity.** Routes by geographic distance between users and your resources, with a **bias** to grow or shrink a resource's catchment area. Configured with traffic flow or directly on records.

**Multivalue answer.** Up to eight healthy records returned per query, each with its own health check. It is a client-side load-spreading mechanism, not a load balancer, but it does drop unhealthy addresses, which simple routing cannot.

**IP-based.** You upload CIDR blocks (for example your users' ISP ranges) and map them to records. Used when you know more about where users come from than geolocation data does.

Policies can be **nested**: a latency record for each region can be an alias to a set of weighted records within that region, each of which is a failover pair. Route 53 **traffic flow** lets you build such trees visually as a versioned traffic policy, at an extra monthly price.

### Worked example: migrating to a new stack

Your API runs on `alb-old` and you have built `alb-new`. Plan:

1. A week before, set the TTL on `api.example.com` to 60 seconds (it was 3,600).
2. Replace the simple record with two weighted alias records: `old` weight 100, `new` weight 0, both with health checks.
3. Move to 95/5, watch error rates and latency on `alb-new`, then 75/25, 50/50, 0/100 over hours or days.
4. Keep `old` at weight 0 for a day as an instant rollback target, then delete it.

The arithmetic of step 3: with weights 95 and 5, a resolver that queries once a minute receives `new` on about 1 query in 20. A user behind that resolver stays on whichever answer was cached for up to 60 seconds, so individual users switch between stacks occasionally. If the stacks share a database and sessions are not stored on the server, that is harmless; if not, plan for it.

### Inspecting answers

`dig` shows what a resolver receives, including the remaining TTL:

```bash title="dig-example.sh"
dig +noall +answer api.example.com A
dig +short NS example.com
dig @ns-123.awsdns-15.com api.example.com A   # ask Route 53 directly, bypassing caches
```

A typical answer line reads `api.example.com. 47 IN A 203.0.113.10`, where 47 is the seconds left in that resolver's cache. Querying a Route 53 name server directly shows what Route 53 is answering *now*, which separates "Route 53 has the wrong record" from "a resolver has an old one cached". The `test-dns-answer` API does the same from inside AWS and lets you simulate a resolver IP for geolocation testing.

## Health Checks & DNS Failover {#c15-route53-health-failover}

A **Route 53 health check** is a probe that AWS runs from several locations around the world against your endpoint, deciding whether it is healthy. **DNS failover** uses that verdict to change which record Route 53 returns: while the primary is healthy, queries get the primary's address; once it is unhealthy, they get the secondary's. It is the usual way to fail over between regions, or to a static "we'll be back" page, without anyone editing DNS by hand during an outage.

### Kinds of health checks

**Endpoint checks** probe an IP address or domain name over HTTP, HTTPS or TCP. **Calculated checks** combine other health checks with AND, OR or "at least N of M healthy". **CloudWatch alarm checks** take their state from a CloudWatch alarm, which is the way to health-check something Route 53's checkers cannot reach, such as a resource in a private subnet: you alarm on a metric inside AWS and the health check mirrors the alarm.

### How an endpoint check decides

Health checkers in many AWS regions (you can choose which, minimum three) each probe the endpoint every **request interval**, 30 seconds by default or 10 seconds for a "fast" check at extra cost. A probe passes if:

- TCP: the connection is established within 10 seconds.
- HTTP/HTTPS: the TCP connection is established within 4 seconds and the endpoint returns a `2xx` or `3xx` status within 2 seconds after connecting.
- With **string matching** enabled, the response body's first 5,120 bytes must also contain the string you specify.

Each checker counts an endpoint unhealthy after the **failure threshold** of consecutive failed probes (default 3) and healthy again after the same number of consecutive successes. Route 53 then aggregates: the endpoint is considered healthy if more than 18% of the checkers report it healthy. The low percentage is deliberate: it prevents a network problem between a few checker regions and your endpoint from triggering a failover when most of the world can still reach you.

The checkers come from the internet, so for an HTTP check against a public ALB, the ALB's security group must allow Route 53 health checker IP ranges (published in AWS's `ip-ranges.json` under the `ROUTE53_HEALTHCHECKS` service), and the endpoint path must not require authentication.

### Failover records

A failover configuration is two records with the same name and type: one with `Failover: PRIMARY` and a health check, one with `Failover: SECONDARY`. Health checks can be attached in two ways:

- An explicit **health check ID** on the record. Required for non-alias records.
- For alias records, **Evaluate target health** set to true. Route 53 then uses the target's own health: for an ALB, the record is healthy if at least one target group behind it has a healthy target. No separate health check or checker traffic is needed.

```mermaid title="Failover routing between two regions"
flowchart LR
  R[Resolver] -->|"query api.example.com"| R53[Route 53]
  HC["Health check on primary /health"] --> R53
  R53 -->|"primary healthy"| P["ALB us-east-1 (PRIMARY)"]
  R53 -->|"primary unhealthy"| S["ALB eu-west-1 (SECONDARY)"]
```

If both primary and secondary are unhealthy, Route 53 returns the primary anyway, on the reasoning that an answer is better than none. The secondary can be a full standby region, or something cheap: an alias to an S3 static website or a CloudFront distribution showing a maintenance page.

Failover also works with other policies. In a latency or weighted set, every record with a health check (or evaluate target health) is skipped while unhealthy, so a three-region latency setup automatically stops sending users to a failed region.

### How long failover really takes

Failover is the sum of three delays. Using defaults:

| Phase | Default | Duration |
|---|---|---|
| Detection | 3 failures × 30 s interval | about 90 s |
| Route 53 update | Health status propagates to name servers | seconds to about a minute |
| Client caches | Record TTL, here 60 s | up to 60 s |

So roughly two to three minutes before most clients are on the secondary. With fast checks (10 s), threshold 2 and a TTL of 30 s, it drops to under a minute. With a TTL of 3,600 s, some clients keep the dead address for an hour after Route 53 changed its answer. Choose the TTL from your recovery time objective, not from habit.

Some clients make it worse. Java caches successful DNS lookups in the JVM: with a security manager installed, the default was to cache forever; without one, the JDK caches for 30 seconds by default, controlled by the `networkaddress.cache.ttl` security property. Long-lived HTTP connection pools keep using connections to the old address until those connections close, regardless of DNS. A service that must fail over quickly needs a bounded connection lifetime in its HTTP client ([[c4-httpclient-pooling]]) and a known JVM DNS cache setting. Browsers and operating systems cache too, usually respecting TTL.

### What failover does not do

DNS failover moves *new lookups*. It does not move data: if the primary region's database was the source of truth, the secondary needs replicated data ([[c15-rds-multi-az-read-replicas]], DynamoDB global tables) and a plan for what happens to writes in flight. It also does not fail back gracefully on its own: as soon as the primary passes checks again, traffic returns, possibly before it is truly ready. Many teams use a calculated or CloudWatch-alarm health check, or manually controlled checks (an inverted health check you flip), so that failback is a decision rather than an accident.

> [!WARNING] Test the secondary
> A secondary that has never served traffic is a guess. Run game days that fail the primary health check on purpose, and keep the secondary's capacity and configuration under the same infrastructure-as-code as the primary.

### Health check design

The same advice as for load balancer checks applies at a larger scale ([[c12-health-checks]]). Check an endpoint that reflects whether *the region* can serve users, typically a lightweight `/health` that confirms the application and its critical datastore respond, and return quickly. A static file on the load balancer only proves the load balancer exists. A check that is too sensitive flaps, bouncing users between regions with every brief database pause; raise the threshold, or use a calculated check over several signals. Alarm on health check status in CloudWatch (`HealthCheckStatus` metric, available in `us-east-1`), so you know a failover happened.

## In real systems

A typical setup has one public hosted zone per domain, managed by Terraform or CloudFormation. `example.com` and `www.example.com` are alias records to a CloudFront distribution; `api.example.com` is an alias to the regional ALB with evaluate target health; ACM certificate validation records are CNAMEs in the same zone; `MX` and `TXT` records handle email. Internal services use a private hosted zone such as `internal.example.com`, and EKS or ECS service discovery (AWS Cloud Map) creates records automatically. Multi-region services add latency records per region with health checks, so a regional failure is routed around without anyone touching DNS.

Subdomains are often delegated to other teams' accounts: the root account's zone has an `NS` record for `payments.example.com` naming the name servers of a hosted zone in the payments team's account. That keeps change permissions separated by IAM ([[c15-iam]]). Query logging (public zones log to CloudWatch Logs in `us-east-1`; Resolver query logging covers VPC queries) helps investigate lookups. DNSSEC signing protects against forged answers ([[c4-dnssec]]), with a key in AWS KMS.

## Trade-offs and alternatives

Route 53's strengths are integration (alias records, evaluate target health, private zones, IAM-controlled changes) and reliability. Its limit is DNS itself: changes reach clients only when caches expire, the client's resolver location stands in for the client's location, and long-lived connections ignore DNS entirely. For traffic shifts that must be immediate or exact, use the load balancer (weighted target groups) or AWS Global Accelerator, which gives two static anycast IPs and moves traffic between regions within seconds without depending on DNS caches. Third-party DNS providers (Cloudflare, NS1) offer similar routing features and are a fine choice; you lose alias records to AWS resources and use CNAMEs (or the provider's own apex flattening) instead.

## Common mistakes

**Registrar not pointing at the hosted zone's name servers.** The zone looks perfect and nothing resolves. Compare `dig NS example.com` with the zone's NS record.

**CNAME at the apex.** Not allowed by DNS. Use an alias `A` record.

**Hard-coding an ALB's IP in an `A` record.** ALB addresses change; the record breaks silently later. Use an alias.

**Long TTL on a failover record.** Detection takes 90 seconds, but clients hold the dead answer for an hour.

**Expecting weighted routing to split users exactly.** Resolver caching makes the split approximate and sticky per resolver.

**Health checker traffic blocked.** The security group or WAF drops Route 53's checker IPs, the primary looks unhealthy, and traffic fails over for no reason.

**Geolocation without a default record.** Users from unlisted locations get no answer at all.

## Interview perspective

**"How do you point a domain at an ALB?"** Alias `A` (and `AAAA` if dual-stack) record in the hosted zone, explaining why not a CNAME (apex, cost) and why not the ALB's IPs.

**"Design multi-region failover."** Two regional stacks with replicated data, failover or latency records with health checks or evaluate target health, TTL chosen for the recovery objective, the delay arithmetic, and the client-side caches (JVM, connection pools) that slow it. Strong answers mention testing failover and controlling failback.

**"DNS or load balancer for a canary?"** DNS weighted routing for whole-stack migrations where approximate splits are fine; ALB weighted target groups for exact, immediate per-request splits.

**Follow-ups:** private hosted zones and split-horizon DNS, why the 18% rule exists, how geolocation identifies a user (resolver IP or EDNS Client Subnet).

```quiz
Q: Why must `example.com` (the zone apex) use an alias record rather than a CNAME to point at a CloudFront distribution?
- [ ] CNAMEs cannot point at AWS resources
- [x] DNS forbids a CNAME at a name that has other records, and the apex always has SOA and NS records
- [ ] Alias records have a longer TTL
- [ ] CloudFront rejects requests that arrive through a CNAME
> A CNAME must be the only record at its name, which is impossible at the apex. An alias is a Route 53 feature that returns ordinary A records with the target's current addresses, so it can coexist with SOA and NS. CNAMEs to CloudFront work fine for subdomains such as www.
```

```quiz
Q: A failover record has a TTL of 300 s and a health check with a 30 s interval and failure threshold 3. The primary dies. Roughly when are most clients using the secondary?
- [ ] Immediately
- [ ] After about 90 seconds
- [x] After about 90 seconds plus a short propagation delay plus up to 300 seconds of cached answers
- [ ] Only after someone edits the record
> Detection takes three failed probes at 30 s each. Route 53 then answers with the secondary, but resolvers that cached the primary keep returning it until their TTL expires, up to five more minutes. Lowering TTL shortens the last term.
```

```quiz
Q: Which routing policy sends users in Frankfurt to `eu-central-1` and users in Virginia to `us-east-1`, based on network performance rather than borders?
- [ ] Geolocation
- [x] Latency
- [ ] Weighted
- [ ] Multivalue answer
> Latency routing uses AWS's measured latency between the resolver's network and each region. Geolocation chooses by country or continent regardless of network performance, which suits legal or content rules better than speed.
```

## Practice

1. Write the records (name, type, policy, value, TTL) for a site with apex and `www` on CloudFront, `api` on an ALB, Google Workspace email and ACM validation.
2. Design a three-region latency setup where each region also fails over to a maintenance page. Draw the record tree.
3. Your RTO for regional failure is 2 minutes. Pick interval, failure threshold and TTL, show the arithmetic, and name one client-side setting you would also change.
4. Use `dig` against a public domain you own (or a well-known one) and identify the TTL counting down between two queries.

## Quick revision {#quick-revision}

- Registrar holds the domain and delegation (NS); a hosted zone holds records; copy the zone's four name servers to the registrar.
- Public zone answers the internet; private zone answers only associated VPCs; Resolver endpoints for hybrid DNS.
- Records: A, AAAA, CNAME (not at apex), MX, TXT, CAA, NS, SOA, SRV, PTR. TTL = cache seconds.
- Alias: A/AAAA to ALB, NLB, CloudFront, S3 website, API Gateway and others; works at apex; tracks IPs; free queries to AWS resources; TTL from target; evaluate target health.
- Policies: simple, weighted (0–255), latency, failover, geolocation (needs default), geoproximity (bias), multivalue (up to 8 healthy), IP-based. Nestable.
- Health checks: endpoint (HTTP/HTTPS/TCP), calculated, CloudWatch alarm (for private resources). Interval 30 s or 10 s, threshold default 3, healthy if more than 18% of checkers agree. HTTP passes on 2xx/3xx.
- Failover time ≈ detection + propagation + TTL; both unhealthy → primary returned.
- DNS moves new lookups only: caches, JVM DNS cache and connection pools delay it; data replication is separate.

## Key takeaways {#key-takeaways}

- Route 53 is authoritative DNS for your zones, reached through delegation configured at the registrar.
- Alias records are the right way to point names, including the apex, at AWS resources.
- Routing policies let one name answer differently by weight, latency, location or health, and can be nested.
- Health-checked failover is automatic but never instant: detection, propagation and TTL add up, and clients cache further.
- Use DNS for coarse, regional traffic decisions, and load balancers or Global Accelerator when you need immediate or exact control.
