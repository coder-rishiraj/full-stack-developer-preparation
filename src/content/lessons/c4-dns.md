---
summary: The Domain Name System turns names like api.example.com into addresses and other facts that clients need before they can connect. You will learn how the hierarchy of servers answers a query, what each record type is for, how caching and TTLs shape failover, how DNS is transported and secured, and how the same machinery powers service discovery inside a data centre.
difficulty: intermediate
minutes: 70
objectives:
  - Trace a lookup from a stub resolver through the root, TLD and authoritative servers, distinguishing recursive from iterative queries
  - Choose the right record type (A, AAAA, CNAME, MX, TXT, NS, SRV, SVCB/HTTPS) for a given job and explain the CNAME-at-apex restriction
  - Predict how TTLs and negative caching affect a migration or failover, and set TTLs deliberately
  - Compare classic UDP/TCP DNS with DoT, DoH and DoQ, and explain what DNSSEC does and does not protect
  - Design name-based service discovery, including split-horizon DNS, and plan for resolver failures
---

## Introduction

Every network connection starts with an address. A Transmission Control Protocol (TCP) socket connects to `203.0.113.10:443`, not to `api.example.com`. Yet people, configuration files and source code use names, because names are memorable and, more importantly, **names stay the same while addresses change**. A service moves to a new data centre, a load balancer is replaced, a Content Delivery Network (CDN) answers from the nearest city — and the name in your configuration does not change.

The **Domain Name System (DNS)** is the global, distributed database that maps names to the facts a client needs: IPv4 and IPv6 addresses, aliases, mail servers, verification strings, and the ports of services. It answers billions of queries per second, and no single machine holds the whole database. Each organisation runs (or rents) the servers for its own names, and a system of delegation and caching ties them together.

For a backend engineer DNS is not background trivia. It is the first step of every outbound HTTP call your service makes, so a slow or failing resolver becomes a slow or failing service. It is the lever you pull when you migrate traffic, and the reason that lever sometimes takes hours to move. It is how Kubernetes services find each other, how email finds its destination, and how certificate authorities check you own a domain. This lesson builds the whole picture, then teaches each part in its own section.

## Before you start

- **IP addresses** — what an IPv4 and IPv6 address look like and that a host can have several. See [[c4-ip-addressing]].
- **UDP and TCP** — the difference between a connectionless datagram and a reliable byte stream. See [[c4-tcp-vs-udp]].
- **Ports and sockets** — that a connection needs an address *and* a port. See [[c4-ports-sockets]].

Command-line tools (`dig`, `nslookup`) are covered in their own lesson, [[c4-dig-nslookup]]; this lesson shows their output where it helps but does not depend on them.

## The intuition

Imagine you need the phone number of one particular office in a large company you have never contacted. You do not have a single book listing every phone in the world. Instead you know the number of a global directory, which tells you who handles that country; the country directory tells you the company's switchboard; the switchboard gives you the office number. Next time you need that office, you use the number you wrote down — until you suspect it may have changed.

DNS works the same way. Nobody knows every answer, but everyone knows who to ask next, and everyone writes answers down for a stated time. The **delegation** chain (root → top-level domain → the domain's own servers) is the directory hierarchy; the **cache** with its **time to live (TTL)** is the note you keep. The analogy stops working in one place: a phone directory is usually trustworthy, whereas classic DNS answers carry no proof of who sent them. That gap is what DNSSEC, later in this lesson, closes.

Here is the full journey of a first-time lookup, which the rest of the lesson unpacks.

```mermaid title="A cold lookup for api.example.com"
sequenceDiagram
  participant App as Application (stub)
  participant R as Recursive resolver
  participant Root as Root server
  participant TLD as .com server
  participant Auth as example.com server
  App->>R: A api.example.com? (recursion desired)
  R->>Root: A api.example.com?
  Root-->>R: referral: ask .com servers
  R->>TLD: A api.example.com?
  TLD-->>R: referral: ask ns1.example.com
  R->>Auth: A api.example.com?
  Auth-->>R: 203.0.113.10, TTL 300
  R-->>App: 203.0.113.10, TTL 300 (now cached)
```

## Names, zones and delegation

A **domain name** is a sequence of **labels** separated by dots, read from right to left from most general to most specific: in `api.example.com.`, the rightmost (usually invisible) empty label is the **root**, then `com`, then `example`, then `api`. The trailing dot makes a name **fully qualified**; most tools add it for you, but you will see it in zone files and `dig` output, and it matters for search domains later.

The namespace is a tree, and responsibility for parts of the tree is handed out by **delegation**. The organisation that runs `.com` does not store the addresses of every host under `example.com`; it stores only a pointer saying "the servers for `example.com` are `ns1.example.com` and `ns2.example.com`". The portion of the tree one set of servers is responsible for is a **zone**. A zone is not the same as a domain: `example.com` could delegate `eu.example.com` to a separate team's servers, making it a separate zone even though it is part of the same domain.

## Root, TLD and authoritative servers {#c4-dns-hierarchy}

The DNS hierarchy is the chain of servers that together know the answer to any name: **root servers** at the top, **top-level domain (TLD) servers** beneath them, and **authoritative servers** for each individual zone at the bottom. Each level knows only enough to point you to the next.

**Root servers** answer for the root zone. They do not know where `api.example.com` lives; they know which servers are authoritative for every TLD — `com`, `org`, `uk`, `dev` and the rest. There are 13 root server *identities*, named `a.root-servers.net` through `m.root-servers.net`, operated by twelve independent organisations. The number 13 is historical: it let the full list of root servers and their addresses fit in a single 512-byte UDP response. Each identity is not one machine; it is served by many instances around the world sharing one IP address through **anycast** routing (see [[c4-anycast-geo-routing]]), so a query to `k.root-servers.net` reaches whichever instance is nearest in network terms. Altogether there are well over a thousand root server instances. Resolvers learn the root addresses from a small built-in **root hints** file, the one piece of DNS knowledge that is configured rather than looked up.

**TLD servers** answer for a top-level domain. The `.com` servers hold one delegation per registered `.com` domain: the names of that domain's nameservers. The data behind them comes from the **registry** (the operator of the TLD), which is updated when you change nameservers at your **registrar** (the company you bought the domain from). That registrar-to-registry path is why a nameserver change can take longer to take effect than an ordinary record change.

**Authoritative servers** hold the actual records for a zone and answer with the **AA (authoritative answer)** flag set. When you create an `A` record in Amazon Route 53, Cloudflare or a BIND server you run yourself, you are editing data on authoritative servers. A zone normally has at least two authoritative servers on different networks, so that one outage does not make the domain disappear.

A delegation response contains `NS` records naming the child zone's servers. That raises a chicken-and-egg problem: if `example.com`'s nameserver is `ns1.example.com`, how do you find the address of `ns1.example.com` without first asking `example.com`? The parent solves it by including **glue records** — the addresses of in-zone nameservers — in the referral itself:

```text
;; A referral from a .com server (abridged)
;; AUTHORITY SECTION:
example.com.      172800  IN  NS   ns1.example.com.
example.com.      172800  IN  NS   ns2.example.com.
;; ADDITIONAL SECTION (glue):
ns1.example.com.  172800  IN  A    198.51.100.1
ns2.example.com.  172800  IN  A    198.51.100.2
```

Notice the large TTL (172,800 seconds, two days) on the delegation. Delegations change rarely, and long TTLs mean resolvers seldom need to go back to the root or TLD at all. In practice, a busy resolver has the `.com` servers and the delegations of popular domains cached almost permanently, so most lookups skip straight to the authoritative server — the full walk in the earlier diagram is the *cold* case.

Why build it this way rather than one big database? **Delegation distributes both load and authority.** The root servers handle a tiny, cacheable dataset; each organisation controls its own records without asking anyone; and failure is contained, since an outage of one company's authoritative servers affects only that company's names.

## Recursive vs iterative resolution {#c4-recursive-iterative-dns}

There are two ways to ask a DNS question. In a **recursive** query, the client says "give me the final answer, do whatever it takes". In an **iterative** query, the server answers with what it knows — either the answer or a **referral** to servers closer to it — and the client does the next step itself. Real lookups use both, at different hops.

Three roles take part:

- The **stub resolver** is the small library in your operating system (or in the JVM, or in `glibc`) that your application calls. It knows the address of one or more recursive resolvers, usually from `/etc/resolv.conf` or DHCP, and sends them recursive queries by setting the **RD (recursion desired)** flag.
- The **recursive resolver** (also called a full-service or caching resolver) does the work: your ISP's resolver, a corporate resolver, a public one such as `1.1.1.1` or `8.8.8.8`, or the cluster resolver in Kubernetes. It answers from cache if it can; otherwise it walks the hierarchy.
- The **authoritative servers** answer only for their own zones, and do not recurse on behalf of strangers. A server that recursed for anyone on the internet (an "open resolver") would be abused for amplification attacks.

So in the diagram above, the arrow from the application to the resolver is recursive, and the three arrows from the resolver to the root, TLD and authoritative servers are iterative. The resolver sets the RD flag to zero on those, and each server replies with either a referral or the answer.

A recursive resolver's algorithm, in outline:

1. Look up the name and record type in the cache. If a fresh answer (or a fresh negative answer) exists, return it.
2. Otherwise find the closest enclosing zone whose nameservers are cached — often `com.` or the domain itself, at worst the root from root hints.
3. Send the query to one of those nameservers. Prefer the fastest-responding one; resolvers track round-trip times per server.
4. If the reply is a referral, cache the `NS` and glue records, and repeat step 3 one level down.
5. If the reply is a `CNAME`, restart the lookup for the target name (the alias may be in a completely different zone).
6. Cache the final answer for its TTL and return it to the stub.

Step 5 matters for performance: a chain like `www.shop.com → shop.cdn-provider.net → edge-42.cdn-provider.net` costs extra lookups on a cold cache, which is one reason to keep alias chains short.

Why put recursion in a shared resolver rather than in every client? **A shared cache answers for everyone behind it.** When thousands of clients behind one resolver ask for `api.github.com`, only the first miss in each TTL window leaves the building. It also keeps clients simple: an Internet of Things device or a container does not need root hints, retry logic or a large cache.

Some resolvers are **forwarders**: rather than walking the hierarchy, they pass every miss to another resolver. A home router typically forwards to the ISP; a corporate resolver might forward internal names to an internal server and everything else to a public resolver. Forwarding adds another cache layer, and it is one of the reasons "how long until my change is visible" has no single answer.

## A, AAAA, CNAME, MX, TXT, NS & SRV {#c4-dns-records}

A DNS zone is a collection of **resource records**. Each record has a name, a type, a class (always `IN`, for internet, in practice), a TTL, and type-specific data. A set of records with the same name and type is an **RRset**, and DNS always answers with whole RRsets — if `api.example.com` has three `A` records, a query returns all three.

Here is a small zone in the standard zone-file format, which almost every DNS product can import and export:

```text title="example.com zone (excerpt)"
$ORIGIN example.com.
@        3600  IN  SOA   ns1 hostmaster 2026112901 7200 900 1209600 300
@        86400 IN  NS    ns1.example.com.
@        86400 IN  NS    ns2.example.com.
@        300   IN  A     203.0.113.10
@        300   IN  AAAA  2001:db8::10
api      60    IN  A     203.0.113.21
api      60    IN  A     203.0.113.22
www      300   IN  CNAME example.com.
@        3600  IN  MX    10 mail1.example.com.
@        3600  IN  MX    20 mail2.example.com.
@        3600  IN  TXT   "v=spf1 include:_spf.mailhost.example -all"
_sip._tcp 3600 IN  SRV   10 60 5060 sip1.example.com.
```

`@` means the zone's own name (the **apex**, here `example.com`). The record types, in turn:

| Type | Holds | Typical use |
|---|---|---|
| `A` | An IPv4 address | The address clients connect to |
| `AAAA` | An IPv6 address | Same, for IPv6 |
| `CNAME` | Another name (canonical name) | Alias one name to another, e.g. to a CDN hostname |
| `MX` | Preference + mail host name | Where to deliver email for the domain |
| `TXT` | Arbitrary text strings | SPF, DKIM, DMARC, domain-ownership verification |
| `NS` | A nameserver host name | Which servers are authoritative for the zone |
| `SRV` | Priority, weight, port, target | Locate a service *and its port* |
| `SOA` | Zone metadata | Serial number, timers, negative-caching TTL |

**A and AAAA.** These are the records a client finally uses to connect. Multiple records in one RRset are normal: in the zone above, `api` has two addresses. Resolvers and clients typically rotate or shuffle the order, which spreads load crudely (**round-robin DNS**), but DNS does not know whether a given address is healthy. A dual-stack client asks for both `A` and `AAAA` and, following the **Happy Eyeballs** algorithm (RFC 8305), races connection attempts so that a broken IPv6 path does not stall the connection.

**CNAME.** A `CNAME` says "this name is an alias; look up that one instead". When a resolver meets it, it follows the chain and returns both the `CNAME` and the target's records. Two rules follow from the definition. First, **a name that has a `CNAME` cannot have any other record** — if `www` is an alias, it cannot also have its own `MX` or `TXT`, because the alias stands for the name in its entirety. Second, and as a consequence, **you cannot put a `CNAME` at the zone apex**: the apex must carry `SOA` and `NS` records, and those would conflict with the alias. That is why you cannot simply `CNAME example.com` to `myapp.cdn.example.net`. DNS providers work around it with proprietary **ALIAS/ANAME** or "CNAME flattening" features — the authoritative server resolves the target itself and serves the result as ordinary `A`/`AAAA` records — and the standard solution is the `HTTPS` record covered later in [[c4-svcb-https-records]]. In AWS, the equivalent is a Route 53 alias record ([[c15-route53-records-routing]]).

**MX.** Mail servers look up `MX` records for the domain after the `@` in an address. Lower preference numbers are tried first; equal numbers share load. In the zone above, mail goes to `mail1` and falls back to `mail2`. The target must be a host name with `A`/`AAAA` records, not an IP address and not a `CNAME`.

**TXT.** A `TXT` record holds one or more strings of up to 255 bytes each, which are concatenated by the consumer. It has become the general-purpose "publish a fact about this domain" record: **SPF** lists servers allowed to send mail for the domain, **DKIM** publishes mail-signing public keys (at names like `selector._domainkey.example.com`), **DMARC** publishes the mail policy (at `_dmarc.example.com`), and services such as certificate authorities and SaaS vendors ask you to add a token to prove you control the domain. Everything in DNS is public, so never put secrets in a `TXT` record.

**NS and SOA.** `NS` records at the apex list the zone's authoritative servers; they should match the delegation in the parent zone, and a mismatch (called a **lame delegation** when a listed server does not actually serve the zone) causes intermittent failures. The **Start of Authority (SOA)** record holds the zone's serial number (secondary servers copy the zone when it increases), refresh and retry timers, and, in its last field, the value used for negative caching, explained in the next section.

**SRV.** An `A` record gives an address but not a port. An `SRV` record, named `_service._protocol.name`, gives both, plus a priority (lower first) and a weight (relative share among equal priorities). In the example, SIP over TCP is at `sip1.example.com` port 5060. Web browsers do not use `SRV`, but many other systems do: XMPP, SIP, LDAP and Kerberos in Active Directory, MongoDB's `mongodb+srv://` connection strings, and Kubernetes, which publishes `SRV` records for named service ports. That makes `SRV` a building block for [[c4-service-discovery|service discovery]].

A few more types appear in later sections: `PTR` for reverse lookups (address to name, under `in-addr.arpa` and `ip6.arpa`), `CAA` to restrict which certificate authorities may issue certificates for your domain, the DNSSEC types (`DNSKEY`, `DS`, `RRSIG`, `NSEC`), and `SVCB`/`HTTPS`.

## Caching, TTL & negative answers {#c4-dns-cache-ttl}

Caching is what makes DNS fast and cheap: each answer is stored by every resolver that sees it and reused until its **time to live (TTL)** runs out. The TTL is a number of seconds set by the zone owner on each record. It is a promise that the data may be reused for that long, and it is also the main cause of "I changed the record but people still reach the old server".

Caches exist at several layers, and each counts down its own copy:

| Layer | Example | Notes |
|---|---|---|
| Application / runtime | JVM `InetAddress` cache, browser host cache | Can ignore or override record TTLs |
| Operating system | `systemd-resolved`, macOS `mDNSResponder` | Shared by processes on the host |
| Local forwarder | Home router, node-local DNS cache in Kubernetes | Optional |
| Recursive resolver | ISP, corporate, `1.1.1.1`, CoreDNS | Shared by many clients |

When a resolver hands out a cached answer, it reduces the TTL by the time the record has spent in its cache. A client that receives an answer with TTL 180 knows the resolver fetched it 120 seconds ago (if the original TTL was 300) and that it may keep it for at most 180 more seconds. This means the worst-case staleness after you change a record is roughly the old TTL — *provided every layer honours TTLs*. Some do not: older JVMs with a security manager cached forever, some clients and middleboxes enforce minimum TTLs, and connection pools keep using an established connection to the old address regardless of DNS.

**Negative answers are cached too.** If a name does not exist, the authoritative server returns **NXDOMAIN** ("non-existent domain"). If the name exists but has no records of the requested type (for example, an `AAAA` query for an IPv4-only host), it returns a successful response with an empty answer, informally **NODATA**. Both include the zone's `SOA` record, and per RFC 2308 the negative answer may be cached for the smaller of the `SOA` record's own TTL and its last field (the "minimum"). Negative caching protects authoritative servers from repeated queries for typos and missing names — but it also bites: if a client looks up a name *before* you create it, the NXDOMAIN may be cached for the negative TTL, so the brand-new record appears not to work.

The following program simulates a resolver cache on a virtual clock, with a positive TTL of 300 seconds and a negative TTL of 60 seconds:

```java title="DnsCacheDemo.java"
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class DnsCacheDemo {
    // A cached answer: either addresses or a negative answer, plus when it expires.
    record Entry(Optional<String> address, long expiresAt) {}

    static long now = 0;                       // simulated clock in seconds
    static final Map<String, Entry> cache = new HashMap<>();
    static int upstreamQueries = 0;

    // Stand-in for the authoritative servers: name -> (address, TTL).
    static Entry askAuthoritative(String name) {
        upstreamQueries++;
        return switch (name) {
            case "api.example.com" -> new Entry(Optional.of("203.0.113.10"), now + 300);
            // NXDOMAIN: the negative TTL comes from the zone's SOA record.
            default -> new Entry(Optional.empty(), now + 60);
        };
    }

    static String resolve(String name) {
        Entry e = cache.get(name);
        String source = "cache";
        if (e == null || now >= e.expiresAt()) {   // miss or expired
            e = askAuthoritative(name);
            cache.put(name, e);
            source = "upstream";
        }
        long ttlLeft = e.expiresAt() - now;
        String answer = e.address().orElse("NXDOMAIN");
        return String.format("t=%3ds %-16s -> %-12s (%s, ttl left %ds)",
                now, name, answer, source, ttlLeft);
    }

    public static void main(String[] args) {
        System.out.println(resolve("api.example.com"));
        now = 120;
        System.out.println(resolve("api.example.com"));
        System.out.println(resolve("apii.example.com"));
        now = 150;
        System.out.println(resolve("apii.example.com"));
        now = 300;
        System.out.println(resolve("api.example.com"));
        System.out.println("upstream queries: " + upstreamQueries);
    }
}
```

```output
t=  0s api.example.com  -> 203.0.113.10 (upstream, ttl left 300s)
t=120s api.example.com  -> 203.0.113.10 (cache, ttl left 180s)
t=120s apii.example.com -> NXDOMAIN     (upstream, ttl left 60s)
t=150s apii.example.com -> NXDOMAIN     (cache, ttl left 30s)
t=300s api.example.com  -> 203.0.113.10 (upstream, ttl left 300s)
upstream queries: 3
```

Walk through it. The first lookup misses and stores the answer until `t=300`. At `t=120` the answer comes from cache with 180 seconds left — exactly the decremented TTL a real resolver would return. The typo `apii` misses, and the NXDOMAIN is cached, so the repeat at `t=150` does not leave the cache. At `t=300` the positive entry has expired and the resolver asks again. Five lookups cost three upstream queries. If you had changed the address at `t=10`, every client of this resolver would have received the old address until `t=300`.

**Choosing a TTL** is a trade-off between agility and load/latency. A short TTL (30–60 seconds) lets you move traffic quickly but makes more queries reach your authoritative servers and makes more client requests pay a lookup. A long TTL (hours) is cheap and resilient — clients keep working from cache even if your authoritative servers are briefly unreachable — but changes are slow. The standard migration technique combines both: days before a planned change, lower the TTL (and wait at least the *old* TTL so every cache has picked up the new one), make the change, verify, then raise the TTL again.

**In Java**, `InetAddress` keeps its own cache. Its lifetime is set by the security properties `networkaddress.cache.ttl` and `networkaddress.cache.negative.ttl` (in `$JAVA_HOME/conf/security/java.security`, or via `Security.setProperty` before the first lookup). In current JDKs, when no TTL is configured the positive cache lasts 30 seconds — an implementation default, not the record's TTL — and the shipped file sets the negative cache to 10 seconds. A long-lived service that must follow DNS changes promptly should check this value, and remember that pooled connections ([[c4-connection-pooling]]) bypass DNS entirely until they are closed.

## UDP, TCP, DoT, DoH & DoQ {#c4-dns-transport}

DNS transport is the question of how query and response bytes travel between client and server. The message format is the same compact binary format everywhere; what changes is the carrier: plain UDP or TCP on port 53, or an encrypted channel — **DNS over TLS (DoT)**, **DNS over HTTPS (DoH)** or **DNS over QUIC (DoQ)**.

**UDP on port 53** is the classic default. A query fits in one datagram and the answer in one more, so a lookup costs a single round trip with no connection setup. The cost is that UDP is unreliable — the client must retransmit after a timeout (often one to five seconds, which is why a lost DNS packet shows up as a suspiciously round delay) — and that the original standard capped UDP messages at 512 bytes. **EDNS(0)** (Extension Mechanisms for DNS) lets the client advertise a larger buffer; the 2020 "DNS Flag Day" recommended 1,232 bytes, small enough to avoid IP fragmentation on almost every path.

**TCP on port 53** is used when the answer does not fit. The server sets the **TC (truncated)** flag in its UDP reply, and the client retries the same query over TCP, where each message is prefixed with a two-byte length. Large responses happen more often than people expect: DNSSEC signatures, many `TXT` records, or long `A` record lists. TCP is also used for zone transfers (`AXFR`/`IXFR`) between primary and secondary servers. A firewall rule that allows only UDP 53 is therefore a classic cause of lookups that fail only for some names. Support for DNS over TCP is mandatory for servers (RFC 7766).

Plain DNS over UDP or TCP is **neither encrypted nor authenticated**. Anyone on the path — the café Wi-Fi, an ISP — can see which names you look up and can forge answers. The encrypted transports address the privacy and on-path tampering problems:

| Transport | Standard | Carrier | Port | Notes |
|---|---|---|---|---|
| DoT | RFC 7858 | TLS over TCP | 853 | Distinct port, easy for networks to identify and block |
| DoH | RFC 8484 | HTTPS (HTTP/2 or HTTP/3) | 443 | Looks like ordinary web traffic; used by browsers |
| DoQ | RFC 9250 | QUIC | 853 (UDP) | No TCP head-of-line blocking; fast connection setup |

All three wrap the same binary DNS message; they differ in how they blend in and how fast they are. DoT and DoQ use a dedicated port, so a network administrator can see and choose to permit or block them. DoH runs on port 443 alongside normal web traffic, which makes it hard to block selectively — a privacy benefit for users and a problem for enterprises that rely on DNS filtering, which is why browsers that enable DoH by default typically disable it when they detect enterprise policies. The encrypted transports keep a connection open and reuse it for many queries, so the TLS or QUIC handshake (see [[c4-tls]]) is paid once, not per lookup.

Two limits are worth stating precisely. First, these transports protect only the hop they run on, usually stub-to-resolver. The resolver itself sees every name you ask for, and its queries to authoritative servers are still mostly plain UDP. You have moved your trust to the resolver operator, not removed it. Second, encryption does not prove the *data* is genuine — a compromised or malicious resolver can still lie over an encrypted channel. Data authenticity is DNSSEC's job.

## DNSSEC & cache-poisoning defense {#c4-dnssec}

**DNS Security Extensions (DNSSEC)** add digital signatures to DNS data, so a validating resolver can check that an answer really came from the zone's owner and was not altered. It provides **origin authentication and integrity**, not confidentiality: DNSSEC-signed answers are still readable by anyone on the path.

The problem it solves is **cache poisoning**: tricking a resolver into caching a forged answer, so that every client behind it is sent to the attacker's address. Over UDP, a resolver accepts the first reply that matches its outstanding query — same question, from the server's address, with the same 16-bit **transaction ID**, to the same source port. An off-path attacker who cannot see the query can still flood the resolver with guesses. In 2008 Dan Kaminsky showed how to make this practical: query many random non-existent subdomains (`a1.bank.example`, `a2.bank.example`, …) so that each forces a fresh upstream query and gives a fresh chance to win the race, and include forged authority records in the spoofed reply so that winning once hijacks the entire domain. The emergency fix was **source port randomisation**, which multiplies the 65,536 transaction IDs by tens of thousands of possible ports. That raises the cost of guessing enormously, but it is a probabilistic defence; it does nothing against an attacker who can see the traffic.

DNSSEC makes forgery detectable instead. Its moving parts are a handful of record types:

- **`DNSKEY`** — the zone's public keys, published at the apex. Usually a **Key Signing Key (KSK)** signs the key set, and a **Zone Signing Key (ZSK)** signs everything else, so the frequently rotated ZSK can change without involving the parent.
- **`RRSIG`** — a signature over one RRset, made with the zone's private key, with an inception and expiry time.
- **`DS` (Delegation Signer)** — a hash of the child zone's KSK, published in the *parent* zone. This is the link that chains trust downward.
- **`NSEC` / `NSEC3`** — signed proof that a name or type does *not* exist ("there is nothing between `alpha` and `delta`"), so even NXDOMAIN answers can be authenticated. `NSEC3` uses hashed names to make listing the whole zone harder.

Validation follows a **chain of trust** from a single key the resolver already trusts: the root zone's KSK, configured as a **trust anchor**. To validate `api.example.com A`:

```mermaid title="DNSSEC chain of trust"
flowchart TD
  TA["Trust anchor: root KSK (built into resolver)"] --> R["Root DNSKEY set (verified)"]
  R --> DSC["DS for com. signed by root"]
  DSC --> C["com. DNSKEY set matches DS"]
  C --> DSE["DS for example.com. signed by com."]
  DSE --> E["example.com. DNSKEY set matches DS"]
  E --> A["RRSIG over api.example.com A verified"]
```

Each step uses keys that the previous step authenticated. If any signature fails, is expired, or a `DS` exists but no matching key does, the validating resolver returns **SERVFAIL** rather than a possibly forged answer. If every step succeeds it sets the **AD (authenticated data)** flag. A zone whose parent has no `DS` for it is simply unsigned ("insecure") and is answered normally.

What DNSSEC does not do matters as much. It does not encrypt (use DoT/DoH/DoQ for that). The protection reaches only as far as validation happens: most stub resolvers trust the AD bit from their recursive resolver, so the last hop is protected only if it is itself secured. And it makes your zone more fragile operationally — an expired signature or a botched key rollover makes your domain *fail to resolve* for every validating resolver, which is worse than being unsigned. Signatures must be refreshed continuously (managed DNS providers automate this), and a KSK change requires updating the `DS` at the registrar in the right order. Responses also grow, pushing more queries onto TCP.

In practice: DNSSEC is widely validated by large public resolvers, but many popular domains remain unsigned because the operational risk is felt immediately and the benefit is less visible. TLS certificates (see [[c4-certificates-pki]]) protect HTTPS even when DNS is poisoned — a poisoned address leads to a server that cannot present a valid certificate for the name — which is part of why the web has tolerated unsigned DNS. DNSSEC matters most where nothing else authenticates the data: mail routing, `TXT`-based policy, and protocols such as DANE that publish certificate information in DNS.

## SVCB & HTTPS records {#c4-svcb-https-records}

**SVCB (Service Binding)** and its HTTP-specific form, the **HTTPS** record, are DNS record types (RFC 9460, 2023) that tell a client not only *where* a service is but *how* to connect to it: which protocols it speaks, which port, address hints, and keys for Encrypted Client Hello. They let a client skip guesswork and extra round trips before its first request.

Consider what a browser has to discover today before speaking HTTP/3. With only `A`/`AAAA` records, it connects over TCP and TLS, receives an `Alt-Svc` header in the HTTP response saying "HTTP/3 is available on UDP 443", and can use QUIC only for *later* connections. With an `HTTPS` record, the information arrives with the DNS answer:

```text
example.com.     300 IN HTTPS 1 . alpn="h3,h2" ipv4hint=203.0.113.10 ech="AEn+DQBF..."
www.example.com. 300 IN HTTPS 1 example.com.
```

The record has three parts:

- **Priority.** `0` means **AliasMode**; `1` and above mean **ServiceMode**, with lower numbers preferred when several records exist.
- **Target name.** In ServiceMode, `.` means "the owner name itself"; anything else names the host to connect to. In AliasMode it is the name to alias to.
- **SvcParams** (ServiceMode only). Key/value pairs: `alpn` lists the application protocols, matching the ALPN identifiers used in the TLS handshake ([[c4-sni-alpn]]); `port` overrides the default port; `ipv4hint`/`ipv6hint` give addresses the client may use while its `A`/`AAAA` lookups are still in flight; `ech` carries the Encrypted Client Hello configuration, which lets the client encrypt the server name in its TLS handshake.

AliasMode solves the apex problem from the records section. A record like `example.com. 3600 IN HTTPS 0 myapp.cdn.example.net.` aliases the apex to a CDN hostname *for HTTPS clients*, without the conflicts a `CNAME` would cause, because it is just another record type that coexists with `SOA` and `NS`. Clients that do not understand `HTTPS` records still need `A`/`AAAA` at the apex, so in practice providers continue to flatten as well.

`SVCB` is the general form used by other protocols, with a protocol-specific prefix such as `_dns.resolver.example` for discovering encrypted DNS resolvers. `HTTPS` is `SVCB` with HTTP defaults built in, published at the plain host name (or at `_8443._https.example.com` for a non-default port).

Support is uneven and that shapes how you use it. Major browsers query `HTTPS` records — Safari since 2020, Chrome and Firefox later, usually when using a resolver that returns them — while most server-side HTTP clients, including Java's `HttpClient`, do not; they connect using `A`/`AAAA` as usual. The record is therefore an optimisation layered on top of ordinary records, never a replacement. How browsers combine it with `Alt-Svc` and fall back when UDP is blocked is covered in [[c4-h3-discovery-fallback]].

## Service discovery & split-horizon DNS {#c4-service-discovery}

**Service discovery** is how one service finds the current network locations of another — for example, how the `orders` service finds healthy instances of `payments` when instances start, stop and move all the time. DNS is the oldest and most widely supported discovery mechanism, because every language and runtime can already resolve names. **Split-horizon DNS** is the related practice of giving different answers for the same name depending on who asks, typically internal clients versus the public internet.

**Discovery through DNS** turns names into the contract between services: the caller is configured with `payments.prod.svc.cluster.local`, and whatever registers instances keeps the records current. In Kubernetes ([[c4-kubernetes-networking]]), the cluster DNS server (usually CoreDNS) creates records automatically:

- A normal `Service` named `payments` in namespace `prod` gets `payments.prod.svc.cluster.local`, resolving to one stable virtual IP. Connections to it are load-balanced to healthy pods by kube-proxy or the network plugin, so DNS answers never change as pods come and go.
- A **headless** service (`clusterIP: None`) instead returns one `A` record per ready pod, letting the client choose — useful for databases and stateful sets, where each pod also gets its own name like `db-0.db.prod.svc.cluster.local`.
- Named ports get `SRV` records such as `_grpc._tcp.payments.prod.svc.cluster.local`.

Pods find these through **search domains** in `/etc/resolv.conf`, so code can say `payments` or `payments.prod`. Kubernetes also sets `ndots:5`, meaning any name with fewer than five dots is first tried with each search domain appended. A lookup of `api.github.com` therefore produces several failed internal queries (`api.github.com.prod.svc.cluster.local`, and so on) before the real one. Writing external names with a trailing dot (`api.github.com.`) or lowering `ndots` avoids that extra load.

Outside Kubernetes, **Consul** serves registered services at names like `payments.service.consul`, returning only instances whose health checks pass; cloud platforms offer similar private DNS registries ([[c4-cloud-dns-discovery]]). Some systems skip DNS and use a registry API directly — Netflix Eureka with client-side load balancing, or a service mesh ([[c4-service-mesh]]) whose sidecars receive endpoint lists from a control plane. Those react to changes in seconds without TTL lag, at the cost of a client library or sidecar. The design trade-offs are taken further in [[d6-service-discovery]].

DNS-based discovery has the same limits as DNS everywhere. Caches lag behind changes, so short TTLs (Kubernetes uses 5 seconds for cluster records by default) and clients that actually re-resolve are required. DNS carries no load or health information beyond presence in the answer. And long-lived connections ignore DNS updates entirely: an HTTP/2 or gRPC client that opened connections to three pods will keep using those three, even after ten more scale up, unless it periodically re-resolves and rebalances.

**Split-horizon DNS** serves different views of a zone. Inside the corporate network or a cloud VPC, `api.example.com` resolves to `10.0.4.20`, the private load balancer; from the internet it resolves to a public address, or does not exist at all for internal-only names like `grafana.example.com`. Implementations include BIND "views", private hosted zones in Route 53 attached to specific VPCs, and conditional forwarding on corporate resolvers. It keeps internal traffic on internal paths (cheaper, no hairpin through the internet), hides internal topology, and lets one name work for everyone.

The cost is debugging confusion: the same `dig` command gives different answers on a laptop at home, on the VPN, and on a server, and a certificate or redirect that works internally may fail externally. When a name "resolves wrong", first establish *which resolver* answered and therefore which view you saw.

## DNS failure, stale cache & failover {#c4-dns-failure}

DNS failure covers everything that stops a client from getting a correct, current answer: resolvers that time out, authoritative servers that are down or misconfigured, answers that are cached long after they became wrong, and answers that point to dead servers. Because DNS sits in front of every connection, these failures look like application outages, and they are among the most common root causes of large incidents.

**Failure modes and how they look to an application:**

| Symptom | Likely cause |
|---|---|
| `UnknownHostException` for a name that exists | NXDOMAIN cached from before the record existed, wrong search domain, or split-horizon view |
| Lookups take exactly 5 s (or 1, 2, 10) | A lost UDP packet and the resolver's retry timeout, or an unreachable first nameserver in `resolv.conf` |
| `SERVFAIL` for one domain only | Authoritative servers down or lame, or DNSSEC validation failing (expired signatures) |
| Failures only for some names, or large answers | UDP-only firewall blocking TCP fallback, or fragmented EDNS responses dropped |
| Traffic still reaching an old server | Unexpired caches, a JVM or client cache overriding the TTL, or pooled connections |
| Everything fails at once | The resolver itself is overloaded or down, or the provider's authoritative service failed |

Two properties make DNS failures spread. Every request that needs a fresh lookup blocks on it, and many runtimes resolve synchronously — `InetAddress.getByName` blocks the calling thread — so a slow resolver turns into exhausted thread pools. And retries multiply load: a struggling resolver receives every client's retries on top of normal traffic. Mitigations on the client side are straightforward: run a local caching resolver (for example, node-local DNS in Kubernetes), list more than one resolver, set explicit lookup timeouts in the client where the library allows it, and reuse connections so that most requests need no lookup at all.

**Serving stale data.** RFC 8767 lets a resolver keep expired records and serve them, with a short TTL, when it cannot reach the authoritative servers. That turns an authoritative outage from "your domain vanishes when caches expire" into "clients keep using the last-known answer", which is almost always better. Several large resolvers do this, and recent JDKs have an analogous `networkaddress.cache.stale.ttl` property (check your version's `java.security` file, where it is documented). The trade-off is that stale answers might point to a server you deliberately removed.

**DNS-based failover.** Managed DNS services can run health checks against your endpoints and change the answer automatically: Route 53 failover routing returns the primary's address while its health check passes and the secondary's when it fails ([[c15-route53-health-failover]]). The time to fail over is roughly *health-check detection time + record TTL + client cache behaviour*. With a 30-second detection interval and a 60-second TTL, most clients move within about two minutes; clients with long-lived connections or overriding caches move later. DNS failover is therefore a good fit for regional disaster recovery and a poor fit for per-request reliability, which belongs in load balancers and client retries ([[c4-load-balancers]], [[c4-timeouts-retries-jitter]]). Anycast, in which the same address is announced from many locations, moves traffic at the routing layer without waiting for any cache.

**Making your own DNS resilient:** use at least two authoritative servers on separate networks (some organisations use two independent DNS providers so that one provider's outage does not take them offline); keep TTLs on critical records long enough to ride out a short authoritative outage; monitor resolution from outside your network; automate DNSSEC signing if you use it; and treat DNS changes as deployments, with review and a rollback plan, because a wrong record is cached by the world for its TTL and cannot be recalled.

## How a lookup works internally

A DNS message, whether carried over UDP, TCP, or HTTPS, has a fixed 12-byte **header** followed by four sections. The header holds the 16-bit ID, flags (QR query/response, AA, TC, RD, RA recursion available, AD, CD checking disabled), a 4-bit response code (`NOERROR` 0, `SERVFAIL` 2, `NXDOMAIN` 3, `REFUSED` 5), and counts for each section. The **question** section repeats the name, type and class. The **answer** section holds records answering it, the **authority** section holds `NS` records for referrals or the `SOA` for negative answers, and the **additional** section holds glue and the EDNS `OPT` pseudo-record. Names are encoded as length-prefixed labels (`3api7example3com0`), with pointers back to earlier occurrences to save space.

From the application's perspective, a Java call goes like this: `InetAddress.getAllByName("api.example.com")` checks the JVM cache; on a miss it calls the platform resolver (`getaddrinfo` on Linux and macOS), which consults `/etc/hosts` and `nsswitch.conf`, then sends queries to the servers in `resolv.conf`, often for `A` and `AAAA` in parallel. The resolver walks the hierarchy if needed and returns the answer, the OS may cache it, and the JVM caches it for `networkaddress.cache.ttl`. Only then can the HTTP client open a TCP connection — so DNS time is part of every cold request's latency, visible as the "DNS lookup" phase in `curl -w` timing or browser dev tools.

## In real systems

- **Traffic management.** CDNs and global load balancers answer differently by client location (GeoDNS or latency-based routing), often keyed off the resolver's address or the EDNS Client Subnet option. Blue-green and regional cutovers are performed by changing records with lowered TTLs.
- **Ownership proofs.** Certificate authorities using ACME (Let's Encrypt) can verify control of a domain with a `TXT` record at `_acme-challenge.example.com`, which is also the only ACME method that can issue wildcard certificates.
- **Email deliverability** depends on correct `MX`, SPF, DKIM and DMARC records; a missing one sends mail to spam.
- **Infrastructure as code.** Records are managed in Terraform or CloudFormation alongside the resources they point to, so that a load balancer and its name are created and destroyed together.
- **Security monitoring.** Resolver logs reveal malware beaconing and data exfiltration over DNS, and "dangling" `CNAME`s pointing to deleted cloud resources enable subdomain takeover.

## Trade-offs and alternatives

DNS gives you a universal, cached, decentralised naming layer that every client understands. Its costs follow from caching: changes propagate slowly and unevenly, it knows nothing about load or health unless a provider adds it, and plain DNS is unauthenticated and unencrypted unless you add DNSSEC and an encrypted transport.

| Approach | Strength | Weakness | Use when |
|---|---|---|---|
| Public DNS with sensible TTLs | Universal, cheap, resilient | Change lag | Naming any public endpoint |
| DNS health-check failover | No client changes | Minutes to converge | Regional disaster recovery |
| Anycast | Instant at routing layer | Needs BGP and network control | Global edge services, resolvers |
| Registry API / service mesh | Seconds to converge, rich metadata | Client library or sidecar | Fast-changing internal fleets |
| `/etc/hosts` or static IPs | No dependency | Manual, brittle | Local development only |

## Common mistakes

- **Changing a record without lowering the TTL first.** With a TTL of one day, the old answer can survive a day after the change. Lower it at least one old-TTL period before the change.
- **Expecting a `CNAME` at the apex.** Standard DNS forbids it; use your provider's ALIAS or flattening feature, or an `HTTPS` AliasMode record alongside it.
- **Testing a name before creating it.** The NXDOMAIN gets cached for the negative TTL; wait it out or flush caches rather than concluding the record is broken.
- **Treating multiple `A` records as load balancing with health checks.** DNS will keep returning a dead address until someone removes it.
- **Blocking TCP port 53.** Truncated responses then fail, typically only for DNSSEC-signed or large answers.
- **Assuming DNS changes reach running services.** Connection pools, JVM caches and long-lived HTTP/2 connections keep the old address; design clients to re-resolve.
- **Putting secrets in `TXT` records.** All DNS data is public and widely cached.
- **Forgetting search domains in Kubernetes.** `ndots:5` turns each external lookup into several, multiplying load on cluster DNS.

## Interview perspective

**"What happens when you type a URL?"** Mention the DNS step precisely: browser and OS caches, the stub resolver sending a recursive query to a resolver, the resolver's iterative walk (often from cache), the TTL on the result, and that only then does the TCP/TLS connection start. Strong answers note that `A` and `AAAA` may be queried in parallel and that HTTPS records can advertise HTTP/3.

**"A record vs CNAME?"** An `A` record maps a name directly to an address; a `CNAME` aliases the whole name to another name, cannot coexist with other records, and so cannot be used at the apex.

**"Why do DNS changes take time to propagate?"** There is no push: each cache keeps the old answer until its TTL expires, and some layers override TTLs. "Propagation" is really cache expiry.

**Follow-ups:** how you would migrate a service with minimal downtime (lower TTL, change, verify, raise TTL); DoH versus DNSSEC (privacy of the query versus authenticity of the data); how services find each other in Kubernetes (cluster DNS, virtual IPs versus headless services). A strong signal is connecting DNS to the rest of the stack: pooled connections not re-resolving, synchronous lookups blocking threads, and certificates protecting HTTPS even when DNS is spoofed.

## Practice

1. Look up `example.com` with `dig +trace example.com` (if you have `dig`) and identify which response is a referral and which is authoritative. Note the TTL on each.
2. A record has TTL 86,400 and you must move it to a new address next Tuesday at 10:00 with no more than five minutes of stale traffic. Write the schedule of TTL changes.
3. Modify `DnsCacheDemo` so the resolver can serve stale answers for up to 120 seconds when `askAuthoritative` throws an exception, and print which answers were stale.
4. Explain why a Kubernetes pod looking up `api.github.com` sends several queries, and give two ways to reduce them.

```quiz
Q: A resolver receives a query for `api.example.com` with a cold cache. What does the root server return?
- [ ] The address of `api.example.com`
- [x] A referral listing the `.com` nameservers
- [ ] A recursive answer after querying the `.com` servers itself
- [ ] NXDOMAIN, because the root does not know the name
> Root servers know only the TLD delegations, so they answer iteratively with a referral. They never recurse for clients, and they do not return NXDOMAIN for names under an existing TLD; they simply do not hold that data.
```

```quiz
Q: You add `www.example.com A 203.0.113.50`, but a colleague who checked the name five minutes earlier still gets "not found". What is the most likely reason?
- [ ] The record's TTL is too long
- [ ] DNS changes must be pushed to every resolver
- [x] Their resolver cached the earlier NXDOMAIN for the zone's negative-caching TTL
- [ ] `A` records take an hour to become authoritative
> Negative answers are cached for the minimum of the SOA TTL and its last field. The new record's own TTL does not matter until the cached NXDOMAIN expires, and DNS has no push mechanism.
```

```quiz
Q: Which statement about DNS over HTTPS (DoH) and DNSSEC is correct?
- [ ] Both encrypt queries, so either alone is sufficient
- [ ] DoH proves an answer was signed by the zone owner
- [x] DoH hides queries from the network path; DNSSEC lets a resolver verify the data is authentic
- [ ] DNSSEC encrypts responses between the authoritative server and the resolver
> They solve different problems. DoH protects the stub-to-resolver hop from observers and tampering but trusts the resolver. DNSSEC adds signatures that prove origin and integrity of the data, but nothing is encrypted.
```

## Quick revision {#quick-revision}

- DNS maps names to records; it is hierarchical (root → TLD → authoritative), delegated by `NS` records with glue, and heavily cached.
- 13 root server identities, each served by many anycast instances; resolvers start from root hints.
- Stub → recursive resolver: recursive query (RD flag). Resolver → servers: iterative, receiving referrals until an authoritative answer (AA flag).
- `A`/`AAAA` addresses; `CNAME` alias (no other records alongside, so not at the apex); `MX` mail with preference; `TXT` SPF/DKIM/DMARC/verification; `NS` delegation; `SRV` host and port; `SOA` zone metadata and negative TTL.
- TTL sets cache lifetime at every layer; resolvers decrement it. NXDOMAIN/NODATA are cached for min(SOA TTL, SOA minimum).
- Migrate by lowering TTL ahead of time, changing, verifying, raising. JVM caches positive answers 30 s by default when unconfigured, negative 10 s.
- UDP 53 by default; TC flag → retry over TCP 53; EDNS(0) enlarges UDP payloads (1,232 bytes recommended).
- DoT (TCP 853), DoH (443), DoQ (UDP 853) encrypt stub-to-resolver; they do not authenticate data.
- DNSSEC: `DNSKEY`, `RRSIG`, `DS`, `NSEC/NSEC3`; chain of trust from the root key; failure → SERVFAIL; no encryption. Defends cache poisoning, which source port randomisation only made harder.
- SVCB/HTTPS (RFC 9460): priority, target, `alpn`, `port`, address hints, `ech`; AliasMode works at the apex.
- Kubernetes: `svc.namespace.svc.cluster.local`, headless services return pod IPs, `ndots:5`. Split-horizon: different answers inside and outside.
- Failures: resolver timeouts block threads; serve-stale (RFC 8767) helps; DNS failover converges in detection + TTL + client caching time.

## Key takeaways {#key-takeaways}

- DNS separates a service's stable name from its changing addresses, using delegation to spread authority and caching to spread load.
- Every answer is reused until its TTL expires, so TTLs are a deliberate trade-off between agility and resilience, and "propagation" is really cache expiry.
- Record types encode different facts; know the `CNAME` rules and why the apex needs ALIAS or `HTTPS` records.
- Encrypted transports protect privacy on one hop; DNSSEC protects data authenticity end to end; neither replaces the other.
- Inside a platform, DNS is the default service-discovery mechanism, but clients must re-resolve and rebalance for it to work.
- Treat DNS as a critical dependency: redundant authoritative servers, local caching resolvers, timeouts, and changes managed like deployments.
