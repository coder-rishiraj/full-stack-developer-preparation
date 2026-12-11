---
summary: Contract testing checks that two services still agree on the messages they exchange, without starting both of them together. You will learn consumer-driven contracts, how Pact and Spring Cloud Contract implement them, how OpenAPI and AsyncAPI schemas act as contracts, and how teams detect breaking changes before they deploy.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what problem contract tests solve that unit and end-to-end tests do not
  - Trace the consumer-driven contract workflow from consumer test to provider verification and can-i-deploy
  - Compare Pact and Spring Cloud Contract and choose between them
  - Use OpenAPI and AsyncAPI schemas as contracts and explain their limits
  - Classify API changes as breaking or compatible and design a pipeline that catches the breaking ones
---

## Introduction

Imagine two teams. The **order service** calls the **user service** at `GET /users/{id}` and reads `name` and `email` from the JSON it gets back. One day the user team renames `email` to `emailAddress`. Their own tests pass — they updated them. The order team's tests pass too — they mock the user service, and the mock still returns `email`. Both services deploy. In production every order confirmation fails because `email` is now `null`.

Nothing was wrong with either team's tests; what was missing was a test of the **agreement between them**. A full **end-to-end test** that starts both services would have caught it, but end-to-end environments are slow, shared and flaky, and with dozens of services the number of version combinations to test explodes. **Contract testing** catches the same class of bug much earlier and cheaply: the expectations one service has of another are written down as a **contract**, and each side is tested against that contract *separately*, in its own build.

This lesson covers the idea of consumer-driven contracts, the two dominant Java tools (Pact and Spring Cloud Contract), schema-based contracts with OpenAPI and AsyncAPI, and how to detect breaking changes automatically.

## Before you start

- **REST APIs** — resources, status codes and JSON bodies. See [[c4-rest]].
- **Stubs and mocks** — what a test double is and why mocks can drift from reality. See [[c13-stubs-mocks-fakes]].
- **API testing** — testing a service through its HTTP interface. See [[c13-api-testing]].
- **OpenAPI** — machine-readable descriptions of HTTP APIs. See [[c4-openapi]].

## The intuition

A contract test is like the plug and socket standard for electrical appliances. The kettle maker never tests their kettle in your kitchen, and the electrician never tests your wall socket with every kettle. Both test against the *standard* — pin shape, voltage — and that is enough for any kettle to work with any socket. A contract is a small, precise standard for one pair of services: "when I send this request, I need a response with at least these fields of these types".

Where the analogy stops: electrical standards are fixed for decades, while API contracts change every week. So contract testing is as much about *versioning and checking changes* as it is about the tests themselves.

## Where contract tests fit

| Test type | What it proves | What it cannot prove |
|---|---|---|
| Unit test with mocked client | My code handles the response I *assume* | That the real provider sends it |
| Provider's own API tests | The provider behaves as its team intends | That consumers rely on the same thing |
| Contract test | Consumer's expectations and provider's behaviour match | Business workflows across many services; performance |
| End-to-end test | The whole system works together | Cheaply, quickly, or at every version pair |

Contract tests do not replace the others; they replace most of the end-to-end tests whose only real purpose was "do these two services still talk to each other". See [[c13-test-pyramid]].

## Consumer-driven contracts {#c13-consumer-driven-contracts}

**Consumer-driven contracts** are contracts written from the point of view of the service that *calls* an API (the **consumer**) rather than the service that implements it (the **provider**). Each consumer records exactly which requests it makes and which parts of each response it actually uses. The provider then proves, in its own build, that it satisfies every consumer's contract.

### Why the consumer drives

A provider's full API description says what it *offers*. It says nothing about what anyone *uses*. If the user service returns twenty fields and the order service reads two of them, then removing one of the other eighteen is safe *for the order service* — but the provider has no way to know that from its own specification. Consumer-driven contracts give the provider exactly that knowledge: the union of all consumer contracts is the set of behaviour it must not break. Everything else it can change freely.

This also changes the conversation between teams. A provider who wants to remove a field can see, before writing any code, which consumers depend on it.

### The workflow

```mermaid title="Consumer-driven contract workflow"
flowchart LR
  A["Consumer test against mock provider"] -->|"writes contract file"| B["Broker / shared repo"]
  B --> C["Provider verification: replay requests against real provider"]
  C -->|"publish result"| B
  B --> D{"can-i-deploy?"}
  D -->|"yes"| E["Deploy"]
  D -->|"no"| F["Block deploy"]
```

1. **The consumer writes a test** against a mock of the provider. The test declares the interaction — "given user 1 exists, when I `GET /users/1`, I expect 200 with an integer `id` and a string `email`" — and then runs the consumer's real client code against the mock. If the client builds the wrong request or cannot parse the response, the test fails right there.
2. **The test produces a contract file** recording the interactions. It is *generated from a passing test*, so it cannot describe a request the consumer does not really send.
3. **The contract is shared**, usually through a broker (a server that stores contracts by consumer, provider and version).
4. **The provider verifies.** In the provider's build, a verifier fetches every relevant contract, starts the real provider (with its dependencies stubbed or in containers), replays each recorded request and checks each response against the expectations. Before each interaction it sets up the named **provider state** — "user 1 exists" — usually by inserting data.
5. **Results go back to the broker**, which now knows which consumer versions are compatible with which provider versions.
6. **Deploy gates** ask the broker before releasing: "is this version compatible with what is currently in production?"

### Matching, not exact values

A contract that says "`name` equals `Ada`" would break whenever test data changed. Contracts use **matchers**: "`id` is an integer", "`createdAt` matches this ISO-8601 pattern", "`items` is an array with at least one element shaped like this". The response may contain *more* than the contract asks for — extra fields are ignored. This tolerance is deliberate: it is what lets providers add fields without breaking anyone, a principle often called the **tolerant reader** (consumers ignore what they do not understand) paired with providers being careful about what they remove.

### What belongs in a contract

Contracts should capture what would *break the consumer*: paths, methods, required headers, status codes, and the shape and types of fields the consumer reads. They should not capture business rules ("discount is 10% for gold customers") — that is the provider's own functional testing. A contract that asserts business logic becomes brittle and turns the consumer team into the provider's testers.

> [!IMPORTANT] Contracts need both sides to run them
> A consumer contract that no provider build verifies is documentation, not a test. Consumer-driven contracts only work when the provider's CI fails on a broken contract — and when that failure blocks deployment.

## Pact and Spring Cloud Contract {#c13-pact-spring-cloud}

**Pact** and **Spring Cloud Contract** are the two widely used tools for contract testing on the JVM. Pact is a language-neutral, consumer-driven framework with implementations for Java, JavaScript, Go, Python, .NET and more, plus a broker for sharing contracts. Spring Cloud Contract is part of the Spring ecosystem: contracts are written in a Groovy, YAML or Kotlin Domain-Specific Language (DSL), usually in the provider's repository, and the tool generates both provider tests and consumer stubs from them.

### Pact: consumer side

A consumer test with Pact JVM's JUnit 5 support (`au.com.dius.pact.consumer:junit5`) looks like this:

```java title="UserClientPactTest.java"
@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "user-service")
class UserClientPactTest {

    @Pact(consumer = "order-service")
    public V4Pact userExists(PactDslWithProvider builder) {
        return builder
            .given("user 1 exists")
            .uponReceiving("a request for user 1")
                .path("/users/1")
                .method("GET")
            .willRespondWith()
                .status(200)
                .headers(Map.of("Content-Type", "application/json"))
                .body(new PactDslJsonBody()
                    .integerType("id", 1)
                    .stringType("email", "ada@example.com"))
            .toPact(V4Pact.class);
    }

    @Test
    void readsEmail(MockServer mockServer) {
        UserClient client = new UserClient(mockServer.getUrl());   // real client code
        User user = client.getUser(1);
        assertThat(user.email()).isEqualTo("ada@example.com");
    }
}
```

`integerType("id", 1)` means "any integer; use 1 as the example value". Pact starts a mock HTTP server on a random port, configured to answer exactly the declared interaction. The test runs the real `UserClient` against it. If the client calls `/user/1` instead of `/users/1`, the mock returns an error and the test fails. When the test passes, Pact writes a JSON **pact file** (by default under `target/pacts` or `build/pacts`) named after the consumer and provider, and the build publishes it to a **Pact Broker** (open-source, or the hosted PactFlow) tagged with the consumer's version and branch.

### Pact: provider side

```java title="UserServicePactVerificationTest.java"
@Provider("user-service")
@PactBroker   // broker URL and credentials come from system properties
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class UserServicePactVerificationTest {

    @LocalServerPort int port;
    @Autowired UserRepository users;

    @BeforeEach
    void target(PactVerificationContext context) {
        context.setTarget(new HttpTestTarget("localhost", port));
    }

    @TestTemplate
    @ExtendWith(PactVerificationInvocationContextProvider.class)
    void verify(PactVerificationContext context) {
        context.verifyInteraction();   // one invocation per interaction in every pact
    }

    @State("user 1 exists")
    void userOneExists() {
        users.save(new UserEntity(1L, "Ada", "ada@example.com"));
    }
}
```

The verifier downloads every pact naming `user-service` as provider, and for each interaction calls the `@State` method, sends the recorded request to the running application, and checks the response against the matchers. If the user team renames `email`, this test fails in *their* build, before they merge.

The broker then answers the deploy question with the **`can-i-deploy`** command of the Pact CLI, for example `pact-broker can-i-deploy --pacticipant user-service --version 3f2a1c --to-environment production`. It looks up the verification results matrix and succeeds only if this version has been verified against the consumer versions currently deployed in production. Pact also supports message (asynchronous) contracts for Kafka or other queues, where the "request" is the expectation of a message the provider publishes.

### Spring Cloud Contract

Spring Cloud Contract flips the authoring location. A contract lives with the provider, often written by the consumer team as a pull request:

```yaml title="src/test/resources/contracts/shouldReturnUser.yml"
request:
  method: GET
  url: /users/1
response:
  status: 200
  headers:
    Content-Type: application/json
  body:
    id: 1
    email: "ada@example.com"
  matchers:
    body:
      - path: $.id
        type: by_type
      - path: $.email
        type: by_regex
        value: "[^@]+@[^@]+"
```

From this, the Spring Cloud Contract Maven or Gradle plugin does two things during the provider's build:

- **Generates provider tests** (JUnit, using MockMvc or WebTestClient by default) that send the request to the provider and assert the response. They extend a base class you write, which sets up the controller and state.
- **Generates WireMock stubs** and packages them as a `stubs` jar published to your artifact repository.

Consumers then use **Stub Runner** (`@AutoConfigureStubRunner(ids = "com.example:user-service:+:stubs")`) to start a WireMock server from that jar in their tests. The consumer is therefore guaranteed to test against stubs that the provider's build has *proved* it satisfies.

### Choosing

| | Pact | Spring Cloud Contract |
|---|---|---|
| Contract written by | Consumer, in code, from a test | Anyone, in DSL, stored with the provider |
| Languages | Many (polyglot teams) | JVM-centric; stubs usable via WireMock from others |
| Sharing | Pact Broker / PactFlow | Stubs jar in Maven repository (or Git) |
| Deploy gate | `can-i-deploy` with environment tracking | Build-time; no built-in compatibility matrix |
| Messaging | Message pacts | Messaging contracts with Spring Cloud Stream / Kafka support |
| Fits best | Many consumers, different stacks, independent deploys | All-Spring organisation, provider-led collaboration |

Neither tool removes the need for teams to talk. Their value is making a broken expectation visible in the build of the team that broke it.

## Schema contracts: OpenAPI and AsyncAPI {#c13-schema-contracts}

A **schema contract** uses a machine-readable description of an entire API — **OpenAPI** for HTTP APIs, **AsyncAPI** for message-driven APIs — as the agreement between provider and consumers. Instead of recording example interactions, it defines every endpoint or channel, every request and response, and the type and constraints of every field.

### OpenAPI as a contract

An OpenAPI 3.1 document (YAML or JSON) describes paths, operations, parameters, request bodies, responses per status code and reusable schemas based on JSON Schema:

```yaml title="openapi.yaml (excerpt)"
paths:
  /users/{id}:
    get:
      parameters:
        - { name: id, in: path, required: true, schema: { type: integer } }
      responses:
        "200":
          content:
            application/json:
              schema: { $ref: "#/components/schemas/User" }
        "404":
          description: user not found
components:
  schemas:
    User:
      type: object
      required: [id, email]
      properties:
        id: { type: integer }
        email: { type: string, format: email }
        phone: { type: string }
```

Teams use such a document as a contract in two directions:

- **Design-first.** The schema is written and reviewed before code. Server stubs and client libraries are generated from it (OpenAPI Generator), so both sides compile against the same types. Provider tests validate real responses against the schema — for example with a request/response validator in MockMvc or REST Assured tests — so the implementation cannot drift from the document.
- **Code-first.** The provider generates the document from code (springdoc-openapi in Spring Boot; see [[c6-openapi-springdoc]]). The build publishes it, and the published document is what consumers and change-detection tools use.

### AsyncAPI for events

Event-driven systems have contracts too: a Kafka topic carries messages that downstream services parse. **AsyncAPI** 3.0 describes channels (topics or queues), the operations on them (send or receive) and the message payload schemas, in a format modelled on OpenAPI. For Kafka specifically, many teams instead or additionally enforce contracts at runtime with a **schema registry** (Confluent Schema Registry, Apicurio): producers register an Avro, Protobuf or JSON Schema, and the registry rejects new versions that violate the configured compatibility mode (`BACKWARD`, `FORWARD`, `FULL`). That is a contract check performed at publish time rather than in a test.

### Schema contracts versus consumer-driven contracts

| | Schema contract | Consumer-driven contract |
|---|---|---|
| Describes | Everything the provider offers | What each consumer uses |
| Detects | Changes to the published API | Changes that break a real consumer |
| Blind spots | Cannot tell which fields anyone uses; schema may say something the code does not do unless validated | Only covers interactions consumers wrote tests for |
| Effort | One document, many consumers | Tests per consumer, verification per provider |

A schema is also weaker on *behaviour*: it says a `404` can be returned, not *when*. Many organisations combine them: an OpenAPI document as the public description and change-detection baseline, plus consumer-driven contracts for the critical internal integrations. Pact's bi-directional mode (in PactFlow) compares consumer pacts against a provider's OpenAPI document instead of replaying requests.

## Breaking change detection {#c13-breaking-contract-detection}

**Breaking change detection** is the automated check, in CI, that a new version of an API does not break existing clients. It compares the new contract or schema with the version consumers currently depend on and fails the build — or blocks the deploy — when a change is incompatible.

### What counts as breaking

The rule of thumb: **a change is breaking if a client that worked before can fail after**. For responses, clients read; for requests, clients write. That asymmetry decides most cases.

| Change | Breaking? | Why |
|---|---|---|
| Add an optional response field | No | Tolerant readers ignore it |
| Remove or rename a response field | Yes | Clients reading it get nothing |
| Change a field's type (`integer` to `string`) | Yes | Clients' parsers fail or misbehave |
| Make a response field optional (or nullable) | Yes | Clients assuming presence crash on absence |
| Add a required request field or parameter | Yes | Old clients do not send it and get 400 |
| Add an optional request field | No | Old clients still send valid requests |
| Make a required request field optional | No | Old requests still valid |
| Remove an endpoint or change its path or method | Yes | Old calls get 404 or 405 |
| Add a value to a response enum | Often yes | Clients with exhaustive `switch` statements fail; document it as allowed in advance or treat it as breaking |
| Tighten validation (shorter `maxLength`) | Yes | Previously valid requests are rejected |
| Change status code for a case (200 to 204) | Yes | Clients may parse a body that is no longer there |

For message schemas the same logic is named by direction: **backward compatible** means new consumers can read old messages; **forward compatible** means old consumers can read new messages. Because producers and consumers deploy independently, a topic in a rolling deployment carries both versions at once.

### A worked example

The core of a schema diff tool is a comparison between old and new response schemas. This small program implements three of the rules from the table for a flat object schema:

```java title="SchemaDiff.java"
import java.util.*;

public class SchemaDiff {
    // A tiny response schema: field name -> type, plus which fields are required
    record Schema(Map<String, String> fields, Set<String> required) {}

    static List<String> breakingChanges(Schema oldS, Schema newS) {
        List<String> problems = new ArrayList<>();
        for (var e : oldS.fields().entrySet()) {
            String name = e.getKey();
            String newType = newS.fields().get(name);
            if (newType == null) {
                problems.add("removed field '" + name + "'");
            } else if (!newType.equals(e.getValue())) {
                problems.add("field '" + name + "' changed " + e.getValue() + " -> " + newType);
            } else if (oldS.required().contains(name) && !newS.required().contains(name)) {
                problems.add("field '" + name + "' is no longer always present");
            }
        }
        Collections.sort(problems); // Map.of has no fixed order; sort for stable output
        return problems;
    }

    public static void main(String[] args) {
        Schema v1 = new Schema(
            Map.of("id", "integer", "name", "string", "email", "string"),
            Set.of("id", "name", "email"));

        Schema additive = new Schema(
            Map.of("id", "integer", "name", "string", "email", "string", "phone", "string"),
            Set.of("id", "name", "email"));

        Schema risky = new Schema(
            Map.of("id", "string", "name", "string", "email", "string"),
            Set.of("id", "name"));

        System.out.println("v1 -> additive: " + breakingChanges(v1, additive));
        System.out.println("v1 -> risky:    " + breakingChanges(v1, risky));
    }
}
```

```output
v1 -> additive: []
v1 -> risky:    [field 'email' is no longer always present, field 'id' changed integer -> string]
```

Trace it. For the `additive` schema, every old field still exists with the same type and is still required; the extra `phone` field is never looked at, because the loop walks *old* fields — which is exactly the tolerant-reader rule. For the `risky` schema, `id` changed type and `email` dropped out of `required`, so both are reported. The `Collections.sort` call is there because `Map.of` iterates in an unspecified order that can change between JVM runs; sorting makes the report deterministic. Real tools — `oasdiff` and openapi-diff for OpenAPI, `buf breaking` for Protobuf, schema registry compatibility checks for Avro — apply dozens of such rules, including the request-side ones where the direction flips (adding a *required request* field is breaking).

### Where the checks run

```mermaid title="Breaking change checks in a delivery pipeline"
flowchart LR
  PR["Pull request"] --> D["Diff schema vs main / production"]
  D -->|"breaking"| X["Fail build unless versioned"]
  D -->|"compatible"| V["Provider verifies consumer contracts"]
  V --> G{"can-i-deploy to production?"}
  G -->|"yes"| P["Deploy"]
  G -->|"no"| X
```

- **On every pull request**, diff the generated or edited schema against the version on the main branch or in production. Developers see the break while the change is small.
- **Provider verification** of consumer contracts catches breaks that a schema diff calls safe but a consumer relies on — for example a field the schema marked optional that every consumer actually reads.
- **Before deployment**, a compatibility gate (`can-i-deploy`, a schema-registry check) compares against what is *actually running*, which matters when several versions are in flight.

### When you must break

Sometimes a breaking change is the right decision. The safe path is **expand and contract**: add the new field or endpoint alongside the old one, migrate consumers (the broker shows who still uses the old one), and remove the old one only when no deployed consumer depends on it. If that is impossible, publish a new **API version** (`/v2/users`, a media-type version or a new topic) and run both for a deprecation period; see [[c6-api-versioning]].

## Trade-offs and alternatives

Contract tests are fast and localise failures to the team that caused them, which is what makes independent deployment of many services realistic. Their costs are real: provider state setup, a broker to run, discipline in both teams, and coverage limited to what contracts describe. For a single team owning both sides of an API, a shared module of request/response types or a monorepo build may give the same safety with less machinery. For public APIs with unknown consumers, consumer-driven contracts are impossible; schema diffing and versioning policy are the tools there.

## Common mistakes

> [!MISTAKE] Contracts that assert business logic
> Encoding "gold customers get 10% off" in a pact makes the consumer team responsible for the provider's rules, and every rule change breaks the contract. Assert shape and the fields you read; leave behaviour to the provider's own tests.

- **Exact-value matching** everywhere, so harmless data changes break verification. Use type and regex matchers.
- **Publishing contracts that nobody verifies**, or verifying without gating deployment. Both give a false sense of safety.
- **Provider states that depend on each other** or on leftover data, making verification order-dependent. Each state handler should create what it needs.
- **Treating "added an enum value" as safe** without telling consumers to handle unknown values.
- **Mocking the provider by hand in the consumer** alongside contract tests; the hand mock drifts and the contract does not protect it.

## Interview perspective

**"What is contract testing and why not just end-to-end tests?"** Explain the two-team failure from the introduction; contracts test each side separately against a shared agreement, run in seconds in each team's CI, and point to the team that broke it. End-to-end suites are slow, flaky and grow with the number of version combinations.

**"Pact or Spring Cloud Contract?"** Polyglot consumers and independent deploys favour Pact and its broker; an all-Spring organisation where providers own contracts may prefer Spring Cloud Contract's generated tests and stub jars.

**"Is adding a field breaking?"** Adding an optional response field is not, if clients are tolerant readers; adding a required request field is. Strong candidates explain the read/write asymmetry and mention enums.

**Follow-up: "How do you remove a field safely?"** Check which consumers use it (broker or usage telemetry), deprecate, migrate, then remove — expand and contract.

```quiz
Q: In consumer-driven contract testing, where does the contract file come from?
- [ ] The provider team writes it from their OpenAPI document
- [x] A passing consumer test against a mock provider generates it
- [ ] The broker infers it from production traffic
- [ ] It is written by hand and checked by both teams in code review
> Generating the contract from a passing consumer test guarantees it describes requests the consumer really makes and responses it really parses. Hand-written or provider-derived contracts can drift from what the consumer does.
```

```quiz
Q: Which change is NOT breaking for existing clients?
- [ ] Making a previously required response field optional
- [ ] Adding a new required query parameter
- [x] Adding a new optional field to a response body
- [ ] Changing `id` from integer to string
> Clients that ignore unknown fields keep working when a response grows. The other changes can make previously working clients fail: a missing field they relied on, a request they do not know to send, or a type their parser rejects.
```

```quiz
Q: A provider's schema diff reports no breaking changes, but a consumer's pact verification fails. What is the most likely explanation?
- [ ] The schema diff tool is always wrong
- [x] The consumer depends on behaviour the schema allows to change, such as a field marked optional that the provider stopped sending
- [ ] Pact verification ignores the schema, so it can never agree with it
- [ ] The consumer did not publish its pact
> Schemas describe what is permitted; consumers rely on what actually happens. Removing an optional field is schema-compatible but breaks a consumer that always received it. If the pact were unpublished, verification would not run at all.
```

## Practice

1. Write a Pact consumer test for a client that calls `POST /orders` and reads the `orderId` from a 201 response. Then write the provider verification with one provider state.
2. Extend `SchemaDiff` with request schemas: report a new *required* request field as breaking and a new optional one as safe.
3. Take an OpenAPI document from one of your services, make three changes from the breaking-change table, and run an OpenAPI diff tool on it to see how each is classified.
4. Plan an expand-and-contract migration that renames `email` to `emailAddress` across one provider and three consumers. List each deploy step.

## Quick revision {#quick-revision}

- Contract = machine-checkable agreement between consumer and provider; each side tested alone.
- Consumer-driven: consumer test against mock provider generates the contract; provider replays it with provider states.
- Matchers (type, regex, array-like) instead of exact values; extra response fields ignored (tolerant reader).
- Contracts capture shape and fields used, not business rules.
- Pact: consumer-written, polyglot, Pact Broker or PactFlow, `can-i-deploy`, message pacts.
- Spring Cloud Contract: DSL contracts in provider repo, generated provider tests, WireMock stubs jar, Stub Runner.
- OpenAPI (HTTP) and AsyncAPI (events) are schema contracts; schema registries enforce Avro/Protobuf compatibility.
- Breaking: removing/renaming/retyping response fields, making them optional, new required request input, tightened validation, removed endpoints, often new enum values.
- Safe: new optional response fields, new optional request fields, relaxing request requirements.
- Checks: schema diff on PR, provider verification, compatibility gate before deploy; break via expand-and-contract or a new version.

## Key takeaways {#key-takeaways}

- Mocks in consumer tests and the provider's own tests can both pass while the services disagree; contract tests check the agreement itself.
- Consumer-driven contracts tell a provider exactly which behaviour its consumers rely on, so everything else can change freely.
- Pact suits polyglot, independently deployed services; Spring Cloud Contract suits Spring organisations with provider-owned contracts.
- Schemas describe what an API permits; consumer contracts describe what clients use. The strongest pipelines check both.
- A change is breaking if a client that worked before can fail after; when you must break, expand and contract or version.
