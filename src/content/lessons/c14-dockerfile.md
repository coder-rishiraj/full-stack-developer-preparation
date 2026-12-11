---
summary: A Dockerfile is the version-controlled recipe Docker follows to build a container image, one instruction at a time. You will learn what every common instruction does, how the build context and layer cache decide what gets rebuilt, how to keep images small, and how to ship a Java service that runs as a non-root user and shuts down cleanly.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what each core Dockerfile instruction does and whether it runs at build time or at container start
  - Choose between exec form and shell form for ENTRYPOINT and CMD and explain the effect on signals
  - Design a .dockerignore file that keeps the build context small, fast and free of secrets
  - Order instructions so the layer cache reuses expensive steps, and keep image size down
  - Write a Spring Boot Dockerfile that runs as a non-root user with secure defaults
---

## Introduction

A Java service is more than a JAR file. To run it you also need a particular Java runtime, an operating-system userland with certificates and time-zone data, environment variables, a working directory, and a command that starts the process. If those pieces live in a wiki page or in someone's shell history, every machine ends up slightly different, and "works on my machine" becomes a daily problem.

A **Dockerfile** fixes this by writing the whole recipe down as a plain text file that sits next to your code. Each line is an **instruction** — `FROM`, `COPY`, `RUN`, `USER`, `ENTRYPOINT` and so on — and `docker build` executes them in order to produce an **image**: a read-only, layered file system plus metadata that says how to start the process. Running the image gives you a **container**. Because the Dockerfile is in Git, it is reviewed in pull requests, built the same way in Continuous Integration (CI) and on laptops, and its history explains why the image looks the way it does.

A good Dockerfile is also a security and performance document. Reviewers can spot a service running as root, a secret baked into a layer, or a `curl | bash` that downloads unpinned code. The order of instructions decides whether a one-line code change rebuilds in three seconds or three minutes. This lesson teaches the syntax, then the three things that separate a working Dockerfile from a good one: the build context, layer discipline, and secure runtime defaults.

## Before you start

- **Images and layers** — what an image is and that it is stored as stacked layers. See [[c14-docker-images]] and [[c14-image-layers-cache]].
- **Containers** — that a container is an isolated process started from an image. See [[c14-containers]].
- **Linux basics** — users, file permissions and processes. See [[c14-permissions]] and [[c14-processes]].
- **Building a Spring Boot JAR** — `mvn package` producing `target/*.jar`. Any Spring Boot lesson in Track C is enough.

## The intuition

Think of a Dockerfile as a recipe card that a very literal cook follows from top to bottom. The first line names the starting ingredients (the base image). Each following line either adds something to the dish (copy files, install packages) or writes a note on the card for later (set an environment variable, say which user to run as, say how to start). The cook photographs the dish after every step that changes it. Those photographs are **layers**.

The photographs are the clever part. Next time you ask for the same recipe, the cook checks each step: "same instruction, same inputs as last time?" If yes, the cook reuses the photograph instead of cooking again. The first step whose inputs changed, and every step after it, must be redone. This is why the *order* of the recipe matters so much, and it is where the analogy stops working: a real cook could redo only the changed step, but Docker must redo everything after it, because each layer is stored as a difference on top of the one before.

## Dockerfile Syntax {#c14-dockerfile-syntax}

**Dockerfile syntax** is the small instruction language that `docker build` reads. Each instruction is a keyword (written in upper case by convention) followed by arguments. Lines starting with `#` are comments, and a backslash at the end of a line continues it on the next line. The file is normally called `Dockerfile` and sits at the root of the project; `docker build -f other.Dockerfile .` picks another name.

Here is a complete Dockerfile for a Spring Boot service whose JAR was already built by `mvn package`. Every instruction in it is explained below.

```dockerfile title="Dockerfile"
# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jre-alpine

ARG APP_VERSION=dev
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0" \
    APP_VERSION=${APP_VERSION}

RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app
COPY --chown=app:app target/checkout-api.jar app.jar

USER 10001
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=40s --retries=3 \
  CMD wget -qO- http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
```

### Build-time instructions

**`FROM`** chooses the base image that every later instruction builds on. It must be the first instruction, apart from parser directives, comments and `ARG`s used in the `FROM` line itself. `eclipse-temurin:21-jre-alpine` is the Eclipse Temurin Java 21 runtime on Alpine Linux. A file can contain several `FROM` lines; each starts a new **stage**, which is the subject of [[c14-multi-stage]].

The first line, `# syntax=docker/dockerfile:1`, is a **parser directive**, not a comment. It tells BuildKit (the build engine behind `docker build` since Docker 23) to use the latest stable version 1 of the Dockerfile frontend, which unlocks features such as `RUN --mount`. It only works as the very first line.

**`ARG`** declares a **build argument**: a variable that exists only while the image is being built, set with `docker build --build-arg APP_VERSION=1.4.2 .`. **`ENV`** sets an environment variable that is stored in the image and present in every container started from it. The example copies the build argument into an environment variable so the running app can read its own version. The distinction matters for security: `ARG` values are not in the container's environment, but they can still appear in `docker history`, so neither `ARG` nor `ENV` is a safe place for a password.

**`RUN`** executes a command inside the image being built and saves the resulting file-system changes as a new layer. Installing packages and creating users happen here. It runs at *build* time, once; it has nothing to do with what happens when the container starts.

**`WORKDIR`** sets the current directory for the instructions that follow and for the running container, creating it if needed. Prefer it over `RUN cd /app`, which only changes the directory for that one `RUN` shell.

**`COPY`** copies files from the **build context** (the directory you passed to `docker build`, explained in the next section) into the image. `--chown=app:app` sets the owner as it copies, which avoids a separate `RUN chown` that would duplicate the files in another layer. **`ADD`** does the same but can also download URLs and auto-extract local tar archives; that extra magic makes it harder to review, so use `COPY` unless you need those features.

### Metadata instructions

Several instructions change no files at all; they record settings in the image's configuration.

**`USER`** sets the user (and optionally group) for later `RUN` instructions and for the running container. **`EXPOSE`** documents which port the process listens on. It does **not** make the port reachable from the host — that happens only when you run the container with `-p`, as [[c14-port-publishing]] explains. **`LABEL`** adds key-value metadata such as `org.opencontainers.image.source`.

**`HEALTHCHECK`** tells the Docker engine how to test whether the process is healthy. Docker runs the command every `--interval`; if it fails `--retries` times in a row, the container is marked `unhealthy` in `docker ps`. Failures during `--start-period` do not count, which gives a JVM time to start. The command runs *inside* the container, so the tool it uses (`wget` here, which Alpine's BusyBox provides) must exist in the image. Docker marks the container unhealthy but does not restart it by itself; Docker Compose and Swarm can act on the status. Kubernetes ignores the Dockerfile `HEALTHCHECK` entirely and uses its own liveness and readiness probes, so on Kubernetes define probes in the pod spec. See [[c12-health-checks]] for what a health endpoint should check.

### ENTRYPOINT, CMD and the two forms

**`ENTRYPOINT`** is the executable the container runs. **`CMD`** supplies default arguments, or the whole default command when there is no `ENTRYPOINT`. Arguments after the image name in `docker run` replace `CMD` but not `ENTRYPOINT`:

| Dockerfile | `docker run img` runs | `docker run img --debug` runs |
|---|---|---|
| `ENTRYPOINT ["java","-jar","app.jar"]` | `java -jar app.jar` | `java -jar app.jar --debug` |
| `CMD ["java","-jar","app.jar"]` | `java -jar app.jar` | `--debug` (fails: not a command) |
| `ENTRYPOINT ["java","-jar","app.jar"]` + `CMD ["--spring.profiles.active=prod"]` | `java -jar app.jar --spring.profiles.active=prod` | `java -jar app.jar --debug` |

Both instructions can be written in two forms. The **exec form** is a JSON array — `["java", "-jar", "app.jar"]` with double quotes — and Docker starts that program directly. The **shell form** is a plain string — `java -jar app.jar` — and Docker runs it as `/bin/sh -c "java -jar app.jar"`.

The difference shows up when the container is stopped. `docker stop` sends `SIGTERM` to the container's **PID 1** (the first process), waits 10 seconds by default, then sends `SIGKILL`. With exec form, PID 1 is `java`, which receives `SIGTERM` and runs its shutdown hooks: Spring Boot finishes in-flight requests and closes connection pools. With shell form, PID 1 can be `sh`. A shell running as PID 1 does not forward `SIGTERM` to its child, so Java never hears it, sits there for 10 seconds, and is then killed without cleanup. Whether it happens depends on the shell and the command: some shells replace themselves with a single simple command, but add a second command or a pipe and the shell stays as PID 1. That inconsistency is exactly why the bug slips through testing.

You can see what a JVM does with `SIGTERM` without Docker. This program registers a shutdown hook, the same mechanism Spring Boot uses for graceful shutdown:

```java title="Main.java"
public class Main {
    public static void main(String[] args) throws InterruptedException {
        Runtime.getRuntime().addShutdownHook(new Thread(() ->
            System.out.println("SIGTERM received: closing connections, finishing requests")));
        System.out.println("Server started, pid " + ProcessHandle.current().pid());
        Thread.sleep(60_000); // stands in for a server that runs until stopped
    }
}
```

Run it in a terminal and, from another terminal, `kill -TERM <pid>`. The hook runs and the process exits with status 143 (128 + signal 15):

```output
Server started, pid 19419
SIGTERM received: closing connections, finishing requests
```

(The pid differs on every run. In the browser Run panel there is no way to send a signal, so the hook line appears only when run locally.) If `SIGKILL` arrived instead, the second line would never print. In a container that is the difference between exec form and a shell-form `ENTRYPOINT` whose shell swallows the signal. [[c14-signals-graceful-stop]] covers signals in depth.

> [!MISTAKE] Single quotes in exec form
> `ENTRYPOINT ['java', '-jar', 'app.jar']` is not valid JSON, so Docker silently treats the whole line as shell form. Exec form needs double quotes.

If you need a shell for variable expansion at start-up, end the script with `exec java ...` so Java replaces the shell and becomes PID 1, or run a small init such as `docker run --init`, which forwards signals.

## .dockerignore & Build Context {#c14-dockerignore}

The **build context** is the set of files `docker build` may read. When you run `docker build -t checkout-api .`, the final `.` is the context: the current directory and everything under it. `COPY` and `ADD` can only read files from the context — `COPY ../secrets.txt .` fails — and the client sends the context to the builder, which may be a different machine (a remote BuildKit or a CI runner).

A **`.dockerignore`** file in the root of the context lists paths to leave out, much like `.gitignore`. It exists for three separate reasons.

First, **speed**. A Java project directory often contains `.git` history, `target/` from earlier builds, IDE folders and local logs, easily hundreds of megabytes. The older builder uploaded the whole context before running the first instruction. BuildKit transfers only the files that instructions actually reference, but anything matched by `COPY . .` is still sent, and an ignored file never is.

Second, **cache stability**. For `COPY` and `ADD`, Docker decides whether the layer cache is valid by checksumming the copied files. If `COPY . .` includes `target/` or `.git`, then every commit or local build changes a file in the copy, invalidates that layer, and forces every later step to rerun. Ignoring those paths means the cache only breaks when source code actually changes.

Third, **secrets**. `COPY . .` copies whatever is in the directory, including a `.env` file with real credentials or a developer's `~/.m2/settings.xml` copied in for convenience. Once copied, the file is in a layer forever, and anyone who can pull the image can extract it — deleting it in a later `RUN rm` only hides it from the final view. The ignore file is the cheapest guard against that.

```text title=".dockerignore"
# Version control and editor state
.git
.idea
.vscode
*.iml

# Build output: the Dockerfile builds or copies exactly what it needs
target/
!target/checkout-api.jar

# Local configuration and secrets never belong in an image
.env
*.pem
**/application-local.yml

# Docker files themselves
Dockerfile
.dockerignore
```

The rules use Go's file-path matching with two additions. `**` matches any number of directories, so `**/application-local.yml` matches the file at any depth. A line starting with `!` is an **exception** that re-includes something an earlier line excluded; order matters, so the later line wins. Here everything in `target/` is ignored except the one JAR this Dockerfile copies. Ignoring `Dockerfile` and `.dockerignore` is safe: the builder still reads them, they just are not copyable into the image.

With BuildKit you can also place an ignore file next to a specific Dockerfile, named `<dockerfile-name>.dockerignore` (for example `api.Dockerfile.dockerignore`), which takes precedence over the root one. This helps in a monorepo where several images build from the same context.

> [!TIP] Check what is actually in the context
> If a build is slow or an image is mysteriously large, build a throwaway image whose only instructions are `FROM busybox`, `COPY . /ctx` and `RUN find /ctx -maxdepth 2`. The listing shows exactly what your `.dockerignore` lets through.

## Image Size & Layer Best Practices {#c14-image-best-practices}

**Image best practices** are the habits that keep images small, quick to rebuild and easy to trust. Size matters more than it first appears: every node that runs your service must pull the image before starting it, so an 800 MB image slows down scaling out, rolling deployments and recovery after a node failure. Every package in the image is also something a vulnerability scanner can flag and an attacker could use.

### How layers and the cache work

Each `RUN`, `COPY` and `ADD` creates a layer: a tar archive of the files that step added, changed or deleted. Metadata instructions such as `ENV`, `EXPOSE` and `USER` add no file-system layer. The final image is all layers stacked, and its size is roughly the sum of the layers.

Two consequences follow. First, **deleting a file in a later layer does not shrink the image**. If one `RUN` downloads a 200 MB archive and the next `RUN` deletes it, the first layer still contains it; the second only records "this path is gone". Cleanup must happen in the *same* `RUN` as the download.

Second, **the cache is invalidated from the first changed step downwards**. For `RUN`, the cache key is essentially the command text plus the parent layer; for `COPY`, it is the checksum of the copied files. Once one step misses, all later steps run again.

### Ordering for the cache

The classic Java mistake is copying the whole project before downloading dependencies:

```dockerfile title="Slow: any source change re-downloads every dependency"
FROM maven:3.9-eclipse-temurin-21
WORKDIR /src
COPY . .
RUN mvn -B package -DskipTests
```

Editing one controller changes a file under `COPY . .`, so that layer misses and `mvn package` runs from scratch, downloading every dependency again. Reordering so the rarely changing input (`pom.xml`) is copied first lets the dependency layer be reused:

```dockerfile title="Fast: dependencies cached until pom.xml changes"
FROM maven:3.9-eclipse-temurin-21
WORKDIR /src
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B -o package -DskipTests
```

Now a source edit invalidates only the last two steps. `dependency:go-offline` does not catch every plugin Maven may need later, which is why many teams combine it with, or replace it by, a BuildKit cache mount: `RUN --mount=type=cache,target=/root/.m2 mvn -B package -DskipTests` keeps the local Maven repository between builds without putting it in any layer. Both techniques belong in the build stage of a [[c14-multi-stage]] Dockerfile, so the Maven image never ships to production.

### Keeping layers small

When you must install operating-system packages, install, use and clean in one `RUN`:

```dockerfile title="One RUN: the package index never lands in a layer"
RUN apt-get update \
 && apt-get install -y --no-install-recommends curl ca-certificates \
 && rm -rf /var/lib/apt/lists/*
```

`--no-install-recommends` avoids optional extras, and removing `/var/lib/apt/lists` in the same step keeps tens of megabytes of package metadata out of the layer. Splitting `apt-get update` into its own `RUN` also causes a subtle bug: that layer gets cached, so months later `apt-get install` runs against a stale index.

### Choosing a base image

The base image is usually the largest single decision. A full JDK image contains the compiler and tools your service does not need at run time; a JRE image drops them; Alpine-based images use musl libc and BusyBox for a very small userland; **distroless** images (such as `gcr.io/distroless/java21-debian12`) contain the Java runtime and almost nothing else — no shell, no package manager. Smaller bases mean fewer scanner findings, but a shell-less image is harder to debug with `docker exec`. Pin the base to a specific version tag, and for fully reproducible builds to a digest (see [[c14-image-digests]]), so a rebuild next month does not silently pick up a different Java.

Finally, **one process per container** and **no build tools in the runtime image**. The second rule is exactly what multi-stage builds automate.

### JVM memory in containers

Since JDK 10 (and 8u191) the JVM detects the container's memory and CPU limits by default; there is no need to pass `-XX:+UseContainerSupport`. What still needs setting is how much of that limit the heap may use. The default maximum heap is a quarter of the available memory, which wastes most of a 1 GB container. Setting `JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0"` lets the heap use three quarters and leaves room for metaspace, thread stacks and direct buffers. Using `JAVA_TOOL_OPTIONS` rather than editing `ENTRYPOINT` means operators can override it with `-e` at run time.

## Non-Root USER & Secure Defaults {#c14-non-root-user}

By default a container's process runs as **root** — user ID 0. Container isolation means this root is restricted (Linux namespaces and a reduced capability set), but it is still the same user ID 0 the host kernel knows. If an attacker exploits your application, being root inside the container lets them read and modify every file in it, install tools, and — combined with a kernel bug, a mounted Docker socket or a misconfigured volume — escape to the host with root privileges. Running as an ordinary, unprivileged user removes a whole class of escalation paths at almost no cost. That is why Kubernetes policies, many platform teams and most image scanners flag images that run as root.

### Creating and switching to a user

The pattern is: create a dedicated user with a fixed numeric ID, give it ownership of only the files it needs, then switch to it with `USER` before `ENTRYPOINT`.

```dockerfile title="Alpine base"
RUN addgroup -S -g 10001 app && adduser -S -u 10001 -G app app
WORKDIR /app
COPY --chown=app:app target/checkout-api.jar app.jar
USER 10001
```

```dockerfile title="Debian or Ubuntu base"
RUN groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --no-create-home app
WORKDIR /app
COPY --chown=app:app target/checkout-api.jar app.jar
USER 10001
```

Alpine uses BusyBox's `addgroup`/`adduser`, where `-S` means a system account; Debian-family images use `groupadd`/`useradd`. Three details are deliberate.

The **numeric ID in `USER`** lets Kubernetes verify the policy. A pod with `runAsNonRoot: true` refuses to start an image whose user is a name like `app`, because the kubelet cannot tell whether that name maps to 0; with `USER 10001` it can. A high UID also avoids colliding with real users on the host.

**`--chown` on `COPY`** makes the JAR owned by the app user without a separate `RUN chown`, which would copy the file into a new layer and double its size. In fact the process only needs to *read* the JAR, so leaving it owned by root (the default) is even stricter; use `--chown` only for directories the app must write, such as a temp or upload folder.

**`USER` comes after the `RUN`s that need root**, such as package installs. Everything after `USER` — later `RUN`s and the container process — runs as that user.

Distroless images ship a ready-made `nonroot` user (UID 65532); use a `:nonroot` tag or `USER 65532`. Paketo buildpacks also run as non-root by default (see [[c14-jib-buildpacks]]).

### Secure defaults beyond USER

Running as non-root is the most important default, but a few others belong in the same review:

- **Bind to a non-privileged port** such as 8080. Your process should not need extra privileges to listen.
- **Never put secrets in the image.** Not in `ENV`, not in `ARG`, not via `COPY .env`. Inject them at run time from the orchestrator's secret store. If a build itself needs a credential (a private Maven repository), use a BuildKit secret mount, which exposes the file only during that one `RUN` and never writes it into a layer: `RUN --mount=type=secret,id=maven_settings,target=/root/.m2/settings.xml mvn -B package`, built with `docker build --secret id=maven_settings,src=$HOME/.m2/settings.xml .`.
- **Pin and verify what you download.** `curl https://example.com/install.sh | bash` runs whatever the server returns today. Prefer packages from the distribution, or download a pinned version and check its checksum.
- **Reduce privileges at run time too.** `docker run --read-only --cap-drop ALL --security-opt no-new-privileges` (or the Kubernetes `securityContext` equivalents) makes the root file system read-only, drops Linux capabilities the app does not need, and prevents a process from gaining privileges through setuid binaries. A Spring Boot app with a read-only root needs a writable `/tmp`, for example `--tmpfs /tmp`.

[[c14-docker-security-practices]] and [[c14-image-scanning]] continue from here.

## How a build runs internally

When you run `docker build -t checkout-api:1.4.2 .`, the client collects the build context (applying `.dockerignore`) and hands it, with the Dockerfile, to BuildKit. BuildKit parses the Dockerfile into a graph of steps. For each step it computes a cache key from the parent layer and the step's inputs — the command text for `RUN`, file checksums for `COPY`. On a hit it reuses the stored layer; on a miss it starts a temporary container from the parent layer, runs the step, and snapshots the changed files as a new layer.

```mermaid title="Cache decisions during a rebuild after a source change"
flowchart TD
  A["FROM maven:3.9-eclipse-temurin-21"] --> B["COPY pom.xml (unchanged: cache hit)"]
  B --> C["RUN mvn dependency:go-offline (cache hit)"]
  C --> D["COPY src (checksum changed: miss)"]
  D --> E["RUN mvn package (must rerun)"]
```

Because steps form a graph rather than a strict list, BuildKit can run independent stages in parallel and skip stages the target does not need. When the last step finishes, BuildKit writes the image configuration (environment, user, entrypoint, exposed ports, health check) and tags the result.

## In real systems

In most teams the Dockerfile is built in CI on every merge, tagged with the commit SHA, scanned, and pushed to a registry; deployments then reference the immutable tag or digest (see [[c14-docker-in-pipeline]] and [[c14-immutable-artifacts]]). Platform teams often publish a shared base image with the approved JRE, certificates and non-root user, and service Dockerfiles start `FROM` it. Linters such as Hadolint run in the pipeline and fail on shell-form `ENTRYPOINT`, missing `--no-install-recommends` or `latest` tags.

Some teams skip Dockerfiles for plain JVM services and let Jib or Cloud Native Buildpacks produce the image (see [[c14-jib-buildpacks]]). A Dockerfile remains the choice when you need full control of the operating-system layer, native libraries, or non-Java tooling.

## Common mistakes

- **Running as root.** No `USER` means UID 0. Add a numeric non-root user.
- **Secrets in `ENV`, `ARG` or a copied `.env`.** They are readable from the image forever. Inject at run time; use secret mounts at build time.
- **Shell-form `ENTRYPOINT`.** Java may never receive `SIGTERM`, so every deploy kills requests mid-flight. Use exec form.
- **Believing `EXPOSE` publishes a port.** It is documentation; `-p` publishes.
- **`COPY . .` before resolving dependencies.** Every code change re-downloads the world. Copy the build file first.
- **No `.dockerignore`.** Slow builds, broken caching and leaked files.
- **Cleaning up in a separate `RUN`.** The earlier layer still holds the data.
- **A health check that needs a missing tool.** `curl` is not in Alpine's base or in distroless images; the check fails forever and the container is reported unhealthy.

## Interview perspective

**"Write a production Dockerfile for a Spring Boot service."** A strong answer starts from a pinned JRE or distroless base, copies only the built JAR (ideally from a build stage), creates a numeric non-root user, sets a memory percentage, declares `EXPOSE 8080`, and uses exec-form `ENTRYPOINT`. Mention `.dockerignore` and that secrets come from the runtime environment.

**"What is the difference between `CMD` and `ENTRYPOINT`?"** `ENTRYPOINT` is the fixed executable; `CMD` gives default arguments that `docker run` arguments replace. Then raise exec versus shell form and its effect on PID 1 and signals — that follow-up is usually where the interviewer is heading.

**"Why is my image 900 MB?"** Walk through the base image, build tools in the runtime image, caches left in layers, and files pulled in by a broad `COPY`. `docker history <image>` shows the size of each layer, which turns guessing into measurement.

**"Dockerfile `HEALTHCHECK` versus Kubernetes probes?"** The former is evaluated by the Docker engine and used by Compose and Swarm; Kubernetes ignores it and uses liveness and readiness probes from the pod spec.

## Practice

1. Take any Spring Boot project and write a single-stage Dockerfile that copies a prebuilt JAR. Build it, then run `docker history` and note which layer is largest.
2. Add a `.dockerignore`. Change one source file, rebuild, and confirm from the build output which steps were `CACHED`.
3. Switch `ENTRYPOINT` to shell form and run `docker stop` with `time`. Compare how long it takes and whether your shutdown log line appears, then switch back.
4. Add a non-root user and run `docker run --rm <image> id` to confirm the UID.

```quiz
Q: A Dockerfile ends with `ENTRYPOINT java -jar app.jar`. Deployments drop in-flight requests. What is the most likely cause?
- [ ] The JVM ignores SIGTERM unless `-Xrs` is set
- [x] Shell form makes `/bin/sh` PID 1, so `SIGTERM` may never reach Java and it is killed after the grace period
- [ ] `ENTRYPOINT` cannot be used without a `CMD`
- [ ] Docker sends `SIGKILL` first and `SIGTERM` only if the container is still running
> Shell form runs the command under `sh -c`. A shell as PID 1 does not forward signals to its child, so Java keeps running until `docker stop` gives up and sends `SIGKILL`, skipping shutdown hooks. Docker sends `SIGTERM` first, and the JVM handles it by default; `-Xrs` would reduce signal handling, not enable it.
```

```quiz
Q: A `RUN` downloads a 300 MB file and the next `RUN` deletes it. How does this affect image size?
- [ ] The image shrinks back because the file is gone in the final file system
- [x] The image still carries the 300 MB, because the earlier layer contains the file
- [ ] Docker automatically squashes adjacent `RUN` layers
- [ ] The size depends on whether `.dockerignore` lists the file
> Layers are stacked archives. The second layer only records a deletion; the first still stores the bytes. Download and delete in one `RUN`. `.dockerignore` affects the build context, not files created during the build.
```

```quiz
Q: Why should `USER` use a numeric UID such as `10001` instead of a name?
- [ ] Names are not allowed in the `USER` instruction
- [ ] Numeric users get extra Linux capabilities
- [x] Kubernetes `runAsNonRoot` can only verify that a numeric user is not 0
- [ ] Numeric users make the image smaller
> A name could map to UID 0 inside the image, and the kubelet does not read the image's `/etc/passwd` to check, so it rejects named users under `runAsNonRoot`. A number is verifiable. Names are valid syntax, and the choice has no effect on capabilities or size.
```

## Quick revision {#quick-revision}

- `FROM` base → `ARG`/`ENV` → `RUN` installs → `WORKDIR` → `COPY` → `USER` → `EXPOSE` → `HEALTHCHECK` → `ENTRYPOINT`/`CMD`.
- `RUN`, `COPY`, `ADD` create layers; `ENV`, `USER`, `EXPOSE`, `CMD` are metadata.
- `ARG` = build time only; `ENV` = baked into image and container. Neither is for secrets.
- `ENTRYPOINT` = executable; `CMD` = default args, replaced by `docker run` args.
- Exec form `["java","-jar","app.jar"]` → Java is PID 1 and gets `SIGTERM`; shell form → `sh` may swallow it.
- `EXPOSE` documents; `-p` publishes.
- Build context = directory sent to the builder; `.dockerignore` excludes `.git`, `target/`, `.env`; `!` re-includes; `**` matches any depth.
- Cache misses cascade downward: copy `pom.xml`, resolve deps, then copy `src`.
- Clean up in the same `RUN` as the download; separate deletion does not shrink.
- Non-root: create user with fixed UID, `USER 10001`, read-only JAR, port above 1024.
- Secrets at build time: `RUN --mount=type=secret`. At run time: orchestrator secrets.
- JVM detects container limits by default (JDK 10+); set `-XX:MaxRAMPercentage`.
- Kubernetes ignores Dockerfile `HEALTHCHECK`.

## Key takeaways {#key-takeaways}

- A Dockerfile is a reviewed, versioned recipe that makes every build of the image identical.
- Instruction order is a performance decision, because a cache miss forces every later step to rerun.
- What enters the build context and what lands in a layer is permanent; `.dockerignore` and single-step cleanup keep both small and secret-free.
- Exec-form `ENTRYPOINT` is what lets a Java service shut down gracefully.
- A numeric non-root user, a minimal pinned base and no baked-in secrets are the secure default, not an extra.
- The next step is [[c14-multi-stage]], which keeps the build tools out of the runtime image altogether.
