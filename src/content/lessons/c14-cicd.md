---
summary: CI/CD is the practice of turning every code change into a tested, packaged, deployable artifact automatically, and moving that same artifact through environments to production with as little manual work as possible. You will learn the difference between continuous integration, delivery and deployment, how a pipeline is structured from build to deploy, why artifacts must be immutable and referenced by digest, and how Docker makes the pipeline reproducible.
difficulty: intermediate
minutes: 55
objectives:
  - Distinguish continuous integration, continuous delivery and continuous deployment by where the automation stops
  - Design a pipeline for a Java service with build, test, scan, push and deploy stages, and justify the order
  - Explain why an artifact is built once and promoted by digest, and what goes wrong when it is rebuilt per environment
  - Describe how deployment automation handles configuration, database migrations, verification and rollback
  - Use Docker as a reproducible build and test environment in CI, including multi-stage builds and Testcontainers
---

## Introduction

A developer finishes a feature, merges it, and then the real work begins: someone builds the JAR on their laptop, copies it to a server, edits a config file, restarts the service, and watches the logs. If it breaks, they try to remember exactly what they changed. Each release takes an afternoon, so releases happen once a fortnight, so each one bundles dozens of changes, so when something breaks nobody knows which change caused it.

**CI/CD** replaces that afternoon with an automated **pipeline**: a defined sequence of steps that runs on every change, built from code stored in the repository. The pipeline compiles the code, runs the tests, checks for vulnerabilities, packages the result as an **artifact** (for backend services today, almost always a container image), stores it in a registry, and deploys it. Humans decide *what* to build and *whether* to release; machines do the repetitive, error-prone parts identically every time.

The payoff is not only speed. Every release is small, so problems are easy to trace. Every release goes through the same checks, so quality does not depend on who is on duty. Every artifact is recorded, so you can say exactly what is running and roll back to what ran before. This lesson covers the concepts every CI/CD system shares; [[c14-github-actions]] shows them in two concrete tools.

## Before you start

- [[c14-devops-foundations]] — the culture and lifecycle CI/CD automates.
- [[c14-version-control]] and [[c14-trunk-vs-gitflow]] — CI assumes frequent merges to a shared branch.
- [[c14-docker-images]] and [[c14-dockerfile]] — the artifact in this lesson is a container image.
- [[c13-test-pyramid]] and [[c13-ci-testing-strategy]] — which tests run where in a pipeline.

## The intuition

Picture a factory assembly line. Raw material (a commit) enters at one end. Each station does one job — shape, inspect, paint, box — and a part that fails inspection is pulled off the line immediately rather than shipped. At the end, boxed products carry a serial number, and the warehouse ships exactly those boxes to shops.

Two details of that picture carry over precisely. First, **inspection happens before packaging and shipping**, and a failure stops the line: a red pipeline blocks the merge or the release. Second, **the shop receives the same box the inspector checked**, not a new one assembled from the same drawings. In software terms: the image deployed to production is the one that passed the tests, identified by a serial number that cannot be reused. Most of this lesson elaborates those two rules.

The analogy breaks in one way: a factory line is fixed, while a pipeline is code you change alongside the application — a pull request can add a test stage just as it adds a feature.

## Continuous Integration vs Delivery vs Deployment {#c14-ci-vs-cd}

The three terms describe how far automation goes along the path from a commit to users. Each includes the one before it.

**Continuous integration (CI)** means developers merge their work into a shared main branch frequently — at least daily — and every merge (and every pull request) triggers an automated build and test run. The goal is to find integration problems while they are small. If two developers change the same interface, CI discovers it within hours, not at the end of a month-long branch. CI is as much a habit as a tool: a team that runs a CI server but keeps three-week feature branches is not integrating continuously.

**Continuous delivery** extends CI so that every change that passes the pipeline produces a release candidate that **could** go to production at any time. The pipeline builds the artifact, deploys it automatically to test and staging environments, and runs further checks there. The final step to production is a **business decision** — a person clicks "approve", often in a deployment tool — but it is a single, rehearsed, automated action, not a manual procedure.

**Continuous deployment** removes that human approval: every change that passes all automated checks goes to production automatically. Humans still review code before merge; they just do not gate each release. This requires strong automated tests, monitoring that detects bad releases quickly, and automated rollback or progressive rollout ([[c14-k8s-rolling-updates]]).

| | Continuous integration | Continuous delivery | Continuous deployment |
|---|---|---|---|
| Automated build and tests on every change | Yes | Yes | Yes |
| Deployable artifact produced every time | Usually | Yes | Yes |
| Automatic deploy to staging | Not required | Yes | Yes |
| Production release | Manual process | One-click, human approved | Automatic |
| Main prerequisite | Fast, reliable tests | Automated deploys and environments | High test confidence, monitoring, fast rollback |

```mermaid title="Where each practice stops"
flowchart LR
  C[Commit] --> B[Build and test]
  B --> A[Artifact in registry]
  A --> S[Deploy to staging]
  S --> G{"Approval?"}
  G -->|"delivery: human"| P[Production]
  G -->|"deployment: automatic"| P
```

"CD" is ambiguous; ask which one a team means. Many organisations practise continuous delivery for regulated systems (a change-approval record is required) and continuous deployment for internal services.

> [!MISTAKE] "Continuous deployment means no human testing"
> It means no human *gate per release*. Exploratory testing, code review and product sign-off still happen — before merge or behind **feature flags**, which let code ship to production switched off and be enabled later for chosen users. Separating *deploy* (code is on servers) from *release* (users see the feature) is what makes deploying every change safe.

### What makes CI work

A few practices decide whether CI helps or becomes noise:

- **Small, frequent merges.** Trunk-based development or short-lived branches ([[c14-trunk-vs-gitflow]]).
- **A fast first signal.** Compile and unit tests should report within about ten minutes; slower suites run in parallel or later ([[c13-pr-vs-nightly]]).
- **A red build is fixed first.** If a broken main branch is tolerated, people stop reading results and failures pile up.
- **No flaky tests.** A test that fails randomly trains the team to re-run and ignore failures ([[c13-flaky-tests]]).
- **Required status checks.** The repository refuses merges unless the pipeline passed.

## Build → Test → Scan → Push → Deploy {#c14-pipeline-stages}

A pipeline is divided into **stages**, each with one responsibility and a clear pass/fail result. The order is designed so that cheap checks that catch common problems run first, and expensive or irreversible steps run last. A typical pipeline for a Spring Boot service:

```mermaid title="A typical Java service pipeline"
flowchart LR
  A[Checkout] --> B["Build and unit test (mvn verify)"]
  B --> C["Integration tests (Testcontainers)"]
  C --> D[Build image]
  D --> E["Scan (dependencies, image)"]
  E --> F["Push to registry"]
  F --> G[Deploy to staging]
  G --> H[Smoke tests]
  H --> I["Promote to production"]
```

### Build

Checkout the exact commit, resolve dependencies and compile. The build must be **reproducible**: given the same commit, it should produce the same result on any machine. That means pinned dependency versions, a pinned JDK, a lockfile or Maven's fixed versions, and no reliance on whatever happens to be installed on the build machine. Static checks — formatting, linting, compiler warnings as errors — belong here because they are seconds of work.

### Test

Unit tests run with the build (`mvn verify` runs them in the `test` phase). Integration tests that need a real database or broker run next, often in a parallel job so they do not delay the unit-test signal. Test reports are kept as pipeline outputs so failures can be read without re-running. The **test pyramid** shapes what runs where: many fast unit tests on every change, fewer integration tests, and a small number of end-to-end tests after deployment.

### Scan

Security checks run before anything is published. Typical scans:

- **Dependency scanning** — known vulnerabilities (CVEs) in libraries, from tools such as OWASP Dependency-Check, Snyk or GitHub's Dependabot alerts.
- **Static Application Security Testing (SAST)** — patterns such as SQL built by string concatenation, using tools like CodeQL or Semgrep.
- **Image scanning** — vulnerabilities in the OS packages and JARs inside the built image, with Trivy or Grype ([[c14-image-scanning]]).
- **Secret scanning** — credentials accidentally committed.

A scan only protects you if it can fail the pipeline. A common policy fails on critical and high findings with a known fix and reports the rest; `trivy image --exit-code 1 --severity CRITICAL,HIGH --ignore-unfixed my-app:abc123` does exactly that.

### Push

The image is tagged and pushed to a registry ([[c14-private-registries]]). The registry returns the image's **digest**, which later stages use to refer to it (see the next section). Many teams also **sign** the image at this point (for example with Sigstore's `cosign`) and attach a **Software Bill of Materials (SBOM)** — a list of every component inside — so the deploy environment can verify where an image came from.

### Deploy and verify

The image is deployed to an environment, and **smoke tests** check that the service is actually alive: the health endpoint responds, a key API call works. Only after staging passes is the same image promoted to production, where the same smoke checks run again. Deployment details are the subject of the next section but one.

### Why this order

Each stage protects the next. There is no point scanning an image whose tests fail, and a vulnerable image must never reach the registry the production cluster pulls from. Pushing is the first step with lasting side effects, so everything that can reject a change runs before it. Deploying is the most expensive and visible step, so it runs last and only on the main branch or a release tag — pull requests build and test but do not deploy to shared environments.

> [!TIP] Fail fast, but keep the total short
> The pipeline's total duration is the team's feedback loop. Run independent stages in parallel (unit tests and dependency scan need not wait for each other), cache dependencies ([[c14-pipeline-caching]]), and move slow suites off the critical path. A pipeline that takes an hour gets bypassed.

## Immutable Artifacts (Image by Digest) {#c14-immutable-artifacts}

An **immutable artifact** is a build output that is never changed after it is created: it is built once, given an identity, and that exact artifact is deployed to every environment. If something needs to change, you build a new artifact with a new identity. For containers, the artifact is an image and its identity is its **digest**.

### Tags move; digests do not

An image can be referenced two ways:

- By **tag**: `registry.example.com/shop/api:1.4.2` or `:latest`. A tag is a human-friendly label that points at an image, and anyone with push rights can move it to point at a different image.
- By **digest**: `registry.example.com/shop/api@sha256:9f86d08...`. The digest is the SHA-256 hash of the image's manifest. Change one byte of any layer and the digest changes. It cannot be reassigned, because it *is* the content.

```bash title="Find and use the digest"
docker push registry.example.com/shop/api:git-3f2a9c1
# The push output ends with a line like:
#   git-3f2a9c1: digest: sha256:<64 hex characters> size: 1789

docker buildx imagetools inspect registry.example.com/shop/api:git-3f2a9c1
# Shows the Name, MediaType and Digest of the image the tag currently points at

docker pull registry.example.com/shop/api@sha256:<64 hex characters>
```

A useful convention is to tag each image with the Git commit SHA (`git-3f2a9c1`): humans can see which commit an image came from, and the tag is unique per commit. But a tag is still mutable in most registries, so deployment manifests should pin the **digest**. Some registries can also enforce tag immutability, rejecting a push that would move an existing tag.

### Why rebuild-per-environment is wrong

Imagine building separately for staging and production from the same commit. The second build might pull a newer base image, resolve a newer transitive dependency, or run on a build machine with a different JDK patch. The production image is then a different artifact from the one that passed staging. When it fails, "it passed in staging" means nothing.

With **build once, promote many**, the pipeline builds one image, tests it, and the staging and production deployments reference the *same digest*. What differs between environments is **configuration**, supplied at runtime through environment variables, mounted config files or a secrets manager ([[c14-env-vars]]) — never baked into the image.

| | Rebuild per environment | Build once, promote by digest |
|---|---|---|
| Is production running what was tested? | Not guaranteed | Yes, byte for byte |
| Rollback | Rebuild old commit (may differ again) | Redeploy previous digest |
| Audit "what is running?" | Hard | Digest maps to commit, build and scan results |
| Environment differences | Baked into images | Runtime configuration only |

### Rollback and traceability

Because each digest is permanent, the deployment history is a list of digests, and rolling back is redeploying the previous one — no rebuild, no waiting. Because the image was labelled with its source (`org.opencontainers.image.revision=<commit>` is a standard label), anyone can go from a running container to the exact commit, pipeline run, test report and scan report that produced it. This is also what supply-chain security builds on: a signature or provenance attestation is attached to a digest, and a cluster admission policy can refuse any image whose digest is not signed by the pipeline ([[c14-image-digests]]).

> [!WARNING] `latest` in a deployment
> `image: shop/api:latest` means "whatever `latest` points at when this node pulls". Two nodes can run different code, and a restart can silently upgrade. Pin a digest (or at least a unique, immutable tag) in every deployment manifest.

## Deployment Automation {#c14-deployment-automation}

**Deployment automation** is the part of the pipeline that takes an approved artifact and makes it run in an environment, with no manual steps: applying configuration, running database migrations, starting the new version, checking it is healthy, and undoing the change if it is not. A deployment that needs someone to SSH into a server and follow a checklist is not automated, however good the checklist.

### Push and pull models

There are two main ways a pipeline changes an environment:

- **Push-based**: the pipeline holds credentials for the target and runs the change itself — `kubectl apply`, `helm upgrade`, `aws ecs update-service`. Simple to set up, but the CI system needs write access to production.
- **Pull-based, or GitOps**: the desired state (manifests listing image digests, replica counts, config) is stored in a Git repository. An agent running *inside* the environment, such as Argo CD or Flux, watches that repository and reconciles the cluster to match it. The pipeline's last step is a commit that updates the digest. Production credentials never leave the cluster, every deployment is a reviewed commit, and rollback is `git revert`.

```mermaid title="GitOps: the pipeline commits, the cluster pulls"
sequenceDiagram
  participant CI as CI pipeline
  participant R as Registry
  participant G as Config repo
  participant A as Argo CD in cluster
  CI->>R: push image, get digest
  CI->>G: commit new digest to manifests
  A->>G: detect change
  A->>A: apply manifests to cluster
  A->>R: nodes pull image by digest
```

### What an automated deploy must handle

**Configuration per environment.** The same image runs everywhere; environment-specific values (database URLs, feature flags, log levels) come from the environment's own configuration, and secrets from a secrets manager. Infrastructure itself is defined as code ([[c14-iac]]) so environments do not drift apart.

**Database migrations.** Schema changes run as an explicit, automated step — a Flyway or Liquibase job — before the new version starts. They must be **backward compatible** with the version still running, because during a rolling deploy old and new code run side by side. The usual technique is **expand and contract**: first add the new column (old code ignores it), deploy code that writes both, backfill, switch reads, and only in a later release drop the old column. A migration that renames a column in one step breaks every old instance mid-deploy.

**Rollout strategy.** Rather than stopping everything and starting the new version, deployments roll out gradually:

| Strategy | How it works | Trade-off |
|---|---|---|
| Rolling update | Replace instances a few at a time | No extra capacity; old and new briefly coexist |
| Blue-green | Start the full new version beside the old, then switch traffic | Instant switch and rollback; double capacity during deploy |
| Canary | Send a small percentage of traffic to the new version, watch metrics, then increase | Limits the blast radius; needs good metrics and traffic routing |

**Verification.** After rollout, automated checks decide success: readiness probes, smoke tests, and for canaries, comparisons of error rate and latency against the old version.

**Rollback.** If verification fails, the automation redeploys the previous digest. Because database migrations are backward compatible, the old code still works against the new schema; that is what makes rollback safe rather than theoretical.

**Concurrency and audit.** Two deploys to the same environment must not race; pipelines serialise them per environment. Every deployment records who triggered it, which digest went where, and when — the raw data for **DORA metrics** such as deployment frequency, lead time, change failure rate and time to restore ([[c14-devops-foundations]]).

## Docker as the Build & Test Environment {#c14-docker-in-pipeline}

Using Docker as the build and test environment means the pipeline's tools — the JDK, Maven, the database used by integration tests — come from container images pinned by version, instead of from whatever is installed on the CI machine. The pipeline then behaves the same on a hosted runner, a self-hosted runner and a developer's laptop, which removes a whole category of "passes locally, fails in CI" problems.

Docker appears in a pipeline in three distinct roles.

### 1. The build toolchain as an image

A **multi-stage Dockerfile** ([[c14-multi-stage]]) can compile the code inside a JDK image and copy only the result into a small runtime image:

```dockerfile title="Dockerfile"
# Stage 1: build with a pinned Maven + JDK image
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline       # cached layer while pom.xml is unchanged
COPY src ./src
RUN mvn -B -q package -DskipTests          # tests ran in an earlier pipeline stage

# Stage 2: runtime image with only a JRE and the JAR
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/app.jar app.jar
USER 10001
ENTRYPOINT ["java", "-jar", "app.jar"]
```

The CI machine needs only Docker; the JDK version is part of the repository. Copying `pom.xml` and fetching dependencies before copying the source means the slow dependency layer is reused from cache when only code changes ([[c14-image-layers-cache]]). The `-DskipTests` is a deliberate choice: in this pipeline tests run as their own stage with reports; teams that prefer a single command run tests inside the build stage instead. (The JAR name assumes `<finalName>app</finalName>` in `pom.xml`.)

Alternatively, run a single job step inside a container image (`container: maven:3.9-eclipse-temurin-21` in GitHub Actions, `agent { docker { image '...' } }` in Jenkins), or build images without a Dockerfile using Jib or Buildpacks ([[c14-jib-buildpacks]]).

### 2. Real dependencies for tests

Integration tests need a real PostgreSQL, Kafka or Redis. With **Testcontainers** ([[c13-testcontainers]]), the test code starts a throwaway container per test run on the CI machine's Docker:

```java title="OrderRepositoryIT.java"
@Testcontainers
@SpringBootTest
class OrderRepositoryIT {

    @Container
    @ServiceConnection   // Spring Boot 3.1+: wires the datasource URL automatically
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16");

    @Autowired OrderRepository orders;

    @Test
    void savesAndFindsOrder() {
        orders.save(new Order("o-1", 2500));
        assertThat(orders.findById("o-1")).isPresent();
    }
}
```

This is a fragment of a Spring Boot test class (imports and the `Order` entity omitted); it needs a Docker daemon, so it runs in CI rather than in the browser. The database version in the test is the production version, pinned in code, and each run starts clean — no shared test database that other pipelines have polluted. The alternative is CI-provided **service containers**, declared in the pipeline configuration; they are simpler but live outside the test code ([[c14-github-actions]] shows both).

### 3. The artifact itself

The image built in the pipeline is what gets deployed. Building and testing inside the same kind of container that runs in production means the OS packages, JRE version and file layout seen by the tests are the ones production will see.

### Practical concerns

- **Docker-in-Docker vs socket mounting.** If the CI job itself runs in a container and needs to build images, it either runs a nested Docker daemon (Docker-in-Docker, requires a privileged container) or mounts the host's Docker socket (which gives the job control of the host's Docker). Both carry real security weight on shared runners; daemonless builders such as BuildKit in rootless mode, Kaniko or Buildah, and Jib avoid the problem.
- **Caching.** Fresh CI machines have empty Docker caches; without layer caching every build re-downloads base images and dependencies ([[c14-pipeline-caching]]).
- **Pinning.** `FROM maven:3.9-eclipse-temurin-21` is reproducible enough for most teams; fully pinning by digest (`FROM maven@sha256:...`) with automated update pull requests gives byte-level reproducibility.

## Worked example: one change, end to end

Follow commit `3f2a9c1`, which adds a `discountCode` column to orders, through a continuous-delivery pipeline.

| Step | What happens | Outcome |
|---|---|---|
| Pull request opened | CI runs `mvn -B verify` and integration tests with Postgres 16 in Testcontainers | Green; merge allowed after review |
| Merge to main | Pipeline rebuilds from the merge commit, runs all tests again | Green |
| Image build | Multi-stage build, tagged `git-3f2a9c1`, labelled with the commit | Image exists locally |
| Scan | Trivy finds one HIGH CVE in a base OS package with a fix available | **Pipeline fails**; nothing pushed |
| Fix | Bump the base image tag; new commit `8c41d07` | Pipeline restarts |
| Push | Image pushed; registry returns digest `sha256:ab12…` | Artifact recorded |
| Staging | Flyway adds the nullable `discount_code` column; rolling update to `sha256:ab12…`; smoke tests pass | Release candidate ready |
| Production | Product owner approves; *same digest* deployed; Flyway migration already compatible | Live |
| Incident | Error rate rises on one endpoint | Redeploy previous digest; old code ignores the new nullable column |

Two details are worth noticing. The scan failure stopped the pipeline *before* the push, so no vulnerable image was ever available to deploy. And rollback was safe only because the migration was additive: the old code ran happily against a schema with an extra nullable column.

## In real systems

- **Pull requests** run build, unit, integration and scan stages as required checks; nothing is deployed.
- **Main branch** runs the same checks plus image build, push, sign and deployment to a development or staging environment, often via a GitOps commit.
- **Production** promotion is a manual approval (delivery) or automatic after canary analysis (deployment). The production cluster accepts only signed images from the organisation's registry.
- **Nightly pipelines** run slow suites: full end-to-end tests, load tests ([[c13-load-testing]]), deep scans.
- **Platform teams** provide reusable pipeline templates so a hundred services share one well-maintained pipeline definition rather than a hundred drifting copies.

## Trade-offs and alternatives

CI/CD costs effort: pipelines are code that must be maintained, tests must be fast and trustworthy, and deployments must be designed for backward compatibility. The benefits — small, traceable, reversible changes — grow with the number of releases and people involved.

- **Manual deploys with a checklist** are acceptable for a prototype nobody depends on, but they scale badly and leave no reliable audit trail. Even a prototype benefits from CI that builds and tests every push.
- **Platform-as-a-Service** (Heroku-style `git push` deploys) hides the pipeline; fast to start, less control over stages and scans.
- **Continuous deployment** maximises speed but demands excellent tests, observability and rollback; continuous delivery keeps a human decision where regulation or risk requires it.
- **Push vs GitOps** trades simplicity for security and auditability.

## Common mistakes

- **Rebuilding for each environment.** Production runs an untested artifact. Fix: build once, deploy by digest, vary only configuration.
- **Deploying `latest`.** Nodes can run different versions. Fix: pin digests.
- **Tolerating flaky tests.** The team learns to ignore red. Fix: quarantine and fix flakes; never "re-run until green" by habit.
- **Scans that only report.** Nobody reads them. Fix: fail on fixable critical and high findings; track the rest.
- **Breaking migrations.** Renaming or dropping a column in the same release that stops using it breaks old instances mid-rollout and makes rollback impossible. Fix: expand and contract.
- **Secrets in pipeline files or logs.** Fix: inject from the CI secret store or use short-lived credentials ([[c14-pipeline-secrets]]); never `echo` them.
- **No rollback path.** Fix: keep previous digests deployable and rehearse rollback.

## Interview perspective

**"Describe a CI/CD pipeline you would build for a Spring Boot service."** Walk the stages in order and justify the order; mention Testcontainers for integration tests, image scanning that can fail the build, pushing once, deploying by digest to staging, smoke tests, and promotion. Strong signals: build-once-promote, backward-compatible migrations, automated rollback, DORA metrics.

**"CI vs continuous delivery vs continuous deployment?"** Where automation stops: tests on every merge; always-deployable artifact with a human release decision; automatic production release.

**"Why deploy by digest rather than tag?"** Tags are mutable pointers; a digest is a content hash, so it guarantees the tested bytes are the deployed bytes and makes rollback exact.

**Follow-ups:** GitOps vs push deployments; how you would handle a failed migration; canary vs blue-green; how to keep a pipeline under ten minutes.

## Practice

1. Draw the pipeline for a service you know, mark which stages run on pull requests and which only on main, and estimate each stage's duration. Which could run in parallel?
2. Write the expand-and-contract migration sequence for renaming `customer_name` to `full_name` across three releases.
3. Build an image twice from the same commit a week apart without pinning the base image digest, and compare the digests. Explain the difference.
4. Write a deployment manifest that pins an image by digest, and describe the steps to roll back to the previous release.

```quiz
Q: A team's pipeline builds an image, tests it in staging, then runs `docker build` again from the same commit for production. What is the main problem?
- [ ] Building twice doubles registry storage costs
- [x] The production image may differ from the tested one, because base images and dependencies can change between builds
- [ ] Docker cannot build the same commit twice
- [ ] Production builds must always use `latest`
> A rebuild can pull a newer base image or dependency, producing different bytes and a different digest. Build once and promote the same digest; storage cost is minor compared with deploying something untested.
```

```quiz
Q: What distinguishes continuous delivery from continuous deployment?
- [ ] Continuous delivery runs no automated tests
- [ ] Continuous deployment skips code review
- [x] In continuous delivery a human approves the production release; in continuous deployment passing changes go to production automatically
- [ ] Continuous deployment only deploys to staging
> Both produce an always-deployable artifact and deploy automatically to pre-production. The difference is the final gate. Code review still happens before merge in both.
```

```quiz
Q: Why must a database migration be backward compatible in an automated rolling deployment?
- [ ] Flyway refuses to run incompatible migrations
- [x] Old and new application versions run simultaneously during rollout, and rollback redeploys the old version against the new schema
- [ ] Backward-compatible migrations run faster
- [ ] Kubernetes requires it
> During a rolling update both versions serve traffic, and a rollback leaves the migrated schema in place. If the old code cannot work with it, both the rollout and the rollback fail.
```

## Quick revision {#quick-revision}

- **CI**: merge often; every change built and tested automatically; red main is fixed first.
- **Continuous delivery**: every passing change is a deployable release candidate; human approves production.
- **Continuous deployment**: passing changes reach production automatically; needs strong tests, monitoring, rollback; feature flags separate deploy from release.
- Stages: build → test → scan → push → deploy → verify; cheap checks first, irreversible steps last; PRs do not deploy.
- Scans must be able to fail the build (e.g. Trivy `--exit-code 1 --severity CRITICAL,HIGH`).
- **Immutable artifact**: build once, promote the same **digest** (`image@sha256:…`); tags are mutable; config differs per environment, not the image.
- Rollback = redeploy previous digest; label images with the commit.
- Deployment automation: config injection, backward-compatible (expand/contract) migrations, rolling/blue-green/canary, smoke tests, automatic rollback, serialised deploys, audit trail.
- Push deploys vs **GitOps** (Argo CD/Flux pull from Git).
- Docker in CI: pinned toolchain via multi-stage builds, Testcontainers for real dependencies, the image as the artifact; beware privileged Docker-in-Docker and socket mounts.

## Key takeaways {#key-takeaways}

- CI/CD turns every change into a tested, scanned, traceable artifact through a pipeline defined as code.
- CI, continuous delivery and continuous deployment differ only in how far automation goes before a human decides.
- Order stages so that cheap, common failures stop the line before anything is published or deployed.
- Build the artifact once and promote it by digest; environments differ in configuration, never in bytes.
- Automated deployment is only safe with backward-compatible migrations, health verification and a rehearsed rollback.
- Docker makes the build toolchain, the test dependencies and the deployable artifact reproducible across every machine.
