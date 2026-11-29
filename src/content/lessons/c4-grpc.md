---
summary: gRPC is a contract-first RPC framework that sends Protocol Buffers messages over HTTP/2 streams, used mostly for calls between backend services. You will learn how protobuf encodes data and evolves safely, how the four call types map onto HTTP/2, and how deadlines, cancellation and status codes keep a chain of services from wasting work.
difficulty: advanced
minutes: 70
objectives:
  - Explain how a gRPC call maps onto an HTTP/2 stream, including the path, length-prefixed messages and trailers
  - Encode a small protobuf message by hand and explain tags, wire types and varints
  - Apply the rules for evolving a .proto schema without breaking old clients or servers
  - Choose between unary, server-streaming, client-streaming and bidirectional calls and handle flow control
  - Propagate deadlines and cancellation across services and map failures to the right status codes
---

## Introduction

Inside a modern backend, one user request often fans out into many service-to-service calls: the checkout service asks inventory, pricing, fraud and payments, each of which may call others. Those internal calls happen millions of times a minute, between teams writing in different languages, and they need three things that a public JSON API does not prioritise: a strict, shared contract so a change in one team does not silently break another; low per-call overhead; and the ability to stream data in both directions.

**gRPC** is an open-source Remote Procedure Call framework, originally developed at Google and now a Cloud Native Computing Foundation project, built for exactly that. You describe services and messages in a `.proto` file. A compiler generates typed client stubs and server base classes in Java, Go, Python, C++, Kotlin and many other languages. At runtime, each call is an HTTP/2 stream carrying binary **Protocol Buffers** (protobuf) messages. The client code looks like a local method call — `stub.getUser(request)` — while the framework handles serialisation, connection management, streaming, deadlines and error codes.

This lesson builds the picture from the bottom up: what goes on the wire, how protobuf encodes and evolves data, the four kinds of call, and the deadline and status-code machinery that makes gRPC dependable in a large system. It assumes the HTTP/2 lesson; REST and the RPC-versus-REST comparison are in [[c4-rest]].

## Before you start

- [[c4-http2]] — streams, frames, multiplexing and flow control; every gRPC call is an HTTP/2 stream.
- [[c4-rpc]] — what RPC means and how it differs from REST.
- [[c4-json]] — the text format protobuf is usually compared with.
- [[c12-timeouts]] — why calls need time limits; gRPC deadlines are a specific design of that idea.

## The intuition

Imagine two departments in a large company that exchange forms. With REST and JSON, each form is a free-text letter: readable, flexible, but every recipient must parse the prose, and nobody notices when a sender renames a field until something breaks. gRPC replaces letters with a numbered, pre-printed form that both departments agreed on in advance. Box 1 is the customer id, box 2 the name, box 3 the active flag. Because the form is agreed, the sender only needs to write "box 1: 300, box 2: Ada" — not the field names — which is short and fast to read. Adding a new box 7 later is harmless: old readers ignore boxes they do not know. Reusing box 2 for something else would be a disaster, because old readers would put the new value in the old meaning.

gRPC also puts a time limit on each form: "need the answer by 10:00:02". Every department that forwards the request passes the same deadline along, so when the time runs out, everyone stops working on it at once instead of finishing work nobody will read.

The analogy ends at streams. A gRPC call can also be an open conversation, where either side keeps sending forms for as long as the call lasts.

## How a call travels over HTTP/2

A gRPC call is an ordinary HTTP/2 request with a strict format, defined in the gRPC-over-HTTP2 protocol document. Seeing it removes most of the mystery.

```http title="A unary call, shown as HTTP/2 header and data frames"
HEADERS (stream 1)
  :method: POST
  :scheme: http
  :path: /users.v1.UserService/GetUser
  :authority: users.internal:50051
  content-type: application/grpc
  te: trailers
  grpc-timeout: 2S
  authorization: Bearer eyJ...

DATA (stream 1)
  00 00 00 00 05  0a 03 34 32 ...     <- 1-byte compressed flag, 4-byte length, protobuf bytes

HEADERS (stream 1)                    <- response headers
  :status: 200
  content-type: application/grpc

DATA (stream 1)
  00 00 00 00 0a  08 ac 02 12 03 ...

HEADERS (stream 1, END_STREAM)        <- trailers carry the real result
  grpc-status: 0
```

Every call is a `POST` whose `:path` is `/<package>.<Service>/<Method>`, which is how servers and proxies route it. Each message is **length-prefixed**: one byte saying whether it is compressed, four bytes of big-endian length, then the protobuf bytes. That framing is what lets a single HTTP/2 stream carry any number of messages in each direction, the basis of streaming. The `grpc-timeout` header carries the deadline as a remaining duration (`2S` is two seconds; `m` is milliseconds).

The most surprising detail is that the outcome is in the **trailers**, a final header block sent after the body, not in the HTTP status. The HTTP status is `200` even when the call fails; `grpc-status` (and optionally `grpc-message` and binary error details) says what really happened. This is necessary for streaming: a server may send a thousand messages successfully and then fail, and only a header sent *after* the data can report that. It is also why gRPC needs end-to-end HTTP/2 with trailer support, and why browsers, whose `fetch` API does not expose trailers, cannot speak native gRPC (see "In real systems").

Because many calls share one long-lived HTTP/2 connection, a Java client creates one `ManagedChannel` per target service and reuses it for the life of the application. Creating a channel per request throws away the connection, TLS handshake and HTTP/2 warm-up every time.

## Protocol Buffers & Schema Evolution {#c4-protobuf}

**Protocol Buffers** (protobuf) is Google's language-neutral format for defining structured data and serialising it to a compact binary form. You define message types in a `.proto` file; the `protoc` compiler generates classes with builders, getters and serialisation code. gRPC uses protobuf as its interface definition language (to declare services) and, by default, as its wire format (to encode messages). Understanding the encoding explains both why protobuf is small and why its evolution rules are what they are.

### A schema

```proto title="users/v1/user.proto"
syntax = "proto3";

package users.v1;
option java_package = "com.example.users.v1";
option java_multiple_files = true;

message User {
  int64 id = 1;
  string name = 2;
  bool active = 3;
  repeated string roles = 4;
  optional string nickname = 5;   // explicit presence: has_nickname() exists
  Status status = 6;
}

enum Status {
  STATUS_UNSPECIFIED = 0;         // proto3 enums must start with a zero value
  STATUS_ACTIVE = 1;
  STATUS_SUSPENDED = 2;
}

message GetUserRequest { int64 id = 1; }

service UserService {
  rpc GetUser(GetUserRequest) returns (User);
}
```

The numbers after `=` are **field numbers**, and they — not the names — are what goes on the wire. `repeated` declares a list. `optional` (re-allowed in proto3 from protobuf 3.15) gives a scalar field **explicit presence**, so the reader can tell "nickname is empty string" from "nickname was never set". Without it, a proto3 scalar set to its default value (`0`, `""`, `false`) is simply not written and reads back as the default. The zero-valued enum entry exists because an unset enum field reads as `0`, and you want that to mean "unspecified", not a real state. Newer protobuf releases replace the `syntax` line with **editions** (`edition = "2023";`), which express the same choices as per-file and per-field features; the wire format is unchanged.

### The wire format, by hand

Each field on the wire is a **tag** followed by a value. The tag packs the field number and a **wire type** as `(field_number << 3) | wire_type`. The main wire types are `0` VARINT (integers, booleans, enums), `1` I64 (fixed 8 bytes, `double`), `2` LEN (length-delimited: strings, bytes, nested messages, packed repeated fields) and `5` I32 (fixed 4 bytes, `float`). Integers use **varint** encoding: seven bits per byte, low bits first, with the top bit of each byte set when more bytes follow. Small numbers therefore take one byte.

This program encodes `User{id: 300, name: "Ada", active: true}` exactly as protobuf does:

```java title="ProtoEncode.java"
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public class ProtoEncode {
    // message User { int64 id = 1; string name = 2; bool active = 3; }
    static void varint(ByteArrayOutputStream out, long value) {
        while ((value & ~0x7FL) != 0) {
            out.write((int) ((value & 0x7F) | 0x80)); // low 7 bits, "more bytes follow"
            value >>>= 7;
        }
        out.write((int) value);
    }

    static void tag(ByteArrayOutputStream out, int fieldNumber, int wireType) {
        varint(out, ((long) fieldNumber << 3) | wireType);
    }

    public static void main(String[] args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        tag(out, 1, 0);                 // field 1, wire type 0 (VARINT)
        varint(out, 300);
        byte[] name = "Ada".getBytes(StandardCharsets.UTF_8);
        tag(out, 2, 2);                 // field 2, wire type 2 (LEN)
        varint(out, name.length);
        out.writeBytes(name);
        tag(out, 3, 0);                 // field 3, VARINT
        varint(out, 1);                 // true

        StringBuilder hex = new StringBuilder();
        for (byte b : out.toByteArray()) hex.append(String.format("%02x ", b));
        System.out.println(hex.toString().trim());
        System.out.println(out.size() + " bytes");
        String json = "{\"id\":300,\"name\":\"Ada\",\"active\":true}";
        System.out.println(json.length() + " bytes as JSON: " + json);
    }
}
```

```output
08 ac 02 12 03 41 64 61 18 01
10 bytes
37 bytes as JSON: {"id":300,"name":"Ada","active":true}
```

Read the bytes left to right. `08` is the tag for field 1, wire type 0 (`1 << 3 | 0`). `ac 02` is 300 as a varint: 300 is binary `1 0010 1100`; the low seven bits `010 1100` with the continuation bit set give `0xac`, and the remaining `10` gives `0x02`. `12` is field 2, wire type 2 (`2 << 3 | 2 = 18 = 0x12`), followed by length `03` and the UTF-8 bytes of "Ada". `18 01` is field 3 with value 1. Ten bytes instead of thirty-seven, and the receiver never compares field-name strings.

Three practical consequences follow. Field numbers 1–15 fit in a one-byte tag, so give them to the most frequent fields. `int32` and `int64` encode negative numbers as ten-byte varints; use `sint32`/`sint64` (zigzag encoding) for fields that are often negative. And the bytes are not self-describing: without the schema you can see field numbers and wire types but not names or exact types, which makes debugging harder than JSON. Tools such as `grpcurl`, combined with server reflection or the `.proto` files, restore readability.

### Evolution rules

Because readers identify fields by number and skip numbers they do not recognise, protobuf supports **forward and backward compatibility**: an old reader can read data from a new writer, and a new reader can read data from an old writer. Since protobuf 3.5, proto3 parsers also *preserve* unknown fields when re-serialising, so a middle service on an old schema does not drop data it passes through. The rules that keep this working:

| Change | Safe? | Why |
|---|---|---|
| Add a new field with a new number | Yes | Old readers skip it; new readers see the default when it is absent |
| Remove a field and `reserved` its number and name | Yes | Reservation stops anyone reusing the number later |
| Rename a field | Wire-safe, but breaks JSON mapping and source code | Binary uses numbers; the JSON form and generated getters use names |
| Reuse an old field number for a new field | **No** | Old data and old writers fill the new field with values of the old meaning |
| Change a field's type | Usually no | Some pairs are compatible (`int32`/`int64`/`uint32`/`bool` share VARINT, with truncation risk); most are not |
| Change a field number | **No** | Equivalent to deleting one field and adding another |
| Add an enum value | Yes, with care | Old proto3 readers keep the unknown numeric value; code must handle unrecognised values |
| Make a field `required` (proto2) | **No** | Old messages without it fail to parse; proto3 removed `required` for this reason |

```proto title="Removing a field safely"
message User {
  reserved 4;
  reserved "roles";
  int64 id = 1;
  string name = 2;
  bool active = 3;
  repeated Role role_grants = 7;   // replacement under a new number
}
```

Reusing a number is the classic production disaster. Suppose field 4 used to be `string email`, is deleted, and later becomes `string phone = 4`. Clients still running the old build keep sending emails in field 4, and the new server stores them as phone numbers, with no error anywhere. Teams prevent this mechanically: tools such as `buf breaking` compare a changed `.proto` against the last released version in CI and fail the build on incompatible changes. Package names that include a major version (`users.v1`) give a clean path for truly breaking redesigns: publish `users.v2` alongside `v1` and migrate callers.

## Unary, Client, Server & Bidirectional Streaming {#c4-grpc-streaming}

gRPC supports four **call types**, which differ only in whether each direction carries one message or a stream of messages. All four use one HTTP/2 stream per call; "streaming" means several length-prefixed messages on that stream, delivered in order, before the trailers close it.

```proto title="Four call types in one service"
service Telemetry {
  rpc GetDevice(GetDeviceRequest) returns (Device);                       // unary
  rpc WatchAlerts(WatchRequest) returns (stream Alert);                   // server streaming
  rpc UploadReadings(stream Reading) returns (UploadSummary);             // client streaming
  rpc Control(stream ControlMessage) returns (stream ControlMessage);     // bidirectional
}
```

| Type | Request | Response | Typical use |
|---|---|---|---|
| Unary | one | one | Ordinary request/response: get a user, place an order |
| Server streaming | one | many | Large result sets sent incrementally, subscriptions, progress updates |
| Client streaming | many | one | Uploads, batched metrics or log ingestion with one summary at the end |
| Bidirectional | many | many | Chat, live control channels, interactive sessions; the two directions are independent |

### What the Java code looks like

The following fragments assume classes generated by `protoc` with the grpc-java plugin from the service above; they show shape, not a standalone program. A server implements the generated base class and talks through a `StreamObserver`:

```java title="TelemetryService.java (grpc-java fragment)"
class TelemetryService extends TelemetryGrpc.TelemetryImplBase {
    @Override
    public void getDevice(GetDeviceRequest req, StreamObserver<Device> out) {
        out.onNext(devices.find(req.getId()));   // exactly one message
        out.onCompleted();                       // sends trailers with grpc-status 0
    }

    @Override
    public void watchAlerts(WatchRequest req, StreamObserver<Alert> out) {
        for (Alert a : alerts.recent(req.getDeviceId())) {
            out.onNext(a);                       // many messages on the same stream
        }
        out.onCompleted();
    }

    @Override
    public StreamObserver<Reading> uploadReadings(StreamObserver<UploadSummary> out) {
        return new StreamObserver<>() {          // the client pushes readings into this
            long count;
            public void onNext(Reading r) { store.save(r); count++; }
            public void onError(Throwable t) { /* client cancelled or failed */ }
            public void onCompleted() {
                out.onNext(UploadSummary.newBuilder().setCount(count).build());
                out.onCompleted();
            }
        };
    }
}
```

For a unary call the server sends one `onNext` and then `onCompleted`. A server-streaming method calls `onNext` repeatedly. A client-streaming method *returns* an observer that receives the client's messages, and answers once the client signals completion. On the client side, grpc-java offers a **blocking stub** (unary calls look like plain method calls; server streams appear as an `Iterator`), an **async stub** (callbacks through `StreamObserver`, required for client and bidirectional streaming) and a **future stub** (unary calls return a `ListenableFuture`). With Java 21 virtual threads, blocking stubs become attractive again for many workloads, because a blocked virtual thread does not hold an OS thread ([[c3-virtual-threads]]).

### Flow control and backpressure

Streaming introduces a question unary calls never ask: what if the sender produces messages faster than the receiver can handle them? HTTP/2 flow control ([[c4-http2-flow-control]]) bounds how many bytes may be in flight per stream, so a slow receiver eventually stops the sender's bytes. But in grpc-java, calling `onNext` faster than the network drains does not block — messages queue in memory, and a server streaming a million rows to a slow client can run out of heap. The fix is to cooperate with flow control: cast the observer to `ServerCallStreamObserver`, register an `onReadyHandler`, and only send while `isReady()` returns true. The same applies on the client side with `ClientCallStreamObserver`. This is **backpressure**: the consumer's speed limits the producer.

### Long-lived streams in practice

Streams that stay open for minutes or hours have operational consequences. Load balancers and proxies may have idle timeouts that silently kill quiet streams, so configure HTTP/2 keepalive pings with intervals the server permits (servers reject clients that ping too often with a `GOAWAY` frame carrying `too_many_pings`). A stream is pinned to one backend for its whole life, so long streams make load uneven after scaling events; servers often set a maximum connection age so clients periodically reconnect and rebalance. And messages within a stream are ordered, but nothing survives a broken connection: if order and delivery matter across reconnects, the application must send resume positions (as with sequence numbers or offsets) itself.

## Deadlines, Cancellation & Status Codes {#c4-grpc-deadlines}

A **deadline** in gRPC is the absolute point in time by which the client needs a call to finish. When it passes, the call fails with the status `DEADLINE_EXCEEDED` on the client, and the server is told the call is cancelled so it can stop working. **Cancellation** is the general mechanism behind this: a client can also cancel explicitly (the user navigated away), and the cancellation travels to the server as an HTTP/2 `RST_STREAM`. **Status codes** are gRPC's fixed vocabulary of outcomes, sent in the `grpc-status` trailer. Together they decide how a system of services behaves when something is slow or broken.

### Why a deadline rather than a timeout

A timeout is relative ("wait at most 2 seconds"); a deadline is absolute ("finish by 10:00:02.000"). The difference matters in a chain. If the gateway gives checkout 300 ms, and checkout gives each downstream call its own fresh 300 ms timeout, a slow chain can run far past the moment the user's request was abandoned, wasting capacity on answers nobody will read. With **deadline propagation**, every hop inherits the caller's remaining time.

```java title="Deadline.java"
public class Deadline {
    record Budget(long deadlineMillis) {
        long remaining(long now) { return Math.max(0, deadlineMillis - now); }
    }

    // Each hop forwards the caller's deadline instead of starting a fresh timeout.
    static String call(String service, Budget budget, long now, long workMillis) {
        long left = budget.remaining(now);
        if (left == 0) return service + ": DEADLINE_EXCEEDED before starting (no work done)";
        if (workMillis > left) {
            return service + ": started with " + left + " ms, needed " + workMillis
                + " ms -> DEADLINE_EXCEEDED, work cancelled";
        }
        return service + ": started with " + left + " ms, finished in " + workMillis + " ms -> OK";
    }

    public static void main(String[] args) {
        long start = 0;
        Budget budget = new Budget(start + 300); // client allows 300 ms end to end
        System.out.println(call("orders", budget, start, 40));
        System.out.println(call("inventory", budget, start + 40, 120));
        System.out.println(call("pricing", budget, start + 160, 200));
        System.out.println(call("audit", budget, start + 310, 5));
    }
}
```

```output
orders: started with 300 ms, finished in 40 ms -> OK
inventory: started with 260 ms, finished in 120 ms -> OK
pricing: started with 140 ms, needed 200 ms -> DEADLINE_EXCEEDED, work cancelled
audit: DEADLINE_EXCEEDED before starting (no work done)
```

This simulation uses a fake clock so the output is deterministic. Each service sees only what is left of the original 300 ms. Pricing would need 200 ms but has 140, so it is cancelled instead of running to completion. Audit is called after the deadline and refuses immediately, doing no work at all. With fresh per-hop timeouts, both would have run in full.

On the wire, gRPC converts the deadline into a remaining duration in the `grpc-timeout` header at each hop, which avoids depending on synchronised clocks between machines. In grpc-java you set it on the stub — `stub.withDeadlineAfter(300, TimeUnit.MILLISECONDS).getUser(req)` — and the server sees it in the current `io.grpc.Context`. Calls the server makes *from within that context* automatically inherit the deadline, which is the propagation shown above. Work that escapes the context (a task handed to a different executor without wrapping it in `Context.current().wrap(...)`) loses the deadline and cancellation, a common source of runaway background work. Long-running server handlers should also check `Context.current().isCancelled()` or register a cancellation listener, because gRPC cannot interrupt arbitrary code; it can only tell you the client has gone.

By default, grpc-java calls have **no deadline at all**: a call to a hung server can wait forever, holding a thread and memory. Always set one ([[c12-deadline-propagation]] and [[c12-timeout-budget]] cover choosing values).

### Status codes

gRPC defines seventeen codes. They are deliberately coarser than HTTP's, and choosing the right one is what lets clients decide whether to retry.

| Code | Name | Meaning | Retry? |
|---|---|---|---|
| 0 | `OK` | Success | — |
| 1 | `CANCELLED` | The caller cancelled | No |
| 2 | `UNKNOWN` | Unknown error, often an uncaught server exception | Rarely |
| 3 | `INVALID_ARGUMENT` | Request is invalid regardless of system state | No |
| 4 | `DEADLINE_EXCEEDED` | Deadline passed; the operation may or may not have completed | Only if idempotent, with a new deadline |
| 5 | `NOT_FOUND` | Entity does not exist | No |
| 6 | `ALREADY_EXISTS` | Entity to create already exists | No |
| 7 | `PERMISSION_DENIED` | Caller is identified but not allowed | No |
| 8 | `RESOURCE_EXHAUSTED` | Quota or rate limit hit, or out of resources | After backoff |
| 9 | `FAILED_PRECONDITION` | System not in the required state (for example, deleting a non-empty folder) | No, fix state first |
| 10 | `ABORTED` | Concurrency conflict, such as a transaction abort | Yes, at a higher level (re-read and retry) |
| 11 | `OUT_OF_RANGE` | Past the valid range, such as reading past end of file | No |
| 12 | `UNIMPLEMENTED` | Method not implemented or not supported | No |
| 13 | `INTERNAL` | Invariant broken; a serious server bug | No |
| 14 | `UNAVAILABLE` | Service temporarily unavailable, connection failed | Yes, with backoff |
| 15 | `DATA_LOSS` | Unrecoverable data loss or corruption | No |
| 16 | `UNAUTHENTICATED` | No valid credentials | After re-authenticating |

`UNAVAILABLE` is the canonical retryable code: the request most likely never reached application logic. `DEADLINE_EXCEEDED` is ambiguous: the server may have finished the work just after the client gave up, so retrying a non-idempotent call can duplicate it. The difference between `FAILED_PRECONDITION`, `ABORTED` and `UNAVAILABLE` is exactly "fix the state", "retry the whole read-modify-write" and "retry this call". In grpc-java a server reports a code with `responseObserver.onError(Status.NOT_FOUND.withDescription("user 42").asRuntimeException())`; richer machine-readable details (field violations, retry info) travel in the `grpc-status-details-bin` trailer using the `google.rpc.Status` message.

Retries themselves can be configured declaratively in a **service config**: a `retryPolicy` lists `retryableStatusCodes` (typically `UNAVAILABLE`), maximum attempts and exponential backoff, and gRPC also supports **hedging** — sending a second copy of an idempotent request if the first is slow. Retries consume the same deadline, so they cannot extend a call past its limit ([[c12-retryable-errors]] covers the general rules).

## How it works internally: one call through grpc-java

1. At startup, the client builds a `ManagedChannel` for `dns:///users.internal:50051`. A name resolver finds the backend addresses, a load-balancing policy (`pick_first` by default, `round_robin` if configured) chooses among them, and HTTP/2 connections are opened, with TLS and ALPN `h2` in production.
2. `stub.withDeadlineAfter(300, MILLISECONDS).getUser(req)` creates a call. Interceptors add metadata such as the auth token and tracing headers.
3. The request is serialised with protobuf, length-prefixed, and sent as `HEADERS` + `DATA` on a new HTTP/2 stream, multiplexed with any other in-flight calls on that connection.
4. On the server (Netty-based by default), the frames are reassembled, the `:path` selects the method, the message is parsed, and a `Context` carrying the deadline is attached. Server interceptors check authentication.
5. The handler runs, possibly calling other services; those calls inherit the deadline.
6. The response message goes back as `DATA`, followed by trailers with `grpc-status: 0`. If the deadline fires first, the client sends `RST_STREAM`, fails locally with `DEADLINE_EXCEEDED`, and the server's context is cancelled.

## In real systems

gRPC is the default for internal service-to-service calls in many organisations, and it underpins infrastructure APIs such as Kubernetes' container runtime interface, etcd and Envoy's control-plane protocol. Typical production concerns are:

**Load balancing.** One HTTP/2 connection carries all of a client's calls, so a layer-4 (TCP) load balancer assigns *connections*, not calls, and a few clients can pin all their traffic to one backend. Use layer-7 proxies that balance per call (Envoy, many service meshes — [[c4-service-mesh]]) or client-side load balancing with a resolver that sees every backend ([[c4-l4-vs-l7-lb]]).

**Security.** `usePlaintext()` belongs only in local development. Production traffic uses TLS, and internal zero-trust setups use mutual TLS so each service proves its identity ([[c4-mtls]]).

**Browsers and public clients.** Browsers cannot read HTTP trailers or control HTTP/2 framing, so they use **gRPC-Web** — a variant protocol that moves the status into the response body — through a proxy such as Envoy, or the Connect protocol, which also works over plain HTTP/1.1 with JSON. For public REST consumers, gateways such as grpc-gateway or Envoy's JSON transcoding expose the same service as JSON over HTTP using annotations in the `.proto` file.

**Limits and observability.** grpc-java rejects inbound messages larger than 4 MiB by default (`maxInboundMessageSize`); large payloads should be streamed in chunks rather than raising the limit indefinitely. Metrics and traces are recorded per method and per status code, usually with OpenTelemetry instrumentation.

## Trade-offs and alternatives

gRPC gives strongly typed contracts with generated code in many languages, compact and fast serialisation, multiplexed connections, first-class streaming and a mature deadline and cancellation model. Its costs are real: binary payloads are hard to inspect with ordinary tools, browsers need a proxy or a variant protocol, every hop must support HTTP/2 and trailers, load balancing needs layer-7 awareness, and the `.proto` toolchain adds build steps.

Choose gRPC for internal, high-volume or latency-sensitive calls between services you control, and for streaming between backends. Choose REST with OpenAPI ([[c4-rest]]) for public APIs, browser clients and situations where human debuggability and HTTP caching matter. Choose GraphQL when many clients need flexible views of a data graph, and asynchronous messaging such as Kafka when the caller does not need an immediate answer.

## Common mistakes

- **No deadline on calls.** grpc-java's default is unlimited; a hung dependency then exhausts threads and memory. Set a deadline on every call and propagate it.
- **Starting fresh timeouts at each hop.** Work continues after the user has given up. Inherit the caller's deadline through the `Context`.
- **Reusing a deleted field number.** Old clients write values with the old meaning into the new field without any error. Mark removed numbers and names `reserved` and run breaking-change checks in CI.
- **A new channel per request.** Each one pays connection, TLS and HTTP/2 setup and defeats multiplexing. Create channels once and share them.
- **Retrying non-idempotent calls on `DEADLINE_EXCEEDED`.** The first attempt may have succeeded. Retry only idempotent methods, or make the method idempotent with a request id.
- **Ignoring backpressure in server streams.** `onNext` queues without blocking; a slow client can cause an out-of-memory error. Use `isReady()` and `onReadyHandler`.
- **Putting everything behind a TCP load balancer.** Long-lived connections leave some backends idle and others overloaded. Balance per call at layer 7.
- **Returning `UNKNOWN` or `INTERNAL` for client errors.** Clients cannot react correctly. Map validation failures to `INVALID_ARGUMENT`, missing entities to `NOT_FOUND`, and so on.

## Interview perspective

**"gRPC versus REST?"** Contrast contract-first binary RPC over HTTP/2 with resource-oriented text over any HTTP version. Strong answers mention who the client is (internal service versus browser or third party), caching, streaming, tooling, and that both can coexist via transcoding.

**"How does gRPC use HTTP/2?"** One stream per call, `POST /package.Service/Method`, length-prefixed messages, status in trailers, multiplexing many calls on one connection, and flow control per stream.

**"How do you evolve a proto safely?"** New fields get new numbers; never reuse or renumber; reserve deleted numbers and names; renames break JSON; enum values need a zero default; enforce with automated breaking-change checks.

**"What happens when a downstream call takes too long?"** Explain deadlines versus timeouts, propagation through the context, `RST_STREAM` cancellation, and why handlers should check cancellation. Follow-up: which status codes are retryable, and why `DEADLINE_EXCEEDED` needs idempotency.

**"Why is one gRPC backend overloaded while others idle?"** Connection-level balancing of long-lived HTTP/2 connections; fix with L7 or client-side balancing and maximum connection age.

## Practice

1. Encode `GetUserRequest{id: 150}` by hand, then change `ProtoEncode.java` to check your answer.
2. A team wants to change `int32 quantity = 3` to `string quantity = 3`. Explain what old readers would do with the new data, and propose a safe migration.
3. Pick the right call type for: uploading a 2 GB video, a stock-price feed, a multiplayer game session, and fetching an invoice. Justify each.
4. Extend `Deadline.java` so each service reserves 10 ms for its own response handling before calling the next one. How does that change which services run?
5. For each of these failures choose a status code and decide whether the client should retry: the requested account does not exist; the database is failing over; an optimistic-lock check failed; the caller's token expired.

## Quick revision {#quick-revision}

- gRPC = contract-first RPC: `.proto` → generated stubs; protobuf messages over HTTP/2.
- Call = HTTP/2 `POST /pkg.Service/Method`, `content-type: application/grpc`, `te: trailers`, `grpc-timeout`; messages are 1-byte flag + 4-byte length + bytes.
- Outcome in trailers (`grpc-status`, `grpc-message`), HTTP status stays `200`; browsers need gRPC-Web or Connect.
- Reuse one `ManagedChannel` per target; many calls multiplex on one connection.
- Protobuf: tag = `(field << 3) | wire_type`; wire types 0 VARINT, 1 I64, 2 LEN, 5 I32; varints 7 bits per byte; fields 1–15 take one tag byte; `sint*` for negatives.
- proto3 defaults are not encoded; `optional` gives explicit presence; enums start at 0; unknown fields preserved since 3.5; editions replace `syntax`.
- Evolution: add new numbers; never reuse or renumber; `reserved` numbers and names; renames break JSON; enforce with `buf breaking`; major versions in package names.
- Four call types: unary, server streaming, client streaming, bidirectional; all one HTTP/2 stream.
- Streaming: respect `isReady()`/`onReadyHandler` for backpressure; keepalive vs idle timeouts; max connection age to rebalance; app-level resume after reconnects.
- Deadline = absolute; propagated as remaining time in `grpc-timeout`; inherited through `io.grpc.Context`; no default deadline in grpc-java; cancellation = `RST_STREAM`.
- 17 status codes; `UNAVAILABLE` retryable; `DEADLINE_EXCEEDED` ambiguous; `ABORTED` retry at higher level; `FAILED_PRECONDITION` fix state.
- Production: L7 or client-side LB, TLS/mTLS, 4 MiB default max inbound message, per-method metrics.

## Key takeaways {#key-takeaways}

- gRPC turns a typed `.proto` contract into generated code and carries each call as an HTTP/2 stream of length-prefixed protobuf messages, with the result in trailers.
- Protobuf is compact because it sends field numbers and varints instead of names and text, and it evolves safely as long as field numbers are never reused or changed.
- The four call types differ only in how many messages flow each way; streaming needs explicit backpressure and care with long-lived connections.
- Deadlines, propagated across every hop, stop a chain of services from doing work nobody will use; always set one.
- Precise status codes tell clients whether to retry, fix their request, or fix system state.
- gRPC suits internal service traffic; REST or transcoding gateways remain the better face for browsers and public consumers.

```quiz
Q: A field `string email = 4;` was deleted from a message last year. A developer adds `string phone = 4;`. What happens when an old client still sends emails?
- [ ] The server rejects the message because the schema changed
- [x] The server parses the email into `phone` without any error, because only the field number identifies the field on the wire
- [ ] The value is ignored because the field names differ
- [ ] Protobuf detects the type mismatch and throws
> Names never travel in the binary format. Both fields are field 4 with wire type LEN, so the email bytes decode as a phone number silently. Reserving 4 and "email" when the field was deleted would have prevented the reuse.
```

```quiz
Q: Why does gRPC report the call's status in HTTP trailers instead of the HTTP status code?
- [ ] HTTP status codes cannot be used with HTTP/2
- [ ] Trailers are compressed, so they are cheaper
- [x] A streaming call may fail after sending many messages, and only a header block sent after the data can report the final outcome
- [ ] Load balancers strip HTTP status codes from gRPC responses
> The HTTP status is sent before any response data, so it cannot describe a failure that happens later in a stream. Trailers come at the end. HTTP/2 supports status codes; the reason is timing, not compression or proxies.
```

```quiz
Q: Service A has 300 ms left when it calls B, which calls C. Which approach stops C from working after the original client has given up?
- [ ] Give B and C each their own 300 ms timeout
- [ ] Remove timeouts from B and C so they always finish
- [x] Propagate A's deadline so B and C receive only the remaining time and are cancelled when it expires
- [ ] Retry C until it succeeds within 300 ms
> Fresh timeouts reset the clock at every hop, so the chain can run long after the client stopped waiting. Propagating the absolute deadline means each hop gets only what is left, and cancellation reaches every level. Removing timeouts or retrying makes the waste worse.
```

```quiz
Q: A unary `CreatePayment` call fails with `DEADLINE_EXCEEDED`. Why is an automatic retry risky?
- [ ] `DEADLINE_EXCEEDED` means the request was malformed
- [x] The server may have completed the payment just after the client gave up, so a retry can charge twice unless the call is idempotent
- [ ] Retries are not supported for unary calls
- [ ] The channel is closed after a deadline error
> A deadline only says the client stopped waiting; it says nothing about whether the server finished. Without an idempotency key the retry may duplicate the payment. `UNAVAILABLE`, by contrast, usually means the request never reached application logic.
```
