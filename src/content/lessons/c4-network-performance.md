---
summary: Network performance is governed by a few physical facts — the speed of light, packet loss and how much data can be in flight — and by how software reacts to them with timeouts, retries and rate limits. You will learn to build a latency budget from round trips, explain tail latency, size TCP windows with the bandwidth–delay product, design safe retries, and break a slow request into its DNS, connect, TLS, first-byte and download phases.
difficulty: intermediate
minutes: 60
objectives:
  - Estimate end-to-end latency by counting round trips and multiplying by RTT, and explain why distance sets a floor
  - Explain how packet loss and retransmission create tail latency, and why fan-out amplifies it
  - Design timeouts and retries with exponential backoff and jitter that do not cause retry storms
  - Calculate the bandwidth–delay product and use it to explain why a fast link can still be slow
  - Compare token bucket and leaky bucket shaping, and break a request's time into DNS, connect, TLS, TTFB and download
---

## Introduction

A user in Sydney says your API is slow. Your dashboards show the service answering in 20 ms. Both are telling the truth. The user's request crossed an ocean several times before your code ran: once to resolve the name, once to open a TCP connection, once more for TLS, and once for the request itself. Each crossing takes about as long as light needs to travel there and back, and no amount of server tuning changes that.

**Network performance** is about understanding where that time goes. A small number of ideas explain almost everything you will see in production:

- **Latency** is dominated by round trips, and the round-trip time (RTT) has a physical floor set by distance.
- **Loss** is rare per packet but common per request, and recovering from it is slow, which creates **tail latency**.
- **Throughput** on a long path is limited by how much data can be in flight, the **bandwidth–delay product**.
- Software's reaction to slowness — **timeouts, retries and rate limiting** — can make things much better or much worse.

This lesson builds each idea, with the arithmetic shown, and ends with how to measure a single request's phases so you can tell which idea applies to the problem in front of you.

## Before you start

- [[c4-tcp]] and [[c4-tcp-handshake]] — connection setup costs a round trip before data flows.
- [[c4-tcp-flow-control]] and [[c4-tcp-congestion-control]] — the receive window and congestion window this lesson uses to explain throughput.
- [[c4-tls13-handshake]] — how many round trips TLS adds.
- [[c4-network-troubleshooting]] — the request lifecycle and the tools (`curl`, `ss`) used for measurement here.
- Percentiles: p50 is the median; p99 is the value 99% of requests are faster than.

## The intuition

Picture a motorway between two cities. **Latency** is how long one car takes to drive the length of it. **Bandwidth** is how many lanes it has. Adding lanes lets more cars arrive per hour, but does not make any single car arrive sooner. A web request is often one car making several trips — there and back for DNS, there and back for the handshake — so for small requests, the length of the road matters far more than the number of lanes.

Now add a rule: the sender may only have a certain number of cars on the road before hearing back that the first one arrived. On a short road that hardly matters. On a very long road, the sender spends most of its time waiting, and most lanes stay empty. That is the bandwidth–delay product, and it is why "we upgraded to 10 Gbps" sometimes changes nothing.

The analogy breaks in one place: on a network, cars that hit congestion are not delayed politely — some are destroyed (dropped) and must be sent again after the sender notices, which is far slower than just queuing.

## RTT & End-to-End Latency Budgets {#c4-latency-budget-rtt}

**Round-trip time (RTT)** is the time for a packet to go from one host to another and for the reply to come back. It is the basic unit of network latency because almost every protocol step is a question followed by an answer: a DNS query and its response, a SYN and its SYN-ACK, a request and its first byte.

### Distance sets a floor

Light in optical fibre travels at roughly two-thirds of its speed in a vacuum, about 200,000 km per second, or **about 5 microseconds per kilometre**. A round trip covers the distance twice, so a useful rule is **about 1 ms of RTT per 100 km of fibre**. Real paths are longer than straight lines and pass through routers and queues, so measured RTTs are usually 1.5 to 2 times the theoretical minimum.

| Path | Approx. distance | Fibre floor (RTT) | Typical measured RTT |
|---|---|---|---|
| Same data centre | < 1 km | ~0.01 ms | 0.1–0.5 ms |
| Same region, different zones | 10–100 km | 0.1–1 ms | 1–2 ms |
| New York – London | 5,600 km | ~56 ms | 70–80 ms |
| London – Sydney | 17,000 km | ~170 ms | 250–300 ms |

These typical values are indicative and vary with routing; measure your own paths with `ping` or `mtr`. The point is the floor: no protocol or hardware upgrade gets New York to London below about 56 ms. Only moving the endpoint closer — a CDN edge, a regional deployment — reduces it.

### Counting round trips

A **latency budget** is the total time you can afford for an operation, divided among its steps. For network work, the first step is to count round trips and multiply by RTT. For a first HTTPS request to a new host:

| Step | Round trips |
|---|---|
| DNS lookup (cache miss at the resolver can add more) | 1 |
| TCP handshake | 1 |
| TLS 1.3 handshake | 1 (TLS 1.2: 2) |
| HTTP request → first byte of response | 1 + server processing time |
| **Total before the body arrives** | **4 + server time** |

At 80 ms RTT that is 320 ms of waiting plus whatever the server takes. A server that responds in 20 ms is a small part of a 340 ms experience. On a reused connection (see [[c4-keep-alive]] and [[c4-connection-pooling]]) the same request costs one round trip, 80 ms plus server time. That single difference is often larger than any code optimisation available.

Several technologies exist solely to remove round trips: TLS session resumption and 0-RTT ([[c4-tls-resumption]]), HTTP/3 combining transport and TLS setup ([[c4-http3]]), DNS caching, and CDNs that terminate TCP and TLS close to the user and keep warm connections back to the origin.

### Budgets inside a system

The same arithmetic applies between services. Suppose a page must render within 300 ms at p99 and the API gateway calls an orders service, which calls a database three times sequentially. Each in-region hop costs about 1 ms of RTT, so the network itself is cheap — but *sequential* calls add up, and each service's p99 adds to the total. Writing the budget down forces design decisions: run independent calls in parallel, batch the three database queries into one, or cache. A budget also tells you what timeout each hop can afford, which connects directly to [[c4-timeouts-retries-jitter]].

> [!TIP] The first question about a slow remote call
> Ask "how many round trips, and what is the RTT?" before profiling the server. Twenty sequential calls at 50 ms each is a full second, however fast the server is.

## Packet Loss, Retransmission & Tail Latency {#c4-packet-loss-retransmission}

**Packet loss** is when a packet never reaches its destination. Routers drop packets when their queues are full (congestion), links corrupt them, and overloaded hosts discard them. IP does not recover lost packets; TCP does, by **retransmission** — sending the data again. The cost of loss is not the extra bytes. It is the **time spent noticing** that something was lost.

### How TCP notices loss

TCP numbers every byte and the receiver acknowledges what it has received in order. There are two ways the sender learns a segment was lost:

1. **Fast retransmit.** If later segments arrive, the receiver keeps acknowledging the last in-order byte. Three duplicate ACKs — or the more precise information in **SACK** (selective acknowledgement) blocks — tell the sender a segment is missing, and it resends it after roughly one RTT. This is the cheap case.
2. **Retransmission timeout (RTO).** If nothing comes back — the lost segment was the last in a burst, or the whole burst was lost — the sender waits for a timer. The RTO is computed from measured RTTs, but has a floor (200 ms on Linux) and **doubles** after each consecutive timeout. For SYN packets during the handshake, Linux starts at 1 second (RFC 6298's initial value), then 2, 4 and so on.

So the same 1% loss rate costs a few milliseconds when fast retransmit catches it, but **hundreds of milliseconds or whole seconds** when it falls back to a timeout. A lost SYN alone adds a full second to a connection. This is why a small amount of loss produces a long tail in latency graphs while the median barely moves.

Loss also reduces throughput, because TCP's congestion control treats loss as a sign of congestion and shrinks its sending window ([[c4-tcp-congestion-control]]). For classic loss-based algorithms, the well-known Mathis approximation says steady throughput is roughly proportional to `MSS / (RTT × √p)`, where `p` is the loss rate. Quadrupling loss halves throughput; doubling RTT also halves it. Newer algorithms such as BBR react less sharply to random loss, which is one reason they help on lossy long-distance paths.

One more effect: TCP delivers bytes **in order**. If one segment is lost, everything after it waits in the receiver's buffer until the retransmission arrives. With HTTP/2 many requests share one TCP connection, so one lost packet stalls all of them — **head-of-line blocking** at the transport layer. HTTP/3 over QUIC fixes this by making streams independent ([[c4-http3]]).

### Tail latency and fan-out

**Tail latency** means the slow end of the latency distribution — p99, p99.9 — rather than the average. It matters because users and systems experience the tail far more often than the percentile name suggests.

The reason is **fan-out**. A request that calls many backends in parallel finishes only when the slowest one answers. If each backend call has a 1% chance of being slow (above its own p99), the chance that a request touching N of them hits at least one slow call is `1 − 0.99^N`:

```java title="Tail.java"
public class Tail {
    public static void main(String[] args) {
        // Each backend call is slow (above its p99) with probability 1%.
        for (int fanOut : new int[] {1, 10, 50, 100}) {
            double pSlow = 1 - Math.pow(0.99, fanOut);
            System.out.printf("fan-out %3d -> %.1f%% of requests hit a slow call%n",
                    fanOut, pSlow * 100);
        }
    }
}
```

```output
fan-out   1 -> 1.0% of requests hit a slow call
fan-out  10 -> 9.6% of requests hit a slow call
fan-out  50 -> 39.5% of requests hit a slow call
fan-out 100 -> 63.4% of requests hit a slow call
```

With 100 parallel calls, nearly two in three requests are as slow as a single backend's 1-in-100 worst case. A backend's p99 becomes the front end's typical experience. The same compounding happens over time: a user loading a page that makes 40 requests is very likely to hit the tail on at least one.

Engineers fight the tail in a few ways. **Reduce loss and queueing**: keep links and servers out of saturation, because queues build and packets drop near full utilisation. **Avoid new connections** on the hot path, since lost SYNs cost a second each. **Hedged requests** send a duplicate request to another replica if the first has not answered by, say, the p95 time, and use whichever answer arrives first; this cuts the tail for a small amount of extra load, and is only safe for idempotent reads. And **measure percentiles, not averages**: a mean of 30 ms can hide a p99 of 1.2 s.

You can see retransmissions directly: `ss -ti` on Linux shows a `retrans` counter per connection, `netstat -s` shows system-wide totals, and Wireshark's `tcp.analysis.retransmission` filter finds them in a capture ([[c4-tcpdump-wireshark]]).

## Timeouts, Retries, Backoff & Jitter {#c4-timeouts-retries-jitter}

Every network call can hang: the server may be slow, the packet may be lost, the connection may be dead without either side knowing. A **timeout** bounds how long you wait. A **retry** tries again after a failure. Both are essential, and both are a common cause of outages when designed carelessly.

### Timeouts

Without a timeout, a call to a hung server can block a thread forever. In a Java service with a fixed thread pool, a few hundred such calls exhaust the pool and the whole service stops responding — a failure that spreads to its callers in turn.

A call has distinct phases, and good clients let you bound them separately:

- **Connect timeout** — how long to wait for the TCP (and often TLS) handshake. Healthy handshakes take one or two RTTs, so this can be short: a few hundred milliseconds in-region, a couple of seconds across the internet. A connect timeout firing usually means the host is unreachable or dropping SYNs.
- **Read (or response) timeout** — how long to wait for data once connected. This must cover the server's real processing time at its slow percentiles.
- **Overall deadline** — the total time the caller can afford, including retries.

Java's `HttpClient` exposes `connectTimeout` on the client builder and a per-request `timeout` that bounds waiting for the response headers ([[c4-httpclient-timeouts]]). See [[c12-connect-vs-read-timeout]] for the reliability view.

Choose timeouts from **measured latency and the caller's budget**, not round numbers. A timeout slightly above the dependency's p99.9 lets almost all real responses through while cutting off hangs. And timeouts must shrink as you go down a call chain: if the gateway gives up after 2 s but the service behind it waits 5 s for the database, the service keeps doing work no one will use. Passing a **deadline** down the chain (as gRPC does) lets each hop know how much time is left.

### Retries

Many failures are transient — a lost packet, a reset connection, a server restarting during a deploy, a 503 from an overloaded instance. Retrying turns these into successes. But a retry is only safe when:

1. **The operation is idempotent**, so doing it twice has the same effect as once. A `GET` is; a `POST /payments` usually is not, unless it carries an idempotency key ([[c12-natural-idempotency]], [[c4-http-retries]]).
2. **The error is retryable.** A timeout, connection reset or 503 may succeed next time; a 400 or 404 will not ([[c12-retryable-errors]]).
3. **There is time left** in the caller's deadline.

The danger is **retry amplification**. If each of three layers retries three times, one user request can become 3 × 3 × 3 = 27 requests to the bottom service — exactly when it is already struggling. Retry at one layer, cap attempts, and use a **retry budget** (for example, retries may be at most 10% of requests) so a failing dependency is not hit with several times its normal load ([[c12-retry-amplification]], [[c12-retry-budgets]]).

### Backoff and jitter

Retrying immediately rarely helps: whatever caused the failure is probably still happening. **Exponential backoff** waits longer after each failure — 100 ms, 200 ms, 400 ms, 800 ms — up to a cap ([[c12-exponential-backoff]]).

Backoff alone has a flaw. When a dependency blips, thousands of clients fail *at the same moment*. With identical backoff schedules they all retry at the same moments too, producing synchronised spikes that can knock the dependency over again. This is a **thundering herd**. The fix is **jitter**: randomise each delay. The widely used "full jitter" strategy picks a delay uniformly between zero and the exponential ceiling:

```js title="backoff.js"
// Tiny seeded PRNG so the printed delays are reproducible (Math.random is not).
function mulberry32(seed) {
  return () => {
    seed = (seed + 0x6d2b79f5) | 0;
    let t = Math.imul(seed ^ (seed >>> 15), 1 | seed);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 4294967296;
  };
}

const BASE_MS = 100;
const CAP_MS = 2000;

// "Full jitter": pick uniformly between 0 and the exponential ceiling.
function fullJitterDelay(attempt, random) {
  const ceiling = Math.min(CAP_MS, BASE_MS * 2 ** attempt);
  return Math.floor(random() * ceiling);
}

const random = mulberry32(42);
for (let attempt = 0; attempt < 6; attempt++) {
  const ceiling = Math.min(CAP_MS, BASE_MS * 2 ** attempt);
  console.log(`attempt ${attempt}: ceiling ${ceiling} ms, sleep ${fullJitterDelay(attempt, random)} ms`);
}

// Without jitter, 1000 clients that failed together retry together.
const noJitter = new Set();
const jittered = new Set();
for (let c = 0; c < 1000; c++) {
  noJitter.add(Math.min(CAP_MS, BASE_MS * 2 ** 3));
  jittered.add(Math.floor(fullJitterDelay(3, random) / 10)); // 10 ms buckets
}
console.log(`distinct retry instants, no jitter: ${noJitter.size}`);
console.log(`distinct 10 ms buckets, full jitter: ${jittered.size}`);
```

```output
attempt 0: ceiling 100 ms, sleep 60 ms
attempt 1: ceiling 200 ms, sleep 89 ms
attempt 2: ceiling 400 ms, sleep 340 ms
attempt 3: ceiling 800 ms, sleep 535 ms
attempt 4: ceiling 1600 ms, sleep 279 ms
attempt 5: ceiling 2000 ms, sleep 1053 ms
distinct retry instants, no jitter: 1
distinct 10 ms buckets, full jitter: 80
```

The first loop shows the ceiling doubling until the 2-second cap, while the actual sleep is a random point below it. A seeded generator is used only so the output is reproducible; real code uses `Math.random()` or a per-client random source. The second part shows why jitter matters: without it, all 1,000 clients retry at the same instant (one distinct value); with full jitter, their third retry is spread across all 80 ten-millisecond slots of the 800 ms window, so the dependency sees a gentle stream instead of a wall.

If the server sends a `Retry-After` header (with 429 or 503), respect it instead of your own schedule ([[c12-retry-after]]). And when a dependency fails persistently, stop retrying altogether for a while with a **circuit breaker** ([[c12-circuit-breakers]]).

> [!MISTAKE] Retries without a deadline
> Five retries with backoff capped at 2 s can take over 8 seconds. If the caller's timeout is 3 s, the last retries do work nobody waits for. Bound retries by remaining time, not only by count.

## Bandwidth–Delay Product {#c4-bandwidth-delay-product}

The **bandwidth–delay product (BDP)** is the amount of data that must be in flight — sent but not yet acknowledged — to keep a link fully busy. It is the link's bandwidth multiplied by its RTT:

`BDP (bytes) = bandwidth (bits/s) × RTT (s) / 8`

Think of the path as a pipe. Bandwidth is its width; RTT is how long it takes for data to go out and for the acknowledgement to come back. If the sender stops and waits for acknowledgements before the pipe is full, part of the pipe is always empty and you get less than the link's bandwidth.

TCP limits data in flight to the smaller of two windows: the receiver's advertised **receive window** ([[c4-tcp-flow-control]]) and the sender's **congestion window** ([[c4-tcp-congestion-control]]). Whichever is smaller sets an upper bound on throughput:

`max throughput = window / RTT`

So if the window is smaller than the BDP, the link is under-used however much bandwidth you buy.

```java title="Bdp.java"
public class Bdp {
    // Bandwidth-delay product: how many bytes must be "in flight" to fill the pipe.
    static long bdpBytes(double megabitsPerSecond, double rttMillis) {
        double bitsPerSecond = megabitsPerSecond * 1_000_000;
        return Math.round(bitsPerSecond * (rttMillis / 1000.0) / 8);
    }

    // Max throughput when the window, not the link, is the limit.
    static double windowLimitedMbps(long windowBytes, double rttMillis) {
        return windowBytes * 8 / (rttMillis / 1000.0) / 1_000_000;
    }

    public static void main(String[] args) {
        System.out.println("1 Gbps, 80 ms -> BDP = " + bdpBytes(1000, 80) + " bytes");
        System.out.println("100 Mbps, 2 ms -> BDP = " + bdpBytes(100, 2) + " bytes");
        System.out.printf("64 KiB window, 80 ms -> max %.2f Mbps%n",
                windowLimitedMbps(65_535, 80));
        System.out.printf("4 MiB window, 80 ms -> max %.2f Mbps%n",
                windowLimitedMbps(4 * 1024 * 1024, 80));
    }
}
```

```output
1 Gbps, 80 ms -> BDP = 10000000 bytes
100 Mbps, 2 ms -> BDP = 25000 bytes
64 KiB window, 80 ms -> max 6.55 Mbps
4 MiB window, 80 ms -> max 419.43 Mbps
```

Read the four lines as a story. A 1 Gbps transatlantic link with 80 ms RTT needs **10 MB in flight** to be full. A 100 Mbps link inside a data centre at 2 ms needs only 25 KB. The original TCP header has a 16-bit window field, so without extensions the window cannot exceed 65,535 bytes — and on the 80 ms path that caps a single connection at about **6.5 Mbps**, on a gigabit link. Even a 4 MiB window reaches only about 420 Mbps there.

This is the "long fat network" problem, and TCP solved it with the **window scale option** (RFC 7323), negotiated in the SYN packets, which multiplies the window by a power of two. Modern operating systems enable window scaling and **auto-tune** buffer sizes up to a configured maximum (on Linux, `net.ipv4.tcp_rmem` and `tcp_wmem`). Problems appear when something in the path strips the option, when buffer maximums are set too low for long paths, or when an application sets a small socket buffer explicitly (for example `Socket.setReceiveBufferSize`), which can disable auto-tuning for that socket.

The congestion window matters too. A new connection starts with a small congestion window (commonly 10 segments, about 14 KB) and grows it each RTT during **slow start**. On a long path, a short transfer finishes before the window ever grows, so it never comes close to the link's bandwidth. This is another reason reusing warm connections helps, and why a 100 KB response across an ocean takes several RTTs regardless of bandwidth.

The practical uses of BDP are: explaining why a bulk transfer across regions is slow on a fast link (check window sizes in `ss -ti`); sizing socket buffers for replication or backup traffic across long distances; and recognising when parallel connections help (several windows in flight) versus when the fix is a larger window.

## QoS, Token Bucket & Leaky Bucket {#c4-qos-traffic-shaping}

When more traffic arrives than a link or service can handle, something must decide what waits and what is dropped. **Quality of Service (QoS)** is the set of techniques for making that decision deliberately instead of leaving it to whichever packet happens to arrive when the queue is full.

### QoS in networks

On networks, QoS works by **classifying** traffic and giving classes different treatment. IP packets carry a **DSCP** (Differentiated Services Code Point) value in their header; routers that honour it can place voice and video in a priority queue so they are sent first, while bulk backups go in a queue that only gets leftover capacity. This matters most on constrained links — a branch office's uplink, a Wi-Fi network — where latency-sensitive traffic would otherwise sit behind large transfers. Across the public internet, DSCP markings are generally not honoured end to end, so QoS is mostly an enterprise and carrier tool. On a Linux host, the `tc` (traffic control) command configures queueing and shaping on an interface.

Two actions are central:

- **Policing** drops (or re-marks) traffic that exceeds a rate. It is cheap and adds no delay, but drops cause retransmissions and bursty throughput.
- **Shaping** delays excess traffic in a buffer and releases it at the allowed rate. It smooths traffic and avoids drops, at the cost of added latency and memory.

Both are usually implemented with one of two algorithms that also appear in application-level rate limiting ([[c12-token-bucket-leaky]], [[c12-rate-limiting]]).

### Token bucket

A **token bucket** holds up to `capacity` tokens and gains tokens at a fixed `refill rate`. Each request (or packet, or byte) needs a token. If one is available it is spent and the request proceeds; if not, the request is dropped, rejected with HTTP 429, or delayed. Because the bucket can fill up while traffic is idle, a token bucket **allows bursts** up to its capacity, while enforcing the refill rate as the long-term average.

```java title="TokenBucket.java"
public class TokenBucket {
    private final double capacity;
    private final double refillPerSecond;
    private double tokens;
    private long lastMillis;

    TokenBucket(double capacity, double refillPerSecond, long nowMillis) {
        this.capacity = capacity;
        this.refillPerSecond = refillPerSecond;
        this.tokens = capacity;          // start full so an idle client may burst
        this.lastMillis = nowMillis;
    }

    boolean tryAcquire(long nowMillis) {
        double elapsed = (nowMillis - lastMillis) / 1000.0;
        tokens = Math.min(capacity, tokens + elapsed * refillPerSecond);
        lastMillis = nowMillis;
        if (tokens >= 1) {
            tokens -= 1;
            return true;
        }
        return false;
    }

    public static void main(String[] args) {
        // Capacity 3, refill 2 tokens/s: bursts of 3, then 2 requests/s sustained.
        TokenBucket bucket = new TokenBucket(3, 2, 0);
        long[] arrivals = {0, 0, 0, 0, 0, 250, 500, 1000, 1000, 1000,
                           3000, 3000, 3000, 3000};
        StringBuilder line = new StringBuilder();
        for (long t : arrivals) {
            line.append("t=").append(t).append(bucket.tryAcquire(t) ? " ok" : " DROP");
            line.append('\n');
        }
        System.out.print(line);
    }
}
```

```output
t=0 ok
t=0 ok
t=0 ok
t=0 DROP
t=0 DROP
t=250 DROP
t=500 ok
t=1000 ok
t=1000 DROP
t=1000 DROP
t=3000 ok
t=3000 ok
t=3000 ok
t=3000 DROP
```

Trace it. The bucket starts full with 3 tokens, so the first three requests at `t=0` pass and the next two are dropped. Refill is computed lazily from elapsed time rather than with a background timer, which is why the code is cheap. At `t=250` only 0.5 tokens have accumulated — not enough. At `t=500` the bucket reaches exactly 1 token and one request passes. At `t=1000` another token has arrived: one passes, two drop. Between 1 s and 3 s the bucket would gain 4 tokens but is capped at 3, so the burst at `t=3000` gets exactly three through. Time is passed in as a parameter so the example is deterministic; real code reads `System.nanoTime()`.

### Leaky bucket

A **leaky bucket** is a queue that drains at a constant rate. Arrivals are added to the bucket; if it is full, they are dropped. The output leaves at a steady pace regardless of how bursty the input was. Where a token bucket says "you may burst up to N, averaging R", a leaky bucket says "output is exactly R; bursts wait in line or are dropped".

| | Token bucket | Leaky bucket (as a queue) |
|---|---|---|
| Bursts | Allowed up to capacity | Absorbed into the queue, released smoothly |
| Output rate | Average R, short bursts faster | Constant R |
| Added latency | None for conforming traffic | Queueing delay for bursts |
| Typical use | API rate limits, policing | Traffic shaping, smoothing output to a slow consumer |

Most API rate limiters use token buckets because users expect a short burst — loading a page that fires ten requests — to succeed. Shapers in front of a link or a fragile downstream service lean towards leaky-bucket behaviour because a steady rate is what the downstream can handle.

## DNS, Connect, TLS, TTFB & Download Timing {#c4-connection-budget}

When a request is slow, the first job is to find out *which phase* is slow. A single HTTP request breaks into five phases, each pointing at a different cause:

| Phase | What happens | Slow because… |
|---|---|---|
| **DNS** | Resolve the host name | Resolver slow or far away, cache miss, search-domain retries |
| **Connect** | TCP handshake | High RTT, lost SYNs (1 s retries), overloaded accept queue |
| **TLS** | TLS handshake | High RTT, TLS 1.2 (two RTTs), large certificate chains, slow OCSP or key operations |
| **TTFB** (time to first byte) | Request sent, waiting for the response to start | Server processing, slow database, upstream calls, cold caches |
| **Download** | Receiving the body | Large body, low bandwidth, small windows on a long path, slow start |

`curl` reports these as **cumulative** timestamps measured from the start of the transfer:

```bash
curl -sS -o /dev/null https://api.example.com/orders/42 -w '
dns:     %{time_namelookup}
connect: %{time_connect}
tls:     %{time_appconnect}
ttfb:    %{time_starttransfer}
total:   %{time_total}
'
```

`-o /dev/null` discards the body, `-sS` hides the progress bar but keeps errors, and `-w` prints the variables after the transfer. Because each value includes everything before it, you subtract neighbours to get the duration of each phase. With representative values (not measured from a real host):

```js title="phases.js"
// curl's -w timers are cumulative: each one is "seconds since the transfer started".
const curl = {
  time_namelookup: 0.012,
  time_connect: 0.052,
  time_appconnect: 0.135,
  time_starttransfer: 0.398,
  time_total: 0.441,
};

const phases = [
  ["DNS lookup", 0, curl.time_namelookup],
  ["TCP connect", curl.time_namelookup, curl.time_connect],
  ["TLS handshake", curl.time_connect, curl.time_appconnect],
  ["Server think + first byte", curl.time_appconnect, curl.time_starttransfer],
  ["Download body", curl.time_starttransfer, curl.time_total],
];

for (const [name, start, end] of phases) {
  const ms = Math.round((end - start) * 1000);
  const share = Math.round(((end - start) / curl.time_total) * 100);
  console.log(`${name.padEnd(26)} ${String(ms).padStart(4)} ms  ${String(share).padStart(3)}%`);
}
```

```output
DNS lookup                   12 ms    3%
TCP connect                  40 ms    9%
TLS handshake                83 ms   19%
Server think + first byte   263 ms   60%
Download body                43 ms   10%
```

(The percentages are rounded individually, so they sum to 101.) Interpret it with RTT in mind. The TCP connect took 40 ms, which is one RTT, so the RTT is about 40 ms. TLS took 83 ms, about two RTTs — that suggests TLS 1.2, or TLS 1.3 with a slow server-side step, worth checking with `curl -v`. TTFB minus one RTT for the request itself leaves about 220 ms of server time, which is the dominant cost: look at the application, not the network. If instead connect had been 1,040 ms, the extra second would be a lost SYN and its 1-second retransmission ([[c4-packet-loss-retransmission]]).

Run the command twice in one curl invocation (pass the URL twice) and the second request reuses the connection, so its DNS, connect and TLS figures are close to zero. That comparison is a quick way to show a team how much connection reuse is worth.

The same breakdown exists elsewhere. Browsers expose it through the **Resource Timing API** (`domainLookupStart`/`End`, `connectStart`/`End`, `secureConnectionStart`, `requestStart`, `responseStart`, `responseEnd`) and in the developer tools' network timing view; a server can add its own breakdown with the `Server-Timing` response header. In a Java service, client libraries and tracing tools record similar spans for outgoing calls. Watch the **p99 of each phase** in production, not the average: a connect phase whose p99 jumps from 2 ms to 1 s is a loss problem, while a TTFB p99 rising alone is an application problem.

## In real systems

These ideas shape architecture. CDNs and multi-region deployments exist mainly to cut RTT. Connection pools in Java HTTP clients and database drivers exist to avoid paying handshake round trips per request ([[c4-httpclient-pooling]]). Service-mesh and client libraries (Resilience4j in Spring, for example) package timeouts, retries with jittered backoff, retry budgets and circuit breakers so each team does not reinvent them. API gateways enforce token-bucket rate limits per client. Cross-region replication and backup jobs tune socket buffers to the bandwidth–delay product. And observability dashboards track p50, p99 and p99.9 per dependency, because the tail is where users feel performance.

## Trade-offs and alternatives

Shorter timeouts protect your threads but cut off legitimate slow responses; longer ones do the reverse — derive them from measured percentiles and the caller's budget. Retries raise success rates for transient faults but add load exactly when a dependency is weakest, so cap them. Hedged requests trim the tail at the cost of extra load and are only for idempotent reads. Larger TCP buffers improve throughput on long paths but use memory per connection. Token buckets favour responsiveness to bursts; leaky buckets favour a steady downstream. Parallel calls reduce latency but increase fan-out and therefore exposure to the tail.

## Common mistakes

- **Optimising server code when the time is in round trips.** Measure phases first; a 300 ms TLS-plus-connect cost will not move with a faster query.
- **Reporting average latency.** Averages hide the tail. Use percentiles.
- **No timeout, or one huge default.** A hung dependency then exhausts thread pools. Set connect and read timeouts explicitly.
- **Retrying non-idempotent operations.** A retried payment can charge twice. Retry only idempotent calls or use idempotency keys.
- **Retries at every layer.** Attempts multiply. Retry at one layer with a budget.
- **Backoff without jitter.** Synchronised clients retry in waves. Randomise delays.
- **Assuming more bandwidth fixes a slow long-distance transfer.** If the window is below the BDP, throughput is window / RTT. Check window scaling and buffer sizes.

## Interview perspective

**"A request from Europe to our US API takes 600 ms but the server takes 50 ms. Why?"** Count round trips: DNS, TCP, TLS (one or two), request — four or five RTTs at about 90 ms is 360–450 ms, plus server time and slow start for the body. Fixes: connection reuse, TLS 1.3 or resumption, HTTP/3, a CDN or regional deployment.

**"How would you design retries for a client library?"** Retry only idempotent operations and retryable errors; exponential backoff with full jitter and a cap; respect `Retry-After`; bound by an overall deadline; a retry budget; a circuit breaker for persistent failure. Mention retry amplification across layers.

**"What is the bandwidth–delay product and why does it matter?"** Bandwidth × RTT is the data that must be in flight to fill the link; throughput is capped at window / RTT; window scaling exists because the original 64 KB maximum is far below the BDP of modern long paths.

**"Token bucket versus leaky bucket?"** Token bucket permits bursts up to capacity at an average rate; leaky bucket outputs a constant rate, queueing or dropping bursts.

## Practice

1. Estimate the minimum time for a first HTTPS request (TLS 1.3, cold DNS) from Mumbai to a server in Frankfurt (about 6,600 km) with 30 ms of server time. Then estimate it on a reused connection.
2. A service calls 20 backends in parallel; each has a p99 of 200 ms and a p50 of 20 ms. Roughly what fraction of requests take at least 200 ms? What would you change?
3. Extend `backoff.js` to stop retrying when a total deadline of 3 seconds would be exceeded.
4. Compute the window needed for 500 Mbps between two regions 120 ms apart. What throughput would a 1 MiB window give?
5. Modify `TokenBucket` to return how long a rejected caller should wait before a token is available, suitable for a `Retry-After` header.
6. Run the `curl -w` command against a site twice in one invocation and explain the difference between the two timings.

```quiz
Q: A first HTTPS request uses TLS 1.3 and needs a DNS lookup. RTT is 100 ms and the server takes 10 ms. Roughly how long until the first byte of the response?
- [ ] About 110 ms
- [ ] About 210 ms
- [x] About 410 ms
- [ ] About 1 second
> DNS, TCP and TLS 1.3 each cost about one RTT, and the request itself costs another: four RTTs, 400 ms, plus 10 ms of server time. 110 ms would be the cost on an already-open connection, which is why reuse matters so much.
```

```quiz
Q: Why does a small packet-loss rate hurt p99 latency much more than median latency?
- [ ] Lost packets make the server process requests more slowly
- [x] Most requests see no loss, but those that do may wait for a retransmission timeout of hundreds of milliseconds or more
- [ ] TCP stops sending entirely until the connection is reopened
- [ ] Loss only affects UDP, which is used for slow requests
> Loss is rare per packet, so the median is unaffected, but recovery is slow — especially via RTO, which has a 200 ms floor on Linux and starts at 1 s for SYNs. Those few delayed requests form the tail.
```

```quiz
Q: A single TCP connection between regions with 80 ms RTT reaches only about 6.5 Mbps on a 1 Gbps link. What is the most likely cause?
- [ ] The link has heavy packet loss
- [x] The window is limited to about 64 KB, far below the 10 MB bandwidth–delay product
- [ ] DNS resolution is slow
- [ ] The server's CPU is saturated
> Throughput is capped at window / RTT: 65,535 bytes × 8 / 0.08 s ≈ 6.55 Mbps. That is exactly the no-window-scaling limit, so check whether window scaling is negotiated and whether buffers are set too small.
```

```quiz
Q: Why add jitter to exponential backoff?
- [ ] To make each retry wait longer than the previous one
- [ ] To guarantee the retry succeeds
- [x] To spread out retries from many clients that failed at the same moment, avoiding synchronised retry spikes
- [ ] To reduce the total number of retries
> Exponential backoff alone already increases waits. Without randomness, clients that failed together retry together, creating a thundering herd. Jitter spreads them across the window; it does not change the attempt count or guarantee success.
```

```quiz
Q: A rate limiter must let a client fire a burst of 10 requests when loading a page, while holding it to 5 requests per second on average. Which algorithm fits best?
- [x] A token bucket with capacity 10 and refill rate 5 per second
- [ ] A leaky bucket draining at 5 per second with no queue
- [ ] A fixed 200 ms delay between requests
- [ ] A leaky bucket draining at 10 per second
> A token bucket accumulates up to its capacity while idle, so a burst of 10 passes, and the refill rate sets the long-term average. A leaky bucket enforces a constant output rate and would queue or drop the burst.
```

## Quick revision {#quick-revision}

- **RTT floor:** fibre ≈ 5 µs/km one way ≈ 1 ms RTT per 100 km; real paths 1.5–2× that. Only moving closer (CDN, region) lowers it.
- **Latency budget:** count round trips × RTT. First HTTPS request ≈ DNS 1 + TCP 1 + TLS 1.3 1 (1.2: 2) + request 1 = 4 RTT + server time. Reused connection ≈ 1 RTT. Sequential calls add; parallelise, batch, cache.
- **Loss:** fast retransmit (3 dup ACKs / SACK) ≈ 1 RTT; RTO floor 200 ms on Linux, doubles; SYN starts at 1 s. Loss shrinks cwnd; Mathis: throughput ∝ MSS / (RTT·√p). TCP head-of-line blocking stalls HTTP/2 streams; QUIC avoids it.
- **Tail latency:** P(slow) with fan-out N = 1 − 0.99^N (63% at 100). Fight with less saturation, connection reuse, hedged idempotent requests; watch p99/p99.9.
- **Timeouts:** connect (short, ~RTT-based) vs read (covers server p99.9) vs overall deadline; shrink down the call chain; propagate deadlines.
- **Retries:** only idempotent + retryable + time left; one layer; cap and retry budget; exponential backoff with full jitter `random(0, min(cap, base·2^n))`; honour `Retry-After`; circuit breaker for persistent failure.
- **BDP:** bandwidth × RTT / 8 bytes; throughput ≤ min(rwnd, cwnd) / RTT. 1 Gbps × 80 ms = 10 MB; 64 KB window caps at ~6.5 Mbps there. Window scaling (RFC 7323), buffer auto-tuning; slow start limits short transfers.
- **QoS:** classify (DSCP), prioritise; policing drops, shaping delays. Token bucket: capacity + refill, allows bursts. Leaky bucket: constant drain, smooths output.
- **Phases:** DNS, connect, TLS, TTFB, download. curl `-w` timers are cumulative — subtract. Connect ≈ 1 RTT; +1 s means a lost SYN. Browser Resource Timing API; `Server-Timing` header.

## Key takeaways {#key-takeaways}

- Latency is mostly round trips times RTT, and distance puts a hard floor under RTT; removing round trips beats speeding up servers for remote users.
- Packet loss is cheap to recover from quickly and very expensive when it falls back to timeouts, which is why small loss rates create long tails.
- Fan-out turns a backend's rare slow case into a common one for the caller, so measure and design for percentiles.
- Timeouts are mandatory; retries must be limited to idempotent, retryable failures, done at one layer, with jittered backoff and a budget.
- On long, fast paths, throughput is limited by window / RTT; the bandwidth–delay product tells you how big the window must be.
- Token buckets allow bursts around an average rate; leaky buckets enforce a steady rate.
- When something is slow, split it into DNS, connect, TLS, TTFB and download before deciding where to look.
