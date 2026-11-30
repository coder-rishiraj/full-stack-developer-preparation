---
summary: A timeout puts an upper bound on how long your code waits for another system. You will learn the different kinds of timeout (connect, read, request, deadline), how a single missing timeout can take down a whole service, how to split one user-facing deadline across a chain of calls, and how to pick sensible starting values.
difficulty: intermediate
minutes: 55
objectives:
  - Explain the difference between connect, read/write, whole-request and deadline timeouts, and which failure each one catches
  - Trace how a hung dependency without a timeout exhausts threads and connection pools and turns into an outage
  - Design an end-to-end timeout budget for a multi-hop request and propagate the remaining deadline downstream
  - Configure timeouts in Java clients (Socket, java.net.http.HttpClient, Spring RestClient, JDBC) and cancel abandoned work
  - Choose timeout defaults from measured latency percentiles and align the layers (client, load balancer, server, database)
---

## Introduction

Every time your service calls another system — a database, a payment provider, another microservice, a cache — it hands control to something it does not own. Most of the time the answer comes back in a few milliseconds. Occasionally it never comes back at all: the remote machine has crashed without closing the connection, a firewall is silently dropping packets, a database query is stuck behind a lock, or a garbage-collection pause has frozen the server mid-response.

Without a limit, your code waits for that answer forever. A **timeout** is that limit: a maximum amount of time the caller is willing to wait for an operation, after which it stops waiting, reports a failure and frees whatever it was holding. A timeout does not make the slow system faster. What it does is convert an **unbounded wait** — which you cannot detect, measure or react to — into a **bounded failure** that you can log, retry, route around or show to the user as a clear error.

This sounds like a small configuration detail, and that is exactly why it causes so many outages. Many widely used clients ship with no timeout at all by default: `java.net.HttpURLConnection` and `java.net.Socket` wait indefinitely on reads unless you set a value, and `java.net.http.HttpClient` has no request timeout unless you set one. A single forgotten timeout on one dependency can make every thread in a server pile up behind it, until even requests that never touch that dependency fail. Engineers who have been through one of those incidents treat "every outbound call has a timeout" as a non-negotiable rule.

This lesson covers the kinds of timeout and what each one measures, what actually happens inside a Java server when a call hangs, how to share one deadline across a chain of services, and how to choose numbers. It is the foundation for [[c12-retries]] and [[c12-exponential-backoff]]: a retry is only possible when a timeout has first turned "still waiting" into "failed".

## Before you start

- **Failure modes in distributed systems** — partial failure and why a remote call can be slow rather than cleanly failed. See [[c12-reliability-foundations]] and [[c12-partial-failure]].
- **TCP basics** — that a connection starts with a handshake and then carries a stream of bytes. See [[c4-tcp-handshake]].
- **Thread pools** — a server handles each request on a thread taken from a fixed-size pool. See [[c3-thread-pools]].
- **Latency percentiles** — what p50, p99 and p99.9 mean. See [[c12-latency-percentiles]].

## The intuition

Imagine you phone a shop to ask whether an item is in stock. Two different things can go wrong. The phone might ring and ring with nobody picking up — you have not even started the conversation. Or someone picks up, says "let me check", and puts you on hold — the conversation started, but the answer is not coming. A sensible person has a limit for each: hang up after ten rings, and hang up after five minutes on hold. Those are the **connect timeout** and the **read timeout**.

Now imagine you have only twenty minutes before you leave the house, and you need answers from three shops. That twenty minutes is a **deadline**: it does not belong to any one call, it is the total you can spend. If the first shop keeps you on hold for fifteen minutes, you cannot give the second shop its usual five and the third shop its usual five. You must give the remaining calls whatever is left, and skip a call if nothing is left. That is **deadline propagation** and **timeout budgeting**.

The analogy breaks in one important place. When you hang up on a shop, the shop employee stops checking. When a client times out on a server, the server usually does *not* notice — it keeps doing the work, spending CPU and holding locks for an answer nobody will read. Cancelling that abandoned work is a separate job, covered below.

## Connect vs Read/Write Timeouts {#c12-connect-vs-read-timeout}

A network call has phases, and each phase can stall for different reasons. A **connect timeout** bounds the time to establish the connection: the TCP three-way handshake and, for HTTPS, usually the TLS handshake as well (whether TLS is included depends on the client library). A **read timeout** bounds how long the caller waits for data to arrive on an already-open connection. A **write timeout** bounds how long a send can block when the other side is not draining its receive buffer. Libraries also offer a **request (or call) timeout** that bounds the whole exchange from start to finish.

### What each one catches

The two phases fail for different reasons, so they deserve different values.

A connect stalls when the target is unreachable or overloaded at the network level: the host is down, a security group or firewall silently drops the SYN packet, or the server's accept queue is full. When packets are dropped rather than rejected, the operating system keeps resending the SYN with growing gaps. On a default Linux configuration that takes roughly two minutes before the OS gives up. A healthy connection inside one data centre completes in about a millisecond, and across regions in tens of milliseconds, so a connect timeout of a few hundred milliseconds to a couple of seconds catches real problems without false alarms. If a connect attempt is refused outright (nothing listening on the port), the OS answers immediately and no timeout is needed — you get `ConnectException: Connection refused` at once.

A read stalls when the connection is fine but the server is slow to produce an answer: a slow database query, a lock wait, a GC pause, a downstream call of its own, or a server that has hung completely while keeping the socket open. The right read timeout depends on how long the *operation* legitimately takes, which is why it is usually larger and varies more between endpoints than the connect timeout.

| Timeout | Starts | Ends | Typical cause when it fires |
|---|---|---|---|
| Connect | Call begins | Connection established | Host down, packets dropped, accept queue full |
| Read (socket) | Each blocking read | Any byte arrives | Server slow or hung mid-request |
| Write | Each blocking write | Bytes accepted by the OS | Receiver not reading, network congestion |
| Request / call | Request sent | Full response received | Any of the above, summed |
| Pool acquire | Ask pool for a connection | Connection handed over | All pooled connections busy |

The last row is easy to forget. Clients that pool connections — HikariCP for JDBC, Apache HttpClient, OkHttp — have a separate timeout for *waiting for a free connection from the pool*. HikariCP calls it `connectionTimeout` and defaults it to 30 seconds, which is far longer than most request deadlines. When a database slows down, pool waits are often where requests spend most of their time, so this value needs the same care as the others. See [[c7-connection-pooling]].

### The read timeout is usually per read, not per request

This is the most misunderstood detail. A classic socket read timeout (`SO_TIMEOUT`, set with `Socket.setSoTimeout`) limits **each individual blocking read**, not the whole response. If a server sends one byte every 4 seconds and your read timeout is 5 seconds, no single read ever waits longer than 5 seconds, so the timeout never fires — while the response takes as long as the server likes. The read timeouts in Apache HttpClient (`socketTimeout`/`responseTimeout`), OkHttp (`readTimeout`) and Spring's `SimpleClientHttpRequestFactory.setReadTimeout` behave the same way: they measure inactivity between packets.

That is why you need an **overall bound** as well: OkHttp's `callTimeout`, `HttpRequest.timeout(...)` in `java.net.http`, a `Future` with a time limit, or a deadline you check in code. The per-read timeout catches a dead connection quickly; the overall bound protects your deadline.

### Seeing them in Java

The program below starts a server that accepts connections and then never writes a byte, which is what a hung dependency looks like from the outside. It then calls it twice: with a raw socket and with the JDK's `java.net.http.HttpClient`.

```java title="TimeoutDemo.java"
import java.io.InputStream;
import java.net.*;
import java.net.http.*;
import java.time.Duration;

public class TimeoutDemo {
    public static void main(String[] args) throws Exception {
        // A server that accepts connections but never sends a byte: a "hung" dependency.
        ServerSocket silent = new ServerSocket(0);
        int port = silent.getLocalPort();
        Thread acceptor = new Thread(() -> {
            try {
                while (true) silent.accept(); // accept, then ignore
            } catch (Exception ignored) { }
        });
        acceptor.setDaemon(true);
        acceptor.start();

        // 1. Plain socket: connect succeeds quickly, the read is what hangs.
        try (Socket s = new Socket()) {
            s.connect(new InetSocketAddress("127.0.0.1", port), 1_000); // connect timeout
            s.setSoTimeout(500);                                        // read timeout
            System.out.println("connected: " + s.isConnected());
            InputStream in = s.getInputStream();
            long start = System.nanoTime();
            try {
                in.read();
            } catch (SocketTimeoutException e) {
                long ms = (System.nanoTime() - start) / 1_000_000;
                System.out.println("socket read failed: " + e.getMessage()
                        + " (waited at least 500 ms: " + (ms >= 500) + ")");
            }
        }

        // 2. java.net.http.HttpClient: connectTimeout on the client,
        //    a whole-response timeout on each request.
        HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(1))
                .build();
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/"))
                .timeout(Duration.ofMillis(500))
                .build();
        try {
            client.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (HttpTimeoutException e) {
            System.out.println("http call failed: " + e.getClass().getSimpleName()
                    + ": " + e.getMessage());
        }
        silent.close();
    }
}
```

```output
connected: true
socket read failed: Read timed out (waited at least 500 ms: true)
http call failed: HttpTimeoutException: request timed out
```

Walk through it. The connect step succeeds immediately because the server is listening — the connect timeout of one second was never needed. The hang is in the read, so `setSoTimeout(500)` is what rescues the thread: after half a second without data, `read()` throws `SocketTimeoutException`. Remove that line and the program blocks forever on `in.read()`. In the second half, `connectTimeout` on the builder bounds connection setup, and `HttpRequest.timeout` bounds the wait for the response; when it expires, `send` throws `HttpTimeoutException` (a subclass, `HttpConnectTimeoutException`, signals that the connect phase was the one that expired). If you delete `.timeout(...)`, the `HttpClient` call also waits forever, because neither setting has a default.

In Spring Boot 3 the same two settings appear on the request factory behind `RestClient` or `RestTemplate`:

```java title="HttpClientConfig.java"
@Configuration
class HttpClientConfig {
    @Bean
    RestClient inventoryClient(RestClient.Builder builder) {
        var factory = new SimpleClientHttpRequestFactory();   // Spring Framework 6.1+
        factory.setConnectTimeout(Duration.ofMillis(500));
        factory.setReadTimeout(Duration.ofSeconds(2));        // per-read inactivity
        return builder.baseUrl("http://inventory").requestFactory(factory).build();
    }
}
```

This is a configuration fragment, not a runnable program. Note that it gives the inventory client its *own* values; a different dependency with a different latency profile gets a different client. For the full set of JDK `HttpClient` options see [[c4-httpclient-timeouts]].

## Hanging Calls & Thread/Connection Exhaustion {#c12-hanging-calls}

A **hanging call** is a remote call that neither succeeds nor fails: the caller is blocked waiting, and nothing will ever wake it up unless a timeout does. Hanging calls are worse than errors. An error returns quickly and frees the thread; a hang holds the thread, and often a pooled connection, for as long as the hang lasts. Because servers have a fixed number of both, a dependency that hangs can drain them completely. This is called **resource exhaustion**, and it is the main way one slow component causes a cascading failure.

### How the pile-up happens

A Spring Boot application on embedded Tomcat handles each incoming HTTP request on a thread from a pool whose default maximum is 200 (`server.tomcat.threads.max`). Suppose 5% of requests call a recommendation service, and that service starts accepting connections but never answering. Follow the numbers at 400 requests per second:

- Every second, about 20 requests enter the recommendation call and block.
- Nothing ever leaves that call, so blocked threads accumulate: 20 after one second, 100 after five, 200 after ten.
- At ten seconds all 200 threads are stuck. New requests — including the 95% that never needed recommendations, and the health checks — wait in Tomcat's accept queue and then time out or are refused.

From the outside the whole service is down, although only one non-essential feature failed. If the service also holds a database connection while it calls recommendations (for example, because the call is inside a `@Transactional` method), the database connection pool empties first, and every request that needs the database fails too.

The next program shrinks this to two threads so you can see it happen.

```java title="PoolExhaustion.java"
import java.util.concurrent.*;

public class PoolExhaustion {
    public static void main(String[] args) throws Exception {
        // Two worker threads, like a tiny servlet container.
        ThreadPoolExecutor pool = new ThreadPoolExecutor(
                2, 2, 0, TimeUnit.MILLISECONDS, new LinkedBlockingQueue<>());

        // A dependency that hangs: the call never returns on its own.
        Runnable hangingCall = () -> {
            try { Thread.sleep(Long.MAX_VALUE); } catch (InterruptedException e) { }
        };
        Runnable healthCheck = () -> System.out.println("health check answered");

        pool.submit(hangingCall);
        pool.submit(hangingCall);
        pool.submit(healthCheck);   // unrelated, cheap work
        pool.submit(healthCheck);

        Thread.sleep(200);
        System.out.println("active=" + pool.getActiveCount()
                + " queued=" + pool.getQueue().size()
                + " completed=" + pool.getCompletedTaskCount());

        pool.shutdownNow();         // interrupts the stuck threads
        pool.awaitTermination(1, TimeUnit.SECONDS);
        System.out.println("after shutdownNow: terminated=" + pool.isTerminated());
    }
}
```

```output
active=2 queued=2 completed=0
after shutdownNow: terminated=true
```

The two hanging tasks occupy both threads, so the health checks sit in the queue and "health check answered" is never printed — the trivial work is starved by the stuck work. `shutdownNow()` interrupts the stuck threads and discards queued tasks, which is how the program ends. A production server has no such escape hatch: the only things that free those threads are a timeout on the call, or a restart.

### What timeouts do and do not fix

With a 1-second read timeout on the recommendation call, each blocked thread is released after one second. At 20 calls per second, about 20 threads are tied up at any moment instead of an ever-growing number. The service stays up; recommendations fail and the page renders without them (see [[c12-graceful-degradation]]).

A timeout sets an upper limit on how long a thread can be held. It does not limit **how many** threads can be held. By Little's law, threads in use ≈ arrival rate × time held. If traffic to that dependency is 300 per second and the timeout is 1 second, you still tie up 300 threads — more than the pool has. Two further tools close that gap: **bulkheads**, which cap how many threads or connections a single dependency may use ([[c12-bulkheads]], [[c12-thread-pool-isolation]], [[c12-connection-pool-isolation]]), and **circuit breakers**, which stop calling a dependency that is consistently failing ([[c12-circuit-breakers]]).

> [!NOTE] Virtual threads change the cost, not the problem
> With Java 21 virtual threads ([[c3-virtual-threads]]) a blocked call no longer pins an expensive platform thread, so you can have far more requests waiting. But each waiting request still holds memory, a socket, often a pooled database connection, and the user is still waiting. Virtual threads make the pile-up take longer; they do not remove the need for timeouts.

### Timing out is not the same as cancelling

When the caller gives up, two pieces of work may keep running. On the client side, an asynchronous timeout such as `CompletableFuture.orTimeout(...)` completes the future with a `TimeoutException`, but it does **not** stop the task that was producing the value; the same is true of `Future.get(timeout, unit)`. If that task is blocked on I/O, it keeps its thread until the I/O returns. You need `future.cancel(true)` (which interrupts a thread blocked in an interruptible call) or a client that aborts the underlying request.

On the server side, the remote service usually does not know the client left. It finishes the query, writes the response into a closed socket, and has wasted the work. These are called **orphan requests**. They matter because during an incident, when timeouts fire most, the overloaded server keeps spending its scarce capacity on answers nobody will read. Remedies are to propagate a deadline so the server can stop early (next section), to set server-side limits such as PostgreSQL's `statement_timeout` or JDBC's `Statement.setQueryTimeout`, and — for operations with side effects — to make them idempotent, because a timed-out write may well have succeeded ([[c12-idempotency]]).

## Deadline / Timeout Propagation {#c12-deadline-propagation}

**Deadline propagation** means passing the time a request has left from each service to the services it calls, so that every hop works within the original caller's limit instead of starting a fresh timer of its own. A **deadline** is an absolute point in time ("this request must finish by 10:00:03.250"), while a **timeout** is a duration ("wait at most 2 seconds"). Deadlines compose across hops; independent timeouts do not.

### Why independent timeouts break

Suppose a mobile app waits 3 seconds for the API gateway. The gateway gives the order service 3 seconds. The order service gives the pricing service 3 seconds, and pricing gives its database 3 seconds. Each value looks reasonable in isolation. Now pricing's database slows down. At 3 seconds the mobile app gives up and shows an error. But the gateway, the order service and pricing are all still waiting — each started its own 3-second clock later than the one above it. The database finishes its query, pricing computes a result, order service assembles a response, and all of it is thrown away. Worse, the user taps "retry", and a second copy of the same doomed work starts while the first is still running.

With deadline propagation, the app's limit travels with the request. When the deadline passes, every hop knows the answer is no longer wanted and stops.

### How the deadline travels

There are two encodings. Sending an **absolute deadline** (a timestamp) is simplest but requires the machines' clocks to agree; clock skew of even 100 ms distorts short deadlines. Sending the **remaining duration** avoids clock dependence: each hop converts it into a local deadline on arrival ("now + remaining"), and when it calls downstream, sends "local deadline − now". The cost is that network transit time is not counted, which is usually small and covered by a safety margin.

**gRPC** builds this in. A client sets a deadline on a call, and the library sends it as the `grpc-timeout` header (a remaining duration). In grpc-java the server exposes the incoming deadline on the current `Context`, and outgoing calls made in that context inherit it automatically, so a chain of gRPC services propagates the deadline without extra code; when it expires, the call fails with status `DEADLINE_EXCEEDED` and the context is cancelled. See [[c4-grpc-deadlines]].

**HTTP** has no standard deadline header. Teams pick one — often a custom header holding the remaining milliseconds — and add it with a client interceptor and read it with a server filter. Some proxies have their own: Envoy, for example, can send `x-envoy-expected-rq-timeout-ms` upstream to tell the service how long Envoy will wait.

### Working within the deadline

On each hop, the timeout for a downstream call becomes the smaller of that dependency's own cap and the time remaining, minus a small margin for your own work after the call returns. If nothing is left, do not make the call at all. The program below simulates one request with a 1-second deadline calling four dependencies in sequence. It uses a simulated clock so the output is the same on every run.

```java title="DeadlineDemo.java"
import java.time.Duration;

public class DeadlineDemo {
    // A deadline is an absolute instant; every hop asks "how much is left?"
    record Deadline(long expiresAtMs) {
        static Deadline in(Duration d, long nowMs) { return new Deadline(nowMs + d.toMillis()); }
        long remainingMs(long nowMs) { return Math.max(0, expiresAtMs - nowMs); }
        boolean expired(long nowMs) { return remainingMs(nowMs) == 0; }
    }

    static long clock = 0; // simulated clock so the output is deterministic

    // Each downstream call gets min(its own cap, what is left minus a safety margin).
    static long callTimeout(Deadline d, long perCallCapMs, long marginMs) {
        return Math.min(perCallCapMs, d.remainingMs(clock) - marginMs);
    }

    static void call(String name, Deadline d, long capMs, long takesMs) {
        long timeout = callTimeout(d, capMs, 50);
        if (timeout <= 0) {
            System.out.printf("%-9s skipped: only %d ms left%n", name, d.remainingMs(clock));
            return;
        }
        long spent = Math.min(timeout, takesMs);
        clock += spent;
        String result = takesMs <= timeout ? "ok" : "TIMED OUT";
        System.out.printf("%-9s timeout=%4d ms  took=%4d ms  %-9s left=%4d ms%n",
                name, timeout, spent, result, d.remainingMs(clock));
    }

    public static void main(String[] args) {
        Deadline d = Deadline.in(Duration.ofMillis(1_000), clock);
        call("auth", d, 300, 40);
        call("profile", d, 300, 120);
        call("pricing", d, 500, 900);   // slow dependency
        call("reviews", d, 300, 100);
        System.out.println("expired: " + d.expired(clock));
    }
}
```

```output
auth      timeout= 300 ms  took=  40 ms  ok        left= 960 ms
profile   timeout= 300 ms  took= 120 ms  ok        left= 840 ms
pricing   timeout= 500 ms  took= 500 ms  TIMED OUT left= 340 ms
reviews   timeout= 290 ms  took= 100 ms  ok        left= 240 ms
expired: false
```

Read the `reviews` line carefully. Its own cap is 300 ms, but only 340 ms remain and 50 ms are reserved as margin, so it gets 290 ms — the deadline, not the per-call setting, is now the binding limit. The pricing call shows the per-call cap protecting the budget: without it, the 900 ms pricing call would have consumed almost the entire deadline and reviews would have been skipped. Change pricing's cap to 900 and rerun: reviews prints `skipped`.

### Stopping work when the deadline passes

Propagating the deadline is only useful if services act on it. A server should check the deadline before starting expensive work, pass it to its own downstream calls and database queries (as a query timeout), and abandon in-progress work once it expires. In gRPC, a server can register a cancellation listener on its `Context`; with HTTP, a closed client connection is the only built-in signal, and many frameworks do not surface it to your code. Long loops and batch steps should check `deadline.expired()` between iterations.

## End-to-End Timeout Budgets {#c12-timeout-budget}

An **end-to-end timeout budget** is the plan for how one user-facing time limit is divided among all the steps that serve a request. Deadline propagation enforces a limit at run time; the budget is the design work, done in advance, that makes the per-hop values add up. Without it, teams set each timeout independently and the numbers contradict each other — an inner timeout longer than the outer one is the classic symptom.

### Start from the user and work inward

Begin with the latency the user experience can tolerate, then subtract as you go inward. Here is a worked example for a checkout request:

| Layer | Timeout | Reasoning |
|---|---|---|
| Mobile app | 10 s | Product decision: after that, show an error with a retry button |
| API gateway | 8 s | Leaves 2 s for mobile network transit and the app's own rendering |
| Checkout service total | 7 s | Leaves 1 s for gateway overhead and network |
| Fraud check | 2 s | Measured p99.9 ≈ 900 ms |
| Inventory reservation | 2 s | Measured p99.9 ≈ 600 ms |
| Payment authorisation | 3 s | External provider; measured p99.9 ≈ 2.1 s |

If the checkout service calls fraud, inventory and payment **one after another**, the worst case is 2 + 2 + 3 = 7 s — exactly its total, with no room for its own processing or a single retry. That is a budget telling you something. The options are: run independent calls **in parallel** (fraud and inventory do not depend on each other, so their combined cost becomes max(2, 2) = 2 s instead of 4 s), tighten per-hop values where measurements allow, or drop non-essential calls from the critical path.

```mermaid title="A 7 s checkout budget with fraud and inventory in parallel"
sequenceDiagram
    participant G as Gateway (8 s)
    participant C as Checkout (7 s)
    participant F as Fraud (2 s)
    participant I as Inventory (2 s)
    participant P as Payment (3 s)
    G->>C: POST /checkout, 7 s remaining
    par in parallel
        C->>F: check, up to 2 s
        C->>I: reserve, up to 2 s
    end
    C->>P: authorise, min(3 s, time left)
    P-->>C: approved
    C-->>G: 201 Created
```

### Retries must fit inside the budget

A retry multiplies a hop's worst case. If inventory has a 2 s timeout and two attempts with 200 ms backoff between them, it can take 2 + 0.2 + 2 = 4.2 s. When you add retries, either shrink the per-attempt timeout or cap the total time spent on the dependency, and always stop retrying when the propagated deadline cannot fit another attempt. Retries are covered in [[c12-retries]].

### Outer layers wait longer than inner layers

The rule that makes a budget consistent is: **each caller's timeout must be longer than the total time its callees are allowed**. If the gateway gives up at 5 s while the checkout service is configured to wait 7 s for payment, the gateway returns 504 to the user while checkout carries on and may complete the payment — the user sees a failure for an order that succeeded, and is likely to try again. Inner timeouts that are shorter than outer ones mean the inner layer fails first and can return a meaningful error (or a fallback) to its caller in time.

Connection idle timeouts follow a different rule. When a load balancer keeps connections to your servers open for reuse, the **server's keep-alive idle timeout should be longer than the load balancer's idle timeout**, so that the load balancer, not the server, closes idle connections. If the server closes first, the load balancer may send a new request down a connection the server has just closed and return a 502 to the client. AWS documents exactly this for its Application Load Balancer, whose idle timeout defaults to 60 seconds.

## Choosing Timeout Defaults {#c12-timeout-defaults}

**Choosing timeout defaults** means picking a starting value for every timeout from evidence — measured latency, the user's tolerance and the budget above — instead of copying a round number. A timeout that is too long protects nothing: threads pile up for the whole duration before it fires. A timeout that is too short turns ordinary slow requests into errors, and if those errors are retried, adds load exactly when the system is struggling.

### A practical method

Start from measurements of the dependency under normal load. Look at the high percentiles, not the average: if p99 latency is 180 ms and p99.9 is 400 ms, a timeout of around 500 ms to 1 s lets almost every healthy request finish and fires only on real trouble. Then check that value against the budget from the layer above; if the budget does not allow it, the design needs to change (parallel calls, caching, an asynchronous flow), not the timeout. Finally, add the expected number of attempts and confirm the total still fits.

Connect timeouts can be set tighter and more uniformly than read timeouts, because handshake time depends on the network, not on the work: a few hundred milliseconds inside a data centre, one to three seconds across the internet. Read timeouts should differ by endpoint. A "get user by id" call and a "generate monthly report" call on the same service do not deserve the same value, so give slow endpoints their own client or a per-request override.

### Defaults to distrust

| Component | Default | Why it is dangerous |
|---|---|---|
| `java.net.Socket`, `HttpURLConnection` | Infinite read wait | A hung server blocks the thread forever |
| `java.net.http.HttpClient` | No connect or request timeout | Connect falls back to the OS limit (minutes); reads wait forever |
| HikariCP `connectionTimeout` | 30 s | Requests wait half a minute for a pooled connection |
| PostgreSQL `statement_timeout` | 0 (disabled) | One runaway query holds a connection and locks indefinitely |

Library defaults change between versions, so check the documentation for the version you run. The safest habit is to set every timeout explicitly, in configuration, next to the dependency it applies to, so that a reader can see the whole budget in one place.

### Keep tuning it

Timeouts are not set once. Record, per dependency, the timeout rate and the latency percentiles alongside the configured value; a dashboard where p99.9 creeps up to the timeout line is an early warning. When a timeout fires often under normal load, it is too tight or the dependency has regressed — investigate before raising it. When it never fires but incidents still show threads piling up, it is probably too loose, or a pool-acquire wait or a missing overall request limit is where the time is really going.

## Common mistakes

- **Relying on library defaults.** Many default to infinity. Set connect, read and overall timeouts explicitly on every client.
- **One global value for every dependency.** A 30 s timeout chosen for a slow reporting endpoint also applies to the 5 ms cache lookup, which then holds threads for 30 s when it fails. Configure per dependency, from measurements.
- **Inner timeouts longer than outer ones.** The caller gives up first and the callee keeps working, producing orphan work and misleading errors. Budget from the edge inward.
- **Treating the socket read timeout as a request limit.** It resets on every packet; add an overall call timeout or deadline.
- **Timing out without cancelling.** `orTimeout` and `Future.get(timeout)` stop the waiting, not the work. Cancel the task, abort the request, and set server-side query limits.
- **Forgetting the pool wait.** A 1 s HTTP timeout does not help if the request first waits 30 s for a pooled connection.
- **Assuming a timed-out write failed.** The server may have completed it. Retrying needs idempotency.

## Interview perspective

A common opener is *"What happens if the database becomes slow and the API has no timeouts?"* A strong answer tells the exhaustion story with numbers: request threads block on the query, the connection pool empties, new requests wait for connections or threads, unrelated endpoints and health checks fail, the load balancer marks instances unhealthy, and traffic shifts to the remaining instances, which then fail the same way. Then give the fix in layers: timeouts on the pool acquire and the query, a bulkhead for the dependency, a circuit breaker, and a degraded response.

*"Connect vs read timeout?"* — say what phase each covers, why connect can be tight and read depends on the operation, and add the detail that most read timeouts are per read, so you also need an overall limit. *"How do you set timeouts in a microservice chain?"* — describe the budget from the user inward, outer > inner, parallelising independent calls, and propagating the remaining deadline (gRPC does it natively). A good follow-up to be ready for: *"The client timed out but the server completed the payment — now what?"* The answer combines idempotency keys for the retry, deadline propagation so the server stops early next time, and reconciliation for the cases already affected.

## Practice

1. A service calls three dependencies sequentially with p99.9 latencies of 300 ms, 700 ms and 1.2 s, and its own caller gives it 2 s. Propose per-call timeouts. What has to change if each call may be retried once?
2. Modify `TimeoutDemo` so the silent server sends one byte every 300 ms forever. Show that the socket's 500 ms read timeout never fires, then add an overall limit that does.
3. In `DeadlineDemo`, run fraud and inventory "in parallel" by charging the clock only the larger of their durations. How much budget does that save?
4. Write a Spring `ClientHttpRequestInterceptor` that adds a remaining-milliseconds header computed from a deadline stored in a `ThreadLocal` (or a `ScopedValue` on newer Java versions).

```quiz
Q: A server sends its response one byte every 4 seconds. The client's socket read timeout is 5 seconds and it has no other timeout. What happens?
- [ ] The read timeout fires after 5 seconds
- [x] The read timeout never fires, and the call takes as long as the server keeps trickling
- [ ] The connect timeout fires because the connection is slow
- [ ] The operating system closes the connection after 5 seconds
> A socket read timeout limits each blocking read. Every read receives a byte within 4 seconds, so no single read reaches 5 seconds. The connect phase already finished, so the connect timeout is irrelevant. An overall call timeout or a deadline is needed to bound the total.
```

```quiz
Q: The gateway times out after 5 s, but the order service waits up to 7 s for the payment provider. What is the most likely bad outcome?
- [ ] Nothing, because the order service will return its own error first
- [ ] The payment provider rejects the request
- [x] The user sees a 504 while the order service may still complete the payment
- [ ] The gateway waits for the order service anyway
> The outer layer gives up first, so the user gets an error, but the inner layer continues and can succeed. The user then retries a payment that already went through. Inner timeouts must be shorter than outer ones, and the deadline should be propagated.
```

```quiz
Q: Why is `CompletableFuture.orTimeout(1, SECONDS)` not enough on its own to protect a thread pool from a hanging blocking call?
- [ ] It only works with virtual threads
- [ ] It throws an unchecked exception that kills the pool
- [x] It completes the future exceptionally but does not stop the task, which keeps its thread blocked
- [ ] It resets the socket read timeout to infinity
> `orTimeout` stops the waiting on the future, not the work producing it. The task blocked in I/O still holds its thread (and any connection) until the I/O returns. Use a timeout on the I/O itself, or cancel and abort the request.
```

## Quick revision {#quick-revision}

- Timeout = upper bound on waiting; turns an unbounded hang into a bounded, visible failure.
- Connect timeout: handshake (TCP, often TLS). Tight: hundreds of ms in a data centre, 1–3 s over the internet. Dropped SYNs otherwise wait for the OS limit (about 2 minutes on default Linux).
- Read timeout: per blocking read (inactivity), not total. Add an overall call timeout or deadline.
- Also bound pool acquisition (HikariCP `connectionTimeout` defaults to 30 s) and queries (`statement_timeout`, `setQueryTimeout`).
- `Socket`, `HttpURLConnection` and `java.net.http.HttpClient` have no read/request timeout by default.
- Hanging call holds a thread and connection; threads in use ≈ rate × time held. Timeouts cap time; bulkheads cap count; breakers stop calls.
- Timeout ≠ cancel: `orTimeout` and `Future.get(timeout)` leave the work running; orphan requests waste server capacity.
- Deadline = absolute instant; propagate remaining time per hop; gRPC uses `grpc-timeout` and `DEADLINE_EXCEEDED`; HTTP needs a custom header.
- Per-call timeout = min(own cap, remaining − margin); skip the call if nothing is left.
- Budget from the user inward; outer timeout > sum of inner work; parallelise independent calls; retries must fit.
- Server keep-alive idle timeout > load balancer idle timeout, to avoid 502s on reused connections.
- Choose values from p99/p99.9 latency per dependency and endpoint; monitor timeout rate against latency.

## Key takeaways {#key-takeaways}

- Every outbound call needs explicit connect, read and overall timeouts; defaults are often infinite.
- A hung dependency without a timeout exhausts threads and connections and takes down unrelated features.
- A timeout bounds time held, not how many callers are held, so pair it with bulkheads and circuit breakers.
- Propagate a deadline so every hop works within the user's limit and stops when it passes.
- Plan timeouts as a budget from the edge inward; inner limits must be shorter than outer ones.
- Giving up is not cancelling: cancel the local task and limit server-side work, and make writes idempotent.
- Pick values from measured tail latency per dependency, then keep watching them.
