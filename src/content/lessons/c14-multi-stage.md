---
summary: A multi-stage build uses several FROM stages in one Dockerfile so that heavy build tools compile your code in one stage while only the finished artifact is copied into a small runtime stage. You will learn how stages, COPY --from and --target work, how to structure a fast and secure Java build, and when Jib or Cloud Native Buildpacks are a better choice than writing a Dockerfile at all.
difficulty: intermediate
minutes: 45
objectives:
  - Explain how multiple FROM stages work and why only the final stage ships by default
  - Write a multi-stage Dockerfile that builds a Spring Boot JAR with Maven and runs it on a slim, non-root runtime
  - Use COPY --from, --target and BuildKit cache mounts to keep builds fast and correct
  - Debug common multi-stage failures such as wrong artifact paths and test code leaking into production
  - Compare Dockerfiles, Jib and Cloud Native Buildpacks and choose one for a given team
---

## Introduction

To build a Java service you need a Java Development Kit (JDK), Maven or Gradle, and a few hundred megabytes of dependencies. To *run* it you need only a Java runtime and the JAR. If the same image does both jobs, production ships the compiler, the build tool, the downloaded Maven repository and the source code. The image is several times larger than necessary, slower to pull onto every node, and full of software that scanners flag and attackers can use.

Before multi-stage builds, teams solved this with two Dockerfiles and a shell script that built in one image, copied the JAR out to the host, and built a second image from it. A **multi-stage build** puts both steps in one Dockerfile. Each `FROM` line starts a new **stage** with its own base image. A later stage can copy files out of an earlier one with `COPY --from`, and only the last stage becomes the image you tag and push. Everything else — the JDK, Maven, the source, the `.m2` cache — is discarded.

The result is a single, self-contained recipe: anyone with Docker can build the service from a clean checkout without installing Java, and the shipped image contains only what the service needs at run time.

## Before you start

- **Dockerfile basics** — `FROM`, `COPY`, `RUN`, `USER`, `ENTRYPOINT`, layer caching and `.dockerignore`. See [[c14-dockerfile]].
- **Image layers** — why deleting files later does not shrink an image. See [[c14-image-layers-cache]].
- **Maven packaging** — that `mvn package` compiles, runs tests and writes `target/<name>.jar`.

## The intuition

Think of a furniture workshop and a showroom. The workshop is full of saws, glue, offcuts and sawdust; that is where the table is made. The showroom displays only the finished table. You would not ship the customer the whole workshop with the table sitting in it.

A multi-stage Dockerfile is a workshop stage followed by a showroom stage. The build stage has all the tools; the runtime stage starts empty (from a slim base) and receives only the finished JAR, carried across with `COPY --from`. The analogy holds well, with one refinement: the workshop is not thrown away immediately. Its layers stay in the build cache, so the next build can reuse the expensive steps, such as downloading dependencies.

## Builder Stage vs Runtime Stage {#c14-builder-vs-runtime}

The **builder stage** is the stage that turns source code into an artifact: it has the JDK, the build tool and the dependencies. The **runtime stage** is the stage that becomes the shipped image: it has only a Java runtime, the artifact and the settings needed to run it. Keeping these roles separate is the whole point of a multi-stage build.

### A complete example

```dockerfile title="Dockerfile"
# syntax=docker/dockerfile:1

# ---- Builder stage: JDK + Maven, never shipped ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src

# Dependencies first: this layer is reused until pom.xml changes
COPY pom.xml .
RUN --mount=type=cache,target=/root/.m2 mvn -B -q dependency:go-offline

COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B -q package -DskipTests \
 && cp target/checkout-api-*.jar /src/app.jar

# ---- Runtime stage: JRE only, non-root ----
FROM eclipse-temurin:21-jre-alpine AS runtime
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app
COPY --from=build /src/app.jar app.jar
USER 10001
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

Walk through it in order.

`FROM maven:3.9-eclipse-temurin-21 AS build` starts the builder and gives it a name. Names make `COPY --from=build` readable and survive reordering; numeric references such as `--from=0` also work but break silently when someone adds a stage.

The two `COPY`/`RUN` pairs are the cache-friendly ordering from [[c14-image-best-practices]]. `pom.xml` is copied alone so the dependency download is cached until the POM changes. `RUN --mount=type=cache,target=/root/.m2` attaches a **cache mount**: a directory BuildKit keeps between builds on the same builder but never writes into a layer. Even when the POM does change, Maven only downloads what is new. This needs BuildKit, which is the default builder since Docker 23.

The package step copies the versioned JAR to a fixed name, `/src/app.jar`. That one line avoids the most common multi-stage bug: a runtime stage that copies `target/checkout-api-1.4.2.jar` and breaks when the version becomes `1.4.3`. A wildcard in `COPY --from` would work too, but if it ever matches two files (a plain JAR and the Spring Boot repackaged JAR, for example) the copy into a single file name fails. Spring Boot's Maven plugin also writes `checkout-api-1.4.2.jar.original` — the `-*.jar` pattern does not match it.

`-DskipTests` is a deliberate choice: tests ran earlier in the CI pipeline, so running them again inside the image build only slows it. If your pipeline does not run tests elsewhere, drop the flag, and the build fails when tests fail. Either way, test classes do not end up in the JAR, because `mvn package` packages only `src/main`.

The second `FROM` starts the runtime stage from a **completely fresh** base. Nothing from the builder is present unless explicitly copied. `COPY --from=build /src/app.jar app.jar` is the only bridge. Because the JAR is copied as root and only read at run time, the non-root user can run it without owning it.

### What ends up in the image

Build it with `docker build -t checkout-api .` and inspect with `docker history checkout-api`: you will see the Alpine and Temurin JRE layers, the user-creation layer, the JAR layer, and metadata — no Maven, no JDK, no source. Exact sizes depend on the base image versions, but as a rough guide a Maven-plus-JDK image is several hundred megabytes larger than a JRE-on-Alpine runtime, and that difference is pulled by every node on every deployment.

```mermaid title="What crosses from the builder to the runtime stage"
flowchart LR
  subgraph build["Stage: build (discarded)"]
    P["pom.xml + src"] --> M["mvn package"]
    M --> J["/src/app.jar"]
    C["Maven, JDK, .m2 cache"]
  end
  subgraph runtime["Stage: runtime (shipped)"]
    R["Temurin 21 JRE on Alpine"] --> A["/app/app.jar"]
  end
  J -- "COPY --from=build" --> A
```

### How BuildKit runs stages

BuildKit turns the Dockerfile into a dependency graph. When you build the default (last) stage, it walks backwards from that stage and builds only the stages it depends on, running independent stages in parallel. A stage that nothing depends on is skipped. The legacy builder, by contrast, built every stage in order. You can see this in practice by adding a `test` stage that the runtime does not reference: it is skipped unless you ask for it.

`--target` picks which stage to build:

```bash
docker build --target build -t checkout-api:builder .   # stop after the builder
docker build --target runtime -t checkout-api:1.4.2 .   # the production image
```

Building the builder target is useful for debugging a failed compile interactively, or for a CI job that runs tests inside the same toolchain. Intermediate stages are not tagged or pushed unless you target them.

`COPY --from` can also name an **external image** rather than a stage. `COPY --from=busybox:1.36 /bin/wget /usr/local/bin/wget`, for instance, copies a static binary into a distroless image that otherwise has no HTTP client for a health check. Pin such images like any base image.

### Variations worth knowing

**Distroless runtime.** Replace the runtime base with `gcr.io/distroless/java21-debian12:nonroot`. Distroless images have no shell and no package manager, which removes most of what an attacker could use and most scanner findings. The cost is debugging: `docker exec -it <c> sh` fails because there is no `sh`. Teams use `:debug` variants in non-production, or attach an ephemeral debug container (`kubectl debug` in Kubernetes). Distroless images use exec-form only; a shell-form `ENTRYPOINT` cannot work without a shell.

**Layered Spring Boot JARs.** A fat JAR puts dependencies and your code in one file, so changing one line of code produces a new 60 MB layer. Spring Boot can split the JAR into directories that change at different rates — dependencies, the Spring Boot loader, snapshot dependencies, and your application classes — and each `COPY` becomes its own layer. With Spring Boot 3.3 or later the builder stage runs:

```dockerfile title="Spring Boot 3.3+ layered extraction"
FROM eclipse-temurin:21-jre-alpine AS extract
WORKDIR /x
COPY --from=build /src/app.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --launcher --destination extracted

FROM eclipse-temurin:21-jre-alpine AS runtime
WORKDIR /app
COPY --from=extract /x/extracted/dependencies/ ./
COPY --from=extract /x/extracted/spring-boot-loader/ ./
COPY --from=extract /x/extracted/snapshot-dependencies/ ./
COPY --from=extract /x/extracted/application/ ./
USER 10001
ENTRYPOINT ["java", "org.springframework.boot.loader.launch.JarLauncher"]
```

Now a code change rebuilds only the small `application` layer, and nodes that already have the dependencies layer pull a few hundred kilobytes instead of the whole JAR. Before 3.3 the equivalent command was `java -Djarmode=layertools -jar app.jar extract`, with the launcher class in a different package; check the documentation for your Boot version. (The `USER 10001` line assumes you create that user as in the earlier example; it is omitted here for brevity.)

**Cross-platform builds.** In a CI runner on `amd64` producing images for `arm64` servers, `docker buildx build --platform linux/amd64,linux/arm64` builds both. Because Java bytecode is platform-independent, a common trick is `FROM --platform=$BUILDPLATFORM maven:... AS build`: the builder runs natively and fast on the CI machine, and only the runtime stage uses the target platform's base image. `BUILDPLATFORM` and `TARGETPLATFORM` are build arguments BuildKit provides automatically.

**Frontend plus static server.** The same pattern builds a React app in a `node` stage and copies only `dist/` into an `nginx` stage.

**When one stage is enough.** If your CI pipeline already builds and tests the JAR, the Dockerfile can be a single runtime stage that copies `target/app.jar` from the context. That is a legitimate design — the build tools still never reach production — but the image is then only reproducible together with the pipeline, not from a bare checkout.

## Jib & Buildpacks Alternatives {#c14-jib-buildpacks}

**Jib** and **Cloud Native Buildpacks** are two ways to produce a container image for a Java application *without writing a Dockerfile*. Both exist because most JVM services need the same image — a Java runtime, the application, sensible memory flags, a non-root user — and hand-writing and maintaining that Dockerfile across fifty services leads to fifty slightly different, slightly outdated copies.

### Jib

Jib, from Google, is a Maven or Gradle plugin that builds the image directly from your build's outputs. It does not run a Dockerfile, and `jib:build` does not even need a Docker daemon: Jib assembles the image layers itself and pushes them straight to a registry.

```xml title="pom.xml (plugins section)"
<plugin>
  <groupId>com.google.cloud.tools</groupId>
  <artifactId>jib-maven-plugin</artifactId>
  <version>3.4.4</version>
  <configuration>
    <from><image>eclipse-temurin:21-jre</image></from>
    <to><image>registry.example.com/checkout-api:${project.version}</image></to>
    <container>
      <user>10001</user>
      <ports><port>8080</port></ports>
      <jvmFlags><jvmFlag>-XX:MaxRAMPercentage=75.0</jvmFlag></jvmFlags>
    </container>
  </configuration>
</plugin>
```

```bash
mvn compile jib:build         # build and push to the registry, no Docker daemon
mvn compile jib:dockerBuild   # build into the local Docker daemon instead
```

(The plugin version shown was current when this lesson was written; use the latest release.) Jib does not put a fat JAR in the image. It splits the application into separate layers — dependencies, snapshot dependencies, resources and classes — and starts the app with a `java -cp ... MainClass` entrypoint. A code change therefore produces a tiny new layer, giving the same benefit as the layered Spring Boot example with no extra configuration. Jib also builds **reproducibly** by default: it sets file timestamps and image creation time to fixed values, so the same inputs produce the same image digest, which helps caching and supply-chain verification.

Jib's limits follow from what it is: it only packages a JVM application. If you need to install an operating-system package, run a shell command at build time, or add a native library, you are back to choosing a base image that already has it — or to a Dockerfile.

### Cloud Native Buildpacks

**Buildpacks** (a Cloud Native Computing Foundation (CNCF) project, with the Paketo buildpacks as the common Java implementation) take the opposite approach: they inspect your source or JAR, detect that it is a Java application, and apply a set of maintained steps — choose a JRE, add a memory calculator that sets JVM flags from the container's memory limit, configure a non-root user, set the start command. Spring Boot integrates them directly:

```bash
mvn spring-boot:build-image -Dspring-boot.build-image.imageName=checkout-api:1.4.2
# or, with the pack CLI:
pack build checkout-api:1.4.2 --builder paketobuildpacks/builder-jammy-base
```

The big operational win is **rebasing**: when the base operating-system layer has a security patch, a platform team can swap the run image under existing application images without rebuilding them, because buildpacks keep the OS layers and the app layers cleanly separated. Buildpacks also give a whole organisation one consistent, centrally updated image recipe.

The costs: `spring-boot:build-image` needs a Docker-compatible daemon, the first build downloads builder images and is slow, the resulting images are opinionated and less transparent than a 15-line Dockerfile, and customising them means learning buildpack configuration (environment variables like `BP_JVM_VERSION`) rather than editing a familiar file.

### Choosing

| | Dockerfile (multi-stage) | Jib | Buildpacks |
|---|---|---|---|
| Needs Docker daemon to build | Yes (or another BuildKit builder) | No for `jib:build` | Yes |
| Control over OS layer | Full | Base image only | Builder and run image choice |
| JVM-specific layering | Manual (layered JAR) | Automatic | Automatic |
| Non-JVM tools in image | Easy | No | Via extra buildpacks |
| Consistency across many services | Depends on discipline | Plugin config per service | Centrally maintained |
| Best fit | Unusual needs, polyglot repos | Plain JVM services, fast CI | Platform teams standardising images |

There is no wrong answer between them for a standard Spring Boot service. A Dockerfile is the most transparent and flexible; Jib is the fastest path to a well-layered image with nothing but Maven; buildpacks trade control for central maintenance. Whatever you choose, apply the same checks: non-root user, pinned base, no secrets, and an image scanned in the pipeline.

## In real systems

A typical CI flow runs unit and integration tests, then `docker buildx build --target runtime` with a registry-backed cache (`--cache-from`/`--cache-to`) so the dependency layers survive between ephemeral CI runners, then scans and pushes the image tagged with the commit SHA. Some teams add a `test` stage that runs `mvn verify` and build it with `--target test` as a pipeline step, so the toolchain used for tests is the same one used for the artifact. See [[c14-pipeline-caching]] and [[c14-docker-in-pipeline]].

## Common mistakes

- **Assuming every stage ends up in the image.** Only the final (or `--target`) stage ships; the rest stays in the build cache.
- **Copying the wrong path.** `COPY --from=build /target/app.jar` when the builder's `WORKDIR` was `/src` fails with "not found". Paths in `--from` are absolute paths inside that stage.
- **Versioned JAR names.** Copy to a fixed name in the builder so a version bump does not break the runtime stage.
- **Wrong module in a monorepo.** `target/*.jar` may match several modules' JARs; build with `-pl <module> -am` and copy that module's path explicitly.
- **Runtime stage still runs as root.** `USER` in the builder does not carry over; each stage starts with the base image's settings.
- **Shipping a JDK "just in case".** If you need `jcmd` or `jfr` for diagnostics, consider a separate debug image or ephemeral debug container instead.
- **Stale artifacts from the context.** If `.dockerignore` does not exclude `target/`, a `COPY . .` can bring an old local JAR into the builder and confuse the build.

## Interview perspective

**"How would you reduce the size of a Java Docker image?"** Multi-stage build so Maven and the JDK never ship; JRE or distroless base; layered JAR or Jib so code changes produce small layers; `.dockerignore`; no package caches in layers. Then name the trade-off: distroless is harder to debug.

**"What does `COPY --from` do?"** Copies files from an earlier stage (or an external image) into the current stage. Follow-up: "What else is left behind?" — everything not copied, including environment variables and the user.

**"Dockerfile, Jib or buildpacks?"** Show that you know what each optimises: control, speed with no daemon, or central maintenance with rebasing.

## Practice

1. Convert a single-stage Maven-in-production Dockerfile to two stages and compare `docker image ls` sizes.
2. Add a `test` stage that runs `mvn verify`; confirm that building the default target skips it and `--target test` runs it.
3. Make a one-line code change and rebuild. Note which steps are cached with and without the cache mount.
4. Build the same service with `mvn compile jib:dockerBuild` and compare its layers with `docker history`.

```quiz
Q: A Dockerfile has a `build` stage using `maven:3.9-eclipse-temurin-21` and a final `runtime` stage from a JRE image. What does the pushed image contain?
- [ ] Both stages' layers, with the builder hidden
- [x] Only the runtime stage's layers plus files explicitly copied with `COPY --from`
- [ ] The builder's layers, because it was built first
- [ ] Only the JAR, with no base image
> Each `FROM` starts a fresh stage. The tagged image is the final stage: its base layers and whatever it copies in. The builder's layers stay in the local build cache but are not part of the image.
```

```quiz
Q: Which statement about Jib is correct?
- [ ] It requires a Dockerfile in the project root
- [ ] It runs `docker build` under the hood
- [x] `jib:build` assembles layers itself and can push to a registry without a Docker daemon
- [ ] It cannot use a non-root user
> Jib builds image layers directly from Maven or Gradle outputs and pushes them, which is why it suits CI runners without Docker. `jib:dockerBuild` is the variant that loads into a local daemon. The `container.user` setting chooses the user.
```

```quiz
Q: The runtime stage has `COPY --from=build target/app.jar app.jar` and the build fails with "not found". The builder used `WORKDIR /src`. Why?
- [ ] `COPY --from` cannot copy JAR files
- [x] Source paths in `COPY --from` are resolved from the root of the build stage, so the file is at `/src/target/app.jar`
- [ ] The runtime stage must also set `WORKDIR /src`
- [ ] The builder stage was skipped because it has a name
> `WORKDIR` affects relative paths inside the stage where it is set; `COPY --from` reads from the other stage's file system starting at its root. Named stages are built when the target depends on them.
```

## Quick revision {#quick-revision}

- Each `FROM` starts a stage; name it with `AS build`.
- Only the final stage (or `--target <name>`) becomes the image; other stages stay in cache.
- `COPY --from=<stage|image> /abs/path dest` is the only way files cross stages.
- BuildKit builds only stages the target needs, in parallel; the legacy builder built all.
- Builder: JDK + Maven, `COPY pom.xml` → deps → `COPY src` → package; copy JAR to a fixed name.
- `RUN --mount=type=cache,target=/root/.m2` keeps Maven downloads between builds, outside layers.
- Runtime: JRE or distroless, non-root `USER`, exec-form `ENTRYPOINT`; settings do not inherit from the builder.
- Spring Boot 3.3+: `-Djarmode=tools ... extract --layers --launcher` for per-layer copies.
- `FROM --platform=$BUILDPLATFORM` runs the builder natively in cross-platform builds.
- Jib: Maven/Gradle plugin, no Dockerfile, no daemon for `jib:build`, automatic layering, reproducible.
- Buildpacks: `spring-boot:build-image`/`pack`, auto-detected, memory calculator, non-root, rebase OS layers.

## Key takeaways {#key-takeaways}

- Multi-stage builds separate the workshop from the showroom: build tools build, only the artifact ships.
- Smaller runtime images pull faster, scale out faster and give attackers and scanners less to work with.
- Cache ordering and cache mounts in the builder keep the build fast without bloating the result.
- Each stage starts clean, so the runtime stage must set its own user, environment and entrypoint.
- Jib and buildpacks produce well-layered Java images without a Dockerfile; choose by how much control versus standardisation you need.
- Running the result alongside a database and cache locally is the job of [[c14-compose]].
