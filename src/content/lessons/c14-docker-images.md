---
summary: A Docker image is the immutable, layered artifact you build once and run everywhere. This lesson explains what an image is made of, how layers and the build cache make builds fast or slow, how registries such as Docker Hub, ECR and Harbor store and share images, how names, tags and pushes work, and why production should deploy by digest instead of :latest.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what an image contains — layers, a config object and a manifest — and how a container uses it
  - Order Dockerfile instructions so the build cache reuses expensive layers, and predict which steps a change invalidates
  - Choose between Docker Hub, a cloud registry such as ECR and a self-hosted registry such as Harbor, and authenticate to them
  - Name, tag, push and pull images using a versioning scheme that supports traceability and rollback
  - Distinguish tags from digests and pin production deployments and base images to digests
---

## Introduction

In [[c14-containers]] you ran a container from an image. This lesson opens the image up. The questions it answers come straight from daily work: why does changing one line of Java rebuild the whole Maven dependency download? Why does pushing a 400 MB image sometimes upload only 2 MB? Where should the company's images live, and who may pull them? And why did production start running a different version when nobody deployed anything?

A **Docker image** is a read-only, layered filesystem plus a small configuration document saying how to run it: which command, which user, which environment defaults, which working directory. It is **immutable**: once built, its content never changes, and its identity is a cryptographic hash of that content, called a **digest**. Human-friendly names such as `orders-service:1.4.0` are **tags** — movable labels pointing at a digest. Images are stored and shared through **registries**.

These details matter because the image is the artifact that DevOps pipelines build once and promote unchanged ([[c14-docker-for-devops]]). Fast builds depend on understanding layers and the cache; secure supply chains depend on registries and scanning; reproducible deploys and rollbacks depend on the difference between a tag and a digest.

## Before you start

- **Containers and Docker basics** — what an image and a container are and the basic `docker` commands. See [[c14-containers]] and [[c14-docker-commands]].
- **Docker architecture** — the CLI talks to a daemon, which pulls from registries. See [[c14-docker-architecture]].
- **Hashing** — a cryptographic hash such as SHA-256 maps any content to a fixed-size value, and changing one byte changes the hash completely.
- **Semantic versioning** — `MAJOR.MINOR.PATCH` version numbers, used for tags.

## The intuition: a stack of transparent sheets

Imagine an overhead projector with a stack of transparent sheets. The bottom sheet draws a base operating system. The next adds a Java runtime. The next adds your dependencies, and the top sheet adds your application JAR. Looking down through the stack, you see one combined picture: a filesystem with all of it. Many images can share the same bottom sheets — fifty services built on the same JRE image store that JRE once on a machine. Changing the top sheet does not require redrawing the ones below it.

Each sheet is also sealed with a fingerprint of its contents, and the whole stack has a fingerprint computed from the sheets' fingerprints. That stack fingerprint is the image's digest. A tag is a sticky note with a name on it; you can peel it off and stick it on a different stack at any time. The analogy's limit: a later sheet cannot erase ink from an earlier one. It can only cover it — which is exactly why deleting a file in a later layer does not make an image smaller.

## What an image is made of

An image as stored in a registry has three kinds of parts, all addressed by their SHA-256 digests:

- **Layers** — compressed tar archives of filesystem changes. Each layer records files added or changed, and deletions as special marker files called **whiteouts**.
- **The config object** — a JSON document holding the runtime settings (`Entrypoint`, `Cmd`, `Env`, `WorkingDir`, `User`, `ExposedPorts`), the ordered list of layer content hashes, and the build history. It is not a layer and has no files.
- **The manifest** — a small JSON document listing the config's digest and each layer's digest and size. **The image's digest is the SHA-256 of its manifest.** Because the manifest contains the digests of everything else, changing any byte of any layer changes the image digest.

For images published for several CPU architectures, there is one more level: an **image index** (also called a manifest list) that points to one manifest per platform, such as `linux/amd64` and `linux/arm64`. When you pull `eclipse-temurin:21-jre`, the daemon reads the index and picks the manifest matching its own platform. This is how one name serves both Intel servers and Apple Silicon laptops.

When a container starts, the storage driver (overlay2) stacks the image's layers read-only and adds a writable layer for that container. Reads come from the topmost layer that has the file. The first write to an existing file copies it up into the writable layer (**copy-on-write**). The image itself is never modified, which is why a hundred containers can share one image on disk.

```bash title="Looking inside an image"
docker image inspect orders-service:1.4.0 --format '{{json .Config.Entrypoint}} {{.Config.User}}'
docker image inspect orders-service:1.4.0 --format '{{len .RootFS.Layers}} layers'
docker history orders-service:1.4.0
```

`docker history` lists each instruction that built the image and the size it added; instructions such as `ENV`, `EXPOSE` and `ENTRYPOINT` show `0B` because they change only the config. Output depends on your image, so none is shown.

## Image Layers & Build Cache {#c14-image-layers-cache}

An **image layer** is the set of filesystem changes made by one build instruction. In a Dockerfile, `RUN`, `COPY` and `ADD` produce filesystem layers; the other instructions (`ENV`, `WORKDIR`, `USER`, `EXPOSE`, `CMD`, `ENTRYPOINT`, `LABEL`) only update the config. The **build cache** is Docker's memory of previous builds: for each instruction, if it can prove the result would be identical to a layer it already built, it reuses that layer instead of running the step again. Writing Dockerfiles that use the cache well is the single biggest lever on build time.

### How the cache decides

Docker's builder (**BuildKit**, the default since Docker Engine 23.0) walks the Dockerfile from top to bottom. A step can be reused only if the step before it was reused and:

- for `RUN`, the command string is the same (Docker does **not** look at what the command would download — `RUN apt-get update` is considered unchanged even if the package index changed);
- for `COPY` and `ADD`, the instruction is the same and the **content checksums** of the copied files are the same (modification times are ignored);
- for metadata instructions, the values are the same.

The rule that follows is the one to remember: **once one step misses the cache, every step after it is rebuilt**, because each layer is defined relative to the one below it.

### Ordering for the cache: a worked example

A first Dockerfile for a Maven project often looks like this:

```dockerfile title="Dockerfile (slow)"
FROM maven:3.9-eclipse-temurin-21
WORKDIR /build
COPY . .
RUN mvn -B package -DskipTests
```

Any change to any file — one line of Java, a README — changes the checksum of `COPY . .`, so that step misses the cache and `mvn package` reruns from scratch, downloading every dependency again. Dependencies change rarely and source changes constantly, so separate them:

```dockerfile title="Dockerfile (cache-friendly)"
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -B dependency:go-offline        # cached until pom.xml changes
COPY src ./src
RUN mvn -B package -DskipTests          # reruns on source changes only

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

Trace two builds. After editing a Java file, `FROM`, `WORKDIR`, `COPY pom.xml` and the dependency download all hit the cache; `COPY src` misses because a checksum changed, and only the compile step reruns. After adding a dependency to `pom.xml`, the cache misses one step earlier and dependencies download again, as they must. The second stage is a **multi-stage build** ([[c14-multi-stage]]): the final image starts from a small JRE base and receives only the JAR, so Maven, the JDK and the local repository never reach production.

| Change | First cache miss | Steps rerun |
|---|---|---|
| Edit `src/.../OrderService.java` | `COPY src ./src` | compile, final `COPY --from` |
| Add a dependency to `pom.xml` | `COPY pom.xml .` | dependency download, compile, final copy |
| Bump `FROM eclipse-temurin:21-jre` tag | final stage `FROM` | every step of the final stage |
| Edit `README.md` (excluded by `.dockerignore`) | none | nothing |

Three more practices make the cache reliable. A **`.dockerignore`** file keeps `target/`, `.git`, IDE files and local secrets out of the build context, so irrelevant changes do not invalidate `COPY` steps and the context upload stays small ([[c14-dockerignore]]). **Combine related package commands in one `RUN`** (`apt-get update && apt-get install -y curl && rm -rf /var/lib/apt/lists/*`), so the package index is never cached separately from the install that uses it. And BuildKit **cache mounts** (`RUN --mount=type=cache,target=/root/.m2 mvn ...`) keep Maven's repository between builds even when the step itself reruns. In CI, where each build may start on a clean machine, the cache must be exported and imported explicitly (`docker buildx build --cache-to/--cache-from`, see [[c14-pipeline-caching]]).

### Layers you cannot take back

Because layers only add, deleting a file in a later step hides it but does not remove its bytes:

```dockerfile title="Dockerfile (a secret that never leaves)"
COPY credentials.json /tmp/credentials.json
RUN ./setup.sh /tmp/credentials.json && rm /tmp/credentials.json
```

The `COPY` layer still contains `credentials.json`; anyone who pulls the image can extract that layer and read it. The `rm` in the next layer only adds a whiteout. The same applies to size: downloading a 300 MB archive in one `RUN` and deleting it in the next adds 300 MB to the image. Do the download, use and delete in a **single** `RUN`, use multi-stage builds, and pass build-time secrets with BuildKit secret mounts (`RUN --mount=type=secret,id=npmrc ...`), which are never written to a layer.

Image size is the sum of its unique layers, and layers are shared on disk and across pulls: if fifty services use the same `eclipse-temurin:21-jre` base, a node stores and downloads that base once.

## Docker Hub & Public Repositories {#c14-docker-hub}

**Docker Hub** (`hub.docker.com`) is Docker's public registry and the default one: when an image name has no registry host, Docker assumes `docker.io`. It hosts images in **repositories**, each holding many tags of one image. Most of the public software you run in containers — PostgreSQL, Redis, nginx, Eclipse Temurin — comes from it.

Image names on Docker Hub have two shapes. **Official images** have a single-part name such as `postgres` or `eclipse-temurin`; they are curated by Docker with the upstream projects, rebuilt regularly for security fixes, and stored under the hidden namespace `library/`, so `postgres:16` really means `docker.io/library/postgres:16`. Everyone else publishes under a namespace: `bitnami/redis`, `yourcompany/orders-service`. Docker also marks **Verified Publisher** images (from commercial vendors) and **Docker-Sponsored Open Source** images. Anyone can create an account and push to their own namespace, which is exactly why trust matters.

Using public images safely comes down to a few habits:

- **Prefer official or verified images**, and read the repository's documentation for which tags exist and what they contain (`21-jre`, `21-jdk`, `21-jre-alpine`).
- **Pin versions.** `postgres` without a tag means `postgres:latest`, which changes whenever upstream releases. Use at least a specific version, and for production base images a digest (see the last section).
- **Scan what you pull.** Public images contain packages with known vulnerabilities; scanners such as Trivy or Docker Scout report them ([[c14-image-scanning]]).
- **Watch typosquatting.** A repository called `postgress` or `eclipse-temurln` may be malicious.
- **Mind pull rate limits.** Docker Hub limits how many pulls anonymous and free accounts can make in a time window, and the limits have changed over time. CI systems pulling `maven` and `postgres` on every build can hit them and fail. Authenticate pulls (`docker login`), cache images in a pull-through cache or mirror, or copy the base images you depend on into your own registry.

Docker Hub can also host private repositories, and small teams sometimes use it that way. Larger organisations usually keep their own images in a registry close to where they run, which is the next topic.

## Private Registries (ECR / Harbor) {#c14-private-registries}

A **private registry** stores images that only authorised users and machines can pull or push. Companies need one because their service images contain proprietary code, because deploy targets should pull from a registry close to them (fast, cheap, not subject to public rate limits), and because a registry is a control point: it can scan images, refuse overwrites, and log who pulled what. All registries speak the same **OCI Distribution** HTTP API, so `docker push` and `docker pull` work the same against any of them; only authentication and features differ.

### Amazon ECR

**Amazon Elastic Container Registry (ECR)** is AWS's managed registry. An image name includes the account and region: `123456789012.dkr.ecr.eu-west-1.amazonaws.com/orders-service:1.4.0`. Access is controlled by IAM: a CI role gets permission to push to specific repositories, and ECS tasks or EKS nodes get permission to pull, so no long-lived registry passwords are needed on servers. Docker itself still needs a login token, which the AWS CLI provides for 12 hours:

```bash title="push to ECR"
aws ecr get-login-password --region eu-west-1 \
  | docker login --username AWS --password-stdin \
    123456789012.dkr.ecr.eu-west-1.amazonaws.com
docker tag orders-service:1.4.0 \
  123456789012.dkr.ecr.eu-west-1.amazonaws.com/orders-service:1.4.0
docker push 123456789012.dkr.ecr.eu-west-1.amazonaws.com/orders-service:1.4.0
```

The token is passed through standard input (`--password-stdin`) so it never appears in the process list or shell history. ECR features you will meet: **tag immutability** (a repository setting that rejects pushing a tag that already exists), **image scanning** on push, **lifecycle policies** that expire old or untagged images so storage does not grow forever, **pull-through cache** rules that mirror Docker Hub or other public registries, and cross-region replication. Google Artifact Registry, Azure Container Registry and GitHub Container Registry (`ghcr.io`) offer the same core.

### Harbor

**Harbor** is an open-source registry, a graduated Cloud Native Computing Foundation (CNCF) project, that you run yourself — on-premises or in your own Kubernetes cluster. Teams choose it when they cannot or do not want to depend on a cloud provider, or need one registry across several clouds. It adds features on top of a basic registry: **projects** with role-based access control and integration with LDAP or OIDC single sign-on, vulnerability scanning (Trivy built in), policies that block pulling images with critical vulnerabilities, image signing support, **replication** to and from other registries, proxy caches for Docker Hub, quotas and retention rules. The cost is operating it: storage, backups, upgrades, high availability and TLS certificates become your job.

### Choosing and using one

| Need | Typical choice |
|---|---|
| Workloads on AWS, IAM-based access, no operations | ECR |
| On-premises, air-gapped or multi-cloud, full control | Harbor |
| Open-source project, public images | Docker Hub or GitHub Container Registry |
| Code and images in one GitHub organisation | GitHub Container Registry |

Whichever you choose, treat the registry as production infrastructure: give CI a push-only identity scoped to its repositories, give runtime nodes pull-only access, store CI credentials in the pipeline's secret store ([[c14-pipeline-secrets]]), enable scanning and immutability, and set retention so that the images you might roll back to are kept and the rest expire.

## Push, Pull & Semantic Tagging {#c14-push-pull-tagging}

**Pushing** uploads an image to a registry; **pulling** downloads it; a **tag** is the human-readable name that says which image you mean. Together they are how an image built on one machine reaches another. A good **tagging scheme** decides whether you can answer "what is running in production, and what code is it?" and whether you can roll back in a minute.

### Anatomy of an image reference

```text
registry.example.com:5000/payments/orders-service:1.4.0
└──── registry host ────┘ └─ namespace/repository ─┘ └tag┘
```

Missing parts get defaults: no registry means `docker.io`, a single-part repository on Docker Hub means `library/`, and no tag means `latest`. So `nginx` is `docker.io/library/nginx:latest`. `docker tag` adds another name to an existing image without copying anything — it is a pointer — and an image can carry many tags at once.

### What push and pull transfer

`docker push` uploads the image's layers, then its config, then the manifest, and finally sets the tag to point at that manifest. Before uploading each layer it asks the registry whether a blob with that digest already exists; if so, it skips it. This is why pushing a new version of a service often uploads only the few-megabyte JAR layer: the base image and dependency layers are already there. `docker pull` does the reverse: it resolves the tag to a manifest, then downloads only the layers missing locally. Typical push output looks like this (digests shortened, values differ per image):

```output
The push refers to repository [registry.example.com/payments/orders-service]
5f70bf18a086: Pushed
a1b2c3d4e5f6: Layer already exists
0f1e2d3c4b5a: Layer already exists
1.4.0: digest: sha256:9b2c...e41f size: 1574
```

The last line is important: the registry reports the **digest** of what you pushed. Recording it in the pipeline gives you an exact, immutable reference to deploy.

### A tagging scheme that works

**Semantic versioning** (`MAJOR.MINOR.PATCH`) communicates the size of a change: patch for fixes, minor for compatible features, major for breaking changes. Teams commonly apply several tags to one build:

```bash title="tag one build several ways"
IMAGE=registry.example.com/payments/orders-service
SHA=$(git rev-parse --short HEAD)
docker build -t "$IMAGE:1.4.0" -t "$IMAGE:1.4" -t "$IMAGE:sha-$SHA" .
docker push --all-tags "$IMAGE"
```

| Tag | Moves? | Purpose |
|---|---|---|
| `1.4.0` | Should never move | The release; what changelogs and rollbacks refer to |
| `1.4`, `1` | Moves to the newest patch / minor | Convenience for consumers who accept updates (common for base images) |
| `sha-3f9c2ab` | Never moves | Traces an image to the exact commit; useful for builds that are not releases |
| `main`, `latest` | Moves on every build | Convenience for development only |

Two rules keep this honest. **Never re-push an existing release tag** with different content — enable tag immutability in the registry so it is impossible, not just discouraged. And **keep old versions** for as long as you might roll back; a lifecycle policy that deletes everything older than a week will eventually delete the version you need at 3 a.m.

`docker commit`, which snapshots a running container into an image, sometimes appears in tutorials. It produces images with no Dockerfile and no record of how they were made; production images should come only from Dockerfiles built by CI.

## Digests vs :latest in Production {#c14-image-digests}

An image **digest** is the SHA-256 hash of the image's manifest, written `sha256:` followed by 64 hex characters. Because the manifest lists the digests of the config and every layer, the digest identifies the image's exact content: **the same digest always means the same bytes**. A tag, including `latest`, is only a pointer that can be moved to a different digest at any time. Production systems should deploy by digest, or at least by an immutable tag resolved to a digest, never by `:latest`.

### Why :latest fails in production

`latest` is not "the newest version". It is just the default tag name, applied whenever someone builds or pushes without a tag. Using it in a deployment causes concrete failures:

- **Drift between machines.** A Kubernetes node pulls `orders:latest` when a pod is scheduled. If someone pushed a new `latest` in between, two pods of the same Deployment run different code, and the bug that appears "sometimes" is really "on some nodes".
- **Changes nobody deployed.** A node replacement or autoscaling event pulls the current `latest`, shipping code that never went through the release process.
- **No reliable rollback.** "Roll back to the previous `latest`" has no meaning once the tag has moved.
- **Unanswerable audits.** "What exactly ran in production at 14:05 yesterday?" requires an immutable identifier.

Kubernetes adds one more trap: for images tagged `:latest` (or untagged), the default `imagePullPolicy` is `Always`; for other tags it is `IfNotPresent`, so a node that already has a re-pushed mutable tag such as `1.4` keeps running the old content.

### Deploying by digest

A reference can carry a digest instead of, or alongside, a tag. With both, the tag is ignored for pulling and serves only as a label for humans:

```yaml title="deployment.yaml (excerpt)"
containers:
  - name: orders
    image: registry.example.com/payments/orders-service:1.4.0@sha256:9b2c4f0e...e41f
```

(The digest is shortened here for readability; a real one has 64 hex characters.) Pipelines obtain the digest from the push output, from `docker buildx build --metadata-file`, or by asking the registry: `docker buildx imagetools inspect registry.example.com/payments/orders-service:1.4.0` prints the digest of the index or manifest the tag currently points to, and `docker image inspect --format '{{index .RepoDigests 0}}'` shows it for a pulled image. Promotion from staging to production then means "deploy the digest that passed staging", which guarantees the bytes are identical.

For multi-architecture images, note which digest you have: the **index** digest covers all platforms and lets each node pick its own; a **platform manifest** digest pins one architecture. Deploying the index digest is usually what you want.

### Pinning base images

The same reasoning applies to the `FROM` line. `FROM eclipse-temurin:21-jre` resolves to whatever that tag points to at build time, so two builds of the same commit a month apart can contain different JRE patch versions and OS packages. Pinning with `FROM eclipse-temurin:21-jre@sha256:...` makes builds reproducible and protects against a compromised or broken upstream push. The cost is that pinned images stop receiving security fixes automatically, so pair pinning with a bot (Dependabot or Renovate) that opens pull requests to bump the digest, and a scanner that flags stale bases. That combination gives you both: reproducible builds and timely patches, each change reviewed and tested.

```mermaid title="Tag versus digest"
flowchart LR
    T1["orders:1.4.0"] --> D1["sha256:9b2c... (manifest)"]
    T2["orders:latest"] -->|"moved by next push"| D2["sha256:41aa... (manifest)"]
    D1 --> L1["config + layers"]
    D2 --> L2["config + layers"]
```

## In real systems

A typical release flow ties the sections together. CI builds the image with a cache-friendly multi-stage Dockerfile, importing the build cache from the registry so most layers are reused. It tags the image `1.4.0` and `sha-3f9c2ab`, pushes to ECR (where tag immutability is on and a scan runs on push), and writes the returned digest into the deployment manifest in a Git repository. Staging deploys that digest; after tests pass, the same digest is promoted to production. A lifecycle policy keeps the last fifty release images and deletes untagged images after a week. Renovate bumps the pinned `eclipse-temurin` digest every week, which rebuilds every service with the latest security patches through the same pipeline. Rolling back is redeploying the previous digest.

## Trade-offs and alternatives

Layered images give cheap rebuilds, deduplicated storage and incremental pushes, at the cost of rules you must follow (ordering, single-`RUN` cleanup, no secrets in layers). Tags are readable but mutable; digests are exact but unreadable — use both, digests for machines and tags for people. Cloud registries remove operational work but tie you to a provider; self-hosted Harbor gives control at the cost of running it. Tools such as **Jib** and **Cloud Native Buildpacks** build Java images without a Dockerfile, producing well-layered images (dependencies, resources and classes in separate layers) automatically ([[c14-jib-buildpacks]]). For a configuration-only change, prefer changing environment variables or mounted files over rebuilding the image ([[c14-env-vars]]).

## Common mistakes

> [!MISTAKE] `COPY . .` before installing dependencies
> Every source change invalidates the copy and every step after it, so dependencies download on every build. Copy the dependency manifest (`pom.xml`, `package.json`) first, install, then copy the source.

- **Deploying `:latest`.** Different nodes run different code and rollbacks become guesses. Deploy immutable version tags resolved to digests.
- **Deleting secrets in a later layer.** The earlier layer still contains them. Use secret mounts or runtime injection.
- **`apt-get update` in its own `RUN`.** The cached index goes stale and later installs fail or install old versions. Combine update and install.
- **No `.dockerignore`.** Huge build contexts, cache misses on irrelevant files, and local `.env` files copied into images.
- **Re-pushing a release tag.** Consumers who already pulled it have different content from those who pull now. Enable tag immutability.
- **Building on an ARM laptop for an `amd64` cluster.** "exec format error" at start-up. Build in CI or with `--platform`.

## Interview perspective

> [!INTERVIEW] "Why not use :latest in production?"
> Because a tag is a mutable pointer and `latest` is just the default name, not a version. Pods scheduled at different times can pull different code, nobody can say exactly what ran, and there is no well-defined rollback. Strong answers propose immutable semantic-version tags plus the Git SHA, tag immutability in the registry, and deploying by digest so promotion moves identical bytes.

Further questions and what a good answer covers:

- **"How do image layers work?"** Each `RUN`/`COPY`/`ADD` adds a tar of changes; overlay2 stacks them read-only with a writable container layer; layers are content-addressed, shared and pulled only once.
- **"Why is my build slow after every code change?"** Cache invalidation order; show the dependency-first Dockerfile.
- **"Does an image contain a running process?"** No — an image is files plus config; a process exists only in a running container.
- **"ECR or Harbor?"** Managed with IAM on AWS versus self-hosted with full control and operational cost.

## Practice

1. Build the slow Dockerfile and the cache-friendly one for a small Maven project. Change one Java file and time a rebuild of each. Note which steps say `CACHED`.
2. Add a file in one layer and delete it in the next. Use `docker history` to show that the image did not shrink, then rewrite it as a single `RUN`.
3. Tag a local image as `1.0.0`, `1.0` and `sha-<commit>`, push them to a local registry (`docker run -d -p 5000:5000 registry:2`), and confirm the second push says "Layer already exists".
4. Find the digest of `eclipse-temurin:21-jre` with `docker buildx imagetools inspect`, pin your Dockerfile to it, and explain how you would keep it up to date.
5. Write a short tagging and retention policy for a team of ten services.

```quiz
Q: A Dockerfile has, in order, `COPY pom.xml .`, `RUN mvn dependency:go-offline`, `COPY src ./src`, `RUN mvn package`. You edit one Java file and rebuild. Which steps run again?
- [ ] All four, because the build context changed
- [ ] Only `RUN mvn dependency:go-offline`
- [x] `COPY src ./src` and `RUN mvn package`
- [ ] None, because `RUN` steps are cached by command string
> `COPY` compares content checksums of the files it copies; `pom.xml` is unchanged, so the first two steps are reused. `src` changed, so its copy misses the cache, and every later step must rebuild — including `mvn package`, even though its command string is the same, because it builds on a changed layer.
```

```quiz
Q: An image's Dockerfile copies `secrets.env` in one step and runs `rm secrets.env` in the next. Is the secret in the published image?
- [ ] No, the file was deleted before the build finished
- [ ] Only if the container is started
- [x] Yes, the earlier layer still contains the file; the later layer only hides it with a whiteout
- [ ] No, Docker automatically squashes deleted files out of images
> Layers are immutable and additive. Deleting a file records a whiteout in the new layer, but the bytes stay in the earlier layer, which anyone who pulls the image can extract. Use build secret mounts or runtime injection.
```

```quiz
Q: What does an image digest such as `sha256:9b2c...` identify?
- [ ] The most recently pushed image in a repository
- [ ] The Git commit the image was built from
- [x] The exact image content, because it is the hash of the manifest that lists the config and layer digests
- [ ] The tag the image was first pushed with
> The digest is a content hash, so the same digest always means the same bytes, and any change produces a different digest. "Most recent" describes nothing in particular — `latest` is just a default tag name. Linking to a Git commit is done with a separate tag or label.
```

## Quick revision {#quick-revision}

- Image = layers (tar archives of changes, whiteouts for deletes) + config JSON (Entrypoint, Cmd, Env, User, WorkingDir) + manifest. Digest = SHA-256 of manifest. Multi-arch: image index → per-platform manifests.
- Containers add a writable copy-on-write layer; images never change.
- `RUN`/`COPY`/`ADD` create layers; other instructions change config only. Cache: same command (`RUN`), same file checksums (`COPY`/`ADD`); first miss rebuilds every later step.
- Order: base → dependency manifest → dependency install → source → build; multi-stage to ship only the JAR; `.dockerignore`; one `RUN` for update+install+cleanup; cache and secret mounts in BuildKit.
- Deleted files and secrets persist in earlier layers.
- Docker Hub: default registry (`docker.io`), official images under `library/`; pin versions, scan, beware typosquatting and pull rate limits.
- Private registries: ECR (IAM, 12-hour login token, tag immutability, scanning, lifecycle, pull-through cache); Harbor (self-hosted, RBAC, Trivy, replication, quotas).
- Reference = `registry/namespace/repo:tag@digest`; defaults `docker.io`, `library/`, `latest`. Push uploads only missing layers and reports the digest.
- Tags: immutable `1.4.0` + `sha-<commit>`; moving `1.4`, `latest` only for convenience. Keep enough history to roll back.
- Production: deploy by digest; pin base images by digest and update them with Renovate/Dependabot.

## Key takeaways {#key-takeaways}

- An image is an immutable stack of content-addressed layers plus a config, and its digest is a fingerprint of exactly that content.
- Build speed comes from the cache, and the cache works top-down: put what changes rarely first and what changes often last.
- Layers never forget, so secrets and large temporary files must never be written to a layer in the first place.
- Registries are the distribution point and a control point; choose managed or self-hosted, then lock down access, scanning, immutability and retention.
- Tags are for people and digests are for machines: release with immutable version tags, deploy and promote by digest, and never run `:latest` in production.
