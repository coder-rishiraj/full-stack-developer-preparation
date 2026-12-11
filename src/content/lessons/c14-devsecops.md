---
summary: DevSecOps moves security checks into the same pipeline that builds and ships your code, so vulnerabilities and leaked secrets are caught in minutes rather than after release. You will learn how image scanning and SBOMs work, how to harden Docker images and Kubernetes workloads, and how to handle secrets in Dockerfiles, Compose files and CI pipelines without leaking them.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what DevSecOps changes compared with a security review at the end of a release
  - Run an image CVE scan, interpret its findings and generate an SBOM in a pipeline
  - Harden a Java container image with a minimal base, a non-root user and dropped capabilities
  - Configure a Kubernetes workload with a restrictive securityContext, Pod Security Admission, RBAC and NetworkPolicy
  - Pass secrets to builds, Compose services and pipelines without baking them into images or logs
---

## Introduction

For a long time, security was a gate at the end: developers built a release, then a security team reviewed it, often weeks later. Findings arrived when the code was already forgotten, fixes were expensive, and teams that deployed daily simply could not wait. Containers made the gap worse. A Java service image contains not only your code but an operating system layer, a JDK and hundreds of libraries, each of which may have published vulnerabilities — and the image you built last month is gaining new known vulnerabilities every week without anyone touching it.

**DevSecOps** answers this by making security part of the delivery pipeline itself. The same automation that compiles and tests code also scans dependencies and images, checks configuration, blocks leaked secrets and enforces runtime restrictions. This lesson covers the container-focused part of that work: image scanning and SBOMs, hardening Docker images, basic Kubernetes security, and secret handling across Dockerfiles, Compose and CI.

## Before you start

- [[c14-dockerfile]] and [[c14-multi-stage]] — instructions, layers and builder/runtime stages.
- [[c14-kubernetes]] — Pods, Deployments, ServiceAccounts, namespaces.
- [[c14-cicd]] — pipeline stages and how a failing step stops a release.
- [[c9-secrets]] — what counts as a secret and why it must never live in source control.

## The intuition

Picture a car factory. The old model inspects each finished car in a separate building; a faulty brake found there means taking the car apart. The DevSecOps model puts checks at every station — the parts supplier's certificate is verified on arrival, each weld is tested as it is made — so problems are caught where they are cheapest to fix. The final inspection still exists, but it rarely finds surprises.

The analogy has a limit. Cars do not become unsafe while parked; software images do, because new vulnerabilities are disclosed against code that was fine yesterday. So container security also needs checks that **repeat** after release, not only checks during the build.

## What Is DevSecOps {#c14-what-is-devsecops}

**DevSecOps** is the practice of integrating security into every stage of the DevOps lifecycle — plan, code, build, test, release, deploy, operate — and making it a shared responsibility of the people building the software, supported by automation, rather than a separate team's final approval. It extends [[c14-what-is-devops]] with security as a first-class quality, like correctness or performance.

### Shift left, and keep watching right

**Shift left** means moving checks earlier in the timeline, toward the developer. A secret detected by a pre-commit hook costs seconds; the same secret found in a public repository means rotating credentials and investigating misuse. Shift left does not mean "only early": running systems still need monitoring for new vulnerabilities, unexpected behaviour and configuration drift.

### Where checks fit in a pipeline

| Stage | Check | Example tools |
|---|---|---|
| Code / commit | Secret scanning, linting | gitleaks, GitHub secret scanning |
| Build | Static analysis (**SAST**), dependency scanning (**SCA**) | Semgrep, CodeQL, OWASP Dependency-Check, Dependabot |
| Image | CVE scan, SBOM, Dockerfile lint | Trivy, Grype, Docker Scout, Syft, Hadolint |
| Infrastructure code | Misconfiguration scan | Checkov, Trivy config, tfsec |
| Release | Image signing, admission policy | cosign (Sigstore), Kyverno, OPA Gatekeeper |
| Running | Dynamic testing (**DAST**), runtime detection, rescans | OWASP ZAP, Falco |

SAST reads source code for dangerous patterns; SCA compares your declared dependencies with vulnerability databases; DAST attacks a running application from outside. They find different problems, so mature pipelines use several.

### Making it work for people

Automated checks fail if they cry wolf. A scanner that blocks every build on low-severity findings in unused packages trains developers to bypass it. Effective teams start by **reporting** findings, then **block** only on clear, fixable, high-impact ones (for example, critical vulnerabilities that have a fix available), and record explicit, expiring exceptions for the rest. Security engineers shift from reviewing every release to building these guardrails and helping teams when a check fires.

## Image CVE Scanning & SBOM {#c14-image-scanning}

A **CVE** (Common Vulnerabilities and Exposures) identifier names one publicly disclosed vulnerability, such as `CVE-2021-44228`, the Log4Shell flaw in Log4j 2. Each CVE is usually given a severity — commonly via a **CVSS** score from 0 to 10, bucketed into low, medium, high and critical. An **image scanner** lists the packages inside a container image and matches their versions against vulnerability databases.

### What a scanner looks at

An image has two kinds of packages. **OS packages** come from the base image's package manager (`apk` on Alpine, `dpkg` on Debian and Ubuntu); the scanner reads the package database files inside the image. **Application dependencies** are things like JAR files; scanners identify them from file names and embedded metadata (`pom.properties`, manifests). Both matter: Log4Shell lived in a JAR, while many other critical CVEs live in OpenSSL or glibc from the base layer.

```bash title="scan.sh"
# Report everything, so the team sees the full picture.
trivy image registry.example.com/orders:1.4.2

# In CI: fail the job only on serious findings that already have a fix.
trivy image --severity HIGH,CRITICAL --ignore-unfixed --exit-code 1 \
  registry.example.com/orders:1.4.2
```

`--exit-code 1` makes the command fail when matching findings exist, which fails the pipeline step. `--ignore-unfixed` skips vulnerabilities with no patched version yet, because blocking on them gives developers nothing to do. Each finding lists the package, installed version, fixed version and CVE id; the usual fix is upgrading the base image or the dependency, not editing the image by hand.

### Rescanning

A scan result is true only on the day it ran. A clean image built in March may have three critical CVEs by June because new disclosures arrived, not because the image changed. Registries such as Amazon ECR, Docker Hub and Harbor can rescan stored images, and teams often run a scheduled pipeline that scans every image currently deployed and opens tickets or rebuilds. Regular rebuilds on the latest patched base image fix many findings without code changes.

### SBOM

A **Software Bill of Materials (SBOM)** is a machine-readable inventory of every component in an artifact: names, versions, licences, sometimes hashes. The two main formats are **SPDX** and **CycloneDX**, both usually serialised as JSON.

```bash title="sbom.sh"
# Generate an SBOM for the image and keep it as a build artifact.
syft registry.example.com/orders:1.4.2 -o cyclonedx-json > orders-1.4.2.cdx.json

# Later, scan the SBOM instead of the image.
grype sbom:orders-1.4.2.cdx.json
```

The value shows up when the next Log4Shell arrives. Without SBOMs, the question "which of our 300 deployed images contain library X version Y?" means pulling and scanning every image. With stored SBOMs it is a search. SBOMs are also increasingly required by customers and regulation for software supply chains. Docker BuildKit can attach an SBOM attestation during build (`docker buildx build --sbom=true`), and tools such as cosign can sign images and attach SBOMs so a cluster can verify where an image came from before running it.

## Docker Security Best Practices {#c14-docker-security-practices}

A container is a process on a shared kernel with namespaces and control groups around it ([[c14-containers]]). That isolation is real but thinner than a virtual machine's, so the goal of image hardening is to **reduce what an attacker gets** if your application is compromised: fewer tools, fewer privileges, less writable surface.

### A hardened Java image

```dockerfile title="Dockerfile"
# Build stage: full JDK and Maven, discarded after the build.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

# Runtime stage: JRE only, pinned by digest in real pipelines.
FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY --from=build --chown=app:app /src/target/orders.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

Each choice has a reason. The **multi-stage build** keeps Maven, the JDK compiler and source code out of the final image, so they are neither scanned nor exploitable ([[c14-multi-stage]]). A **minimal base** — a JRE on Alpine, or a distroless image with no shell at all — removes hundreds of packages and their CVEs. **`USER app`** runs the JVM as an unprivileged user; by default containers run as root, and root inside a container is root on the shared kernel's view of files mounted into it ([[c14-non-root-user]]). **Pinning by digest** (`image@sha256:…`) guarantees the base you scanned is the base you ship ([[c14-image-digests]]).

### At run time

```bash title="run.sh"
docker run --read-only --tmpfs /tmp \
  --cap-drop ALL \
  --security-opt no-new-privileges \
  --memory 512m --pids-limit 200 \
  -p 8080:8080 orders:1.4.2
```

`--read-only` makes the root filesystem unwritable, so an attacker cannot drop tools into it; `--tmpfs /tmp` gives the JVM the scratch space it needs. Linux **capabilities** split root's powers into pieces (binding low ports, changing file owners, raw network access); a Java web service needs none of them, so drop all. `no-new-privileges` stops a process gaining privileges through setuid binaries. Memory and process limits contain a runaway or a fork bomb.

### What to avoid

Never run with `--privileged`, which removes almost all isolation. Never mount `/var/run/docker.sock` into an application container: access to the Docker socket is equivalent to root on the host, because it can start a privileged container. Do not use `latest` tags in production, do not install debugging tools "just in case", and keep a `.dockerignore` so `.git`, `.env` files and local credentials are never sent to the build ([[c14-dockerignore]]). Lint Dockerfiles with Hadolint to catch many of these automatically.

## Kubernetes Security Basics {#c14-k8s-security-basics}

Kubernetes adds a second layer of controls around containers: who may talk to the API server, what a Pod may do on its node, which Pods may talk to each other, and how secrets reach workloads. Defaults are permissive for compatibility, so a secure cluster is one where these are deliberately tightened.

### Pod securityContext

The Docker run-time flags above have direct equivalents in a Pod spec:

```yaml title="orders-deployment.yaml (excerpt)"
spec:
  template:
    spec:
      automountServiceAccountToken: false   # the app never calls the Kubernetes API
      securityContext:
        runAsNonRoot: true
        seccompProfile:
          type: RuntimeDefault              # filter dangerous system calls
      containers:
        - name: orders
          image: registry.example.com/orders@sha256:3f1c...
          securityContext:
            allowPrivilegeEscalation: false
            readOnlyRootFilesystem: true
            capabilities:
              drop: ["ALL"]
          volumeMounts:
            - name: tmp
              mountPath: /tmp
      volumes:
        - name: tmp
          emptyDir: {}
```

`runAsNonRoot` makes the kubelet refuse to start the container if the image would run as UID 0 — a safety net if someone removes `USER` from the Dockerfile. `automountServiceAccountToken: false` keeps an API credential out of Pods that do not need one, so a compromised app cannot use it to explore the cluster.

### Pod Security Admission

Writing those fields is voluntary; **Pod Security Admission**, built into Kubernetes and stable since version 1.25, enforces them per namespace. It defines three **Pod Security Standards**: `privileged` (no restrictions), `baseline` (blocks known privilege escalations such as host networking and privileged containers) and `restricted` (also requires non-root, dropped capabilities, no privilege escalation and a seccomp profile).

```yaml title="namespace.yaml"
apiVersion: v1
kind: Namespace
metadata:
  name: shop
  labels:
    pod-security.kubernetes.io/enforce: restricted
    pod-security.kubernetes.io/warn: restricted
```

Pods that violate `restricted` are rejected when created. Rolling it out with `warn` or `audit` first shows which workloads would break. For rules beyond these standards — "images must come from our registry", "images must be signed" — teams add a policy engine such as Kyverno or OPA Gatekeeper.

### RBAC

**Role-Based Access Control** decides which users and ServiceAccounts may perform which verbs (`get`, `list`, `create`, `delete`) on which resources. A `Role` grants permissions inside one namespace and a `RoleBinding` attaches it to a subject; `ClusterRole` and `ClusterRoleBinding` do the same cluster-wide. Follow least privilege: CI deploy accounts get rights to update Deployments in their namespace, not `cluster-admin`; give each application its own ServiceAccount; and treat `list` or `get` on Secrets as highly sensitive, because it reveals every secret in the namespace.

### NetworkPolicy and Secrets

By default every Pod can reach every other Pod. A **NetworkPolicy** restricts that — for example, allowing the `orders` database to receive traffic only from `orders` Pods. Policies are enforced by the network plugin (CNI); on a plugin without support, such as basic flannel, they are accepted and silently ignored. A common pattern is a default-deny policy per namespace plus explicit allows.

Kubernetes **Secrets** are base64-encoded, not encrypted: anyone who can read the object can decode it. Protect them with RBAC, enable **encryption at rest** for etcd (managed services like EKS can use a cloud key), and consider an external secret manager synchronised by the External Secrets Operator or a CSI driver ([[c15-secrets-manager]]). Keep the API server private, the cluster version supported, and audit logging on.

## Secrets in Images, Compose & Pipelines {#c14-secrets-in-pipelines}

A **secret** is any value that grants access: passwords, API keys, tokens, private keys, cloud credentials. The rule is simple to state — secrets must reach the running process when needed and appear nowhere else — and easy to break in three places: the image, the Compose file and the CI pipeline.

### Images: why ARG and ENV leak

Image layers are archives that anyone who can pull the image can read, and image metadata keeps a record of how each layer was built.

```dockerfile title="Dockerfile.bad"
FROM node:22-alpine
ARG NPM_TOKEN
ENV DB_PASSWORD=s3cret
RUN echo "//registry.npmjs.org/:_authToken=${NPM_TOKEN}" > ~/.npmrc && npm ci && rm ~/.npmrc
```

Every line here leaks. `ENV` stores the value in the image configuration; `docker inspect` prints it. A build argument used in a `RUN` step is recorded in that step's history, which `docker history` can display. And `rm` in the same step removes the file from the final filesystem, but a file created in one `RUN` and deleted in a later `RUN` still sits in the earlier layer. Deleting is not erasing.

BuildKit's **secret mounts** provide a value to one `RUN` step as a temporary file that is never written to a layer:

```dockerfile title="Dockerfile"
# syntax=docker/dockerfile:1
FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json .
RUN --mount=type=secret,id=npmrc,target=/root/.npmrc npm ci
```

```bash title="build.sh"
docker build --secret id=npmrc,src=$HOME/.npmrc -t web:1.0 .
```

Runtime secrets — database passwords, API keys the application uses — should not be in the image at all. Inject them when the container starts, from the orchestrator or a secret manager.

### Compose

Hard-coding `environment: DB_PASSWORD: s3cret` in `compose.yaml` puts the secret in Git. Two better options: reference variables from an untracked `.env` file (listed in `.gitignore` and `.dockerignore`), or use Compose **secrets**, which mount each secret as a file at `/run/secrets/<name>` inside the container:

```yaml title="compose.yaml"
services:
  orders:
    image: orders:1.4.2
    secrets:
      - db_password
    environment:
      DB_PASSWORD_FILE: /run/secrets/db_password   # app reads the file
secrets:
  db_password:
    file: ./secrets/db_password.txt                # not committed
```

Files are preferable to environment variables because environment variables are visible through `docker inspect`, can be inherited by child processes, and are often dumped into logs and crash reports. Many official images (PostgreSQL, MySQL) accept `*_FILE` variants for this reason.

### Pipelines

CI systems hold the most powerful secrets of all: registry pushes, cloud deploy rights. Store them in the CI system's encrypted secret store (GitHub Actions secrets, GitLab CI variables marked masked and protected), scoped to the environments and branches that need them. Masking hides exact values in logs, but transformed values — base64-encoded, split, or printed by a debug flag — can slip through, so never echo secrets.

Better still, avoid long-lived cloud keys entirely. GitHub Actions and GitLab can issue a short-lived **OIDC** identity token per job, which AWS, Azure and Google Cloud can exchange for temporary credentials restricted to a specific repository and branch ([[c14-pipeline-secrets]]). Do not expose secrets to workflows triggered by pull requests from forks. Run secret scanning (gitleaks, GitHub push protection) on every commit ([[c9-ci-secret-scanning]]), and when a secret leaks, **rotate it first**: removing it from Git history does not undo copies already cloned or cached.

## In real systems

A typical pipeline for a Java service: gitleaks runs on every push; the build runs unit tests, Semgrep or CodeQL, and a dependency check; the image is built from a digest-pinned base with secret mounts for private registries; Trivy fails the job on fixable critical findings; Syft produces an SBOM stored with the artifact; cosign signs the image; deployment uses OIDC credentials. In the cluster, namespaces enforce the `restricted` Pod Security Standard, Kyverno only admits signed images from the company registry, NetworkPolicies default to deny, and External Secrets pulls credentials from a cloud secret manager. A nightly job rescans running images.

## Trade-offs and alternatives

Every gate adds pipeline time and potential false positives; block only on findings developers can act on. Distroless images shrink attack surface but remove the shell, so debugging needs `kubectl debug` with an ephemeral container. `readOnlyRootFilesystem` breaks applications that write to arbitrary paths until you add writable volumes. Managed secret services cost money and add a dependency at start-up, but give rotation and audit logs that Kubernetes Secrets lack. Scanners disagree because their databases differ; pick one as the source of truth for gating.

## Common mistakes

- **Deleting a secret in a later layer.** It remains in the earlier layer. Fix: secret mounts, or multi-stage builds that never copy it into the final stage.
- **Treating base64 as encryption.** Fix: RBAC on Secrets, encryption at rest, external secret managers.
- **Scanning once.** Fix: scheduled rescans and regular rebuilds on patched bases.
- **Blocking on everything.** Teams learn to skip the scanner. Fix: block on fixable high/critical; report the rest.
- **NetworkPolicy on a CNI that ignores it.** Fix: confirm the plugin supports policies and test that blocked traffic is actually blocked.
- **Mounting the Docker socket for convenience.** Fix: use rootless or daemonless builders (BuildKit rootless, Kaniko) in CI.

## Interview perspective

**"What is DevSecOps?"** Security integrated into each pipeline stage, automated and owned by delivery teams; mention shift left plus continued monitoring in production.

**"How do you secure a container image?"** Multi-stage build, minimal pinned base, non-root user, no secrets in layers, scan with fail thresholds, SBOM, signing, and run with dropped capabilities and a read-only filesystem.

**"Why is `ENV PASSWORD=...` bad even in a private registry?"** Anyone with pull access sees it with `docker inspect`; registries get shared, mirrored and leaked; and rotation means rebuilding images.

**"Are Kubernetes Secrets secure?"** Only as secure as RBAC and etcd encryption make them — they are encoded, not encrypted.

```quiz
Q: A Dockerfile runs `RUN curl -H "Authorization: $TOKEN" ... > key && ...` and a later step runs `RUN rm key`. Is the key gone from the image?
- [ ] Yes, `rm` deletes it from the image
- [x] No, it is still stored in the earlier layer and can be extracted
- [ ] Yes, as long as the image is pushed to a private registry
- [ ] No, but only because Docker caches the build on the build machine
> Each `RUN` produces a layer; deleting a file later adds a "whiteout" in a new layer but leaves the original layer intact. Anyone who pulls the image can extract that layer. A private registry limits who can pull but does not remove the data; build cache is a separate issue.
```

```quiz
Q: A scan shows a critical CVE in an OS package with no fixed version available. Your pipeline uses `--ignore-unfixed --exit-code 1`. What happens and why is that reasonable?
- [x] The build passes; failing it would give developers nothing to fix, so the finding is reported and tracked instead
- [ ] The build fails because critical findings always fail
- [ ] The scanner deletes the package
- [ ] The CVE is removed from the database
> `--ignore-unfixed` excludes findings without a patched version from the exit-code decision. The risk still exists and should be tracked or mitigated, but blocking every build on an unfixable issue only teaches teams to bypass the gate.
```

```quiz
Q: Which namespace label makes Kubernetes reject Pods that run as root or keep Linux capabilities?
- [ ] `pod-security.kubernetes.io/enforce: baseline`
- [x] `pod-security.kubernetes.io/enforce: restricted`
- [ ] `pod-security.kubernetes.io/warn: restricted`
- [ ] `networking.k8s.io/policy: deny`
> The `restricted` standard requires non-root and dropping capabilities; `baseline` only blocks known escalations such as privileged mode and host namespaces. The `warn` mode reports violations but still admits the Pod.
```

## Practice

1. Scan a public image such as `eclipse-temurin:21-jdk` and `eclipse-temurin:21-jre-alpine` with Trivy and compare the number of findings. Explain the difference.
2. Build the bad Dockerfile above with a fake token and find the token using `docker history --no-trunc` and `docker inspect`. Then rebuild with a secret mount and confirm it is gone.
3. Apply the `restricted` label to a test namespace and deploy a Pod without a securityContext. Read the rejection message and fix the spec until it is admitted.
4. Write a GitHub Actions job that authenticates to AWS with OIDC instead of stored access keys.

## Quick revision {#quick-revision}

- DevSecOps: security automated into every stage, owned by delivery teams; shift left and keep monitoring right.
- SAST (code), SCA (dependencies), image scanning, IaC scanning, DAST (running app), runtime detection.
- CVE = disclosed vulnerability id; CVSS severity. Scanners match OS packages and app dependencies against databases.
- Gate on fixable HIGH/CRITICAL (`--severity`, `--ignore-unfixed`, `--exit-code 1`); rescan deployed images regularly.
- SBOM (SPDX, CycloneDX) = component inventory; answers "where do we use X?" fast. Sign images (cosign).
- Docker: multi-stage, minimal pinned base, `USER` non-root, `--read-only`, `--cap-drop ALL`, `no-new-privileges`; never `--privileged` or the Docker socket.
- Kubernetes: securityContext, Pod Security Admission (`privileged`/`baseline`/`restricted`), least-privilege RBAC, NetworkPolicy (needs CNI support), Secrets are only base64.
- Secrets: never in `ARG`/`ENV`/layers; BuildKit `--mount=type=secret`; Compose secrets at `/run/secrets/`; CI secret stores, OIDC, no secrets for fork PRs; rotate on leak.

## Key takeaways {#key-takeaways}

- Security found in the pipeline is far cheaper than security found after release.
- An image's vulnerability status changes over time, so scanning must repeat and images must be rebuilt.
- Hardening is about limiting what an attacker inherits: fewer packages, no root, no capabilities, no writable filesystem.
- Kubernetes defaults favour compatibility; Pod Security Admission, RBAC and NetworkPolicy make the secure choice the enforced one.
- Anything written into an image layer or its metadata should be considered public to everyone who can pull the image.
- Short-lived credentials (OIDC) and rotation beat any amount of careful handling of long-lived keys.
