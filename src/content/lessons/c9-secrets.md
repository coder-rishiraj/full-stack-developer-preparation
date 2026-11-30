---
summary: Database passwords, API keys and signing keys are the credentials your services use to prove who they are, and a leaked one is often a breach in itself. You will learn how to keep secrets out of code, images and logs, load them at runtime from a secrets manager or Vault, catch leaks with scanners in CI, rotate without downtime, and scope each credential to the least it needs.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why secrets in source code, container images, environment files and logs leak, and how each leak path works
  - Design runtime secret ingestion for a Spring Boot service from AWS Secrets Manager, Vault or Kubernetes
  - Configure pre-commit and CI secret scanning with tools such as gitleaks, TruffleHog and GitGuardian, and respond correctly to a detected leak
  - Plan a zero-downtime rotation for a database password or API key
  - Apply least privilege to credentials, preferring short-lived, workload-identity credentials over long-lived keys
---

## Introduction

Your service talks to a PostgreSQL database, calls a payment provider, signs JSON Web Tokens (JWTs) and pushes files to object storage. Each of those needs a **secret**: a value that grants access simply by being known. Database passwords, API keys, OAuth client secrets, private keys and webhook signing keys are all secrets. Unlike a user's password, which a human types, these are used by machines, so they have to be stored somewhere the program can read them.

That "somewhere" is where things go wrong. The easiest place is the code: a constant in `application.yml`, a `.env` file committed "just for now". From there the value is copied into every clone of the repository, every CI log that prints configuration, every container image built from it, and stays in git history forever. Public repositories are scanned by attackers within minutes of a push; cloud keys leaked on GitHub are routinely abused to run cryptocurrency miners before the developer notices. Private repositories are not safe either: they are cloned onto laptops, mirrored into CI systems and accessible to every past contractor.

**Secrets management** is the discipline of handling these values so that a leak is unlikely, detected quickly when it happens, and cheap to recover from. It rests on five practices, each a section of this lesson: keep secrets out of git, images and logs; load them at runtime from a dedicated store; scan for leaks continuously; rotate them; and give each credential only the access it needs.

## Before you start

- **Spring Boot configuration** — that properties come from files, environment variables and other sources in a defined order. The Spring lessons in Track C cover this; [[c9-spring-security]] is a good anchor.
- **Kubernetes and containers basics** — what a pod, a container image and an environment variable in a pod spec are. See [[c14-kubernetes]].
- **Cloud identity** — what an IAM role is. See [[c15-iam]].
- **Password hashing** — useful contrast: user passwords are hashed because the server only checks them; service secrets cannot be hashed because the service must present them. See [[c9-password-hashing]].

## The intuition

Think of a secret as a physical key to a building. Hard-coding it is like having the key cut into the front door of every copy of the building's blueprints. Putting it in a secrets manager is like keeping keys in a staffed key office: employees show their badge, sign for the one key they need, and the office logs who took what. Rotation is changing the locks on a schedule and after anyone loses a key. Least privilege is cutting keys that open one room, not a master key for the whole building.

The analogy stops in one place: a copied digital secret leaves no trace. A physical key is either in your pocket or not; a leaked API key works identically for you and the attacker, and nobody notices unless the provider's logs are watched. That is why detection and rotation matter as much as storage.

## No Secrets in Git, Images or Logs {#c9-no-secrets-in-git}

This rule is about the places secrets leak *from*. Each of the three has its own mechanism, and knowing the mechanism is what lets you avoid it.

### Git: history is forever

Git stores every version of every file. If a commit adds `DB_PASSWORD=s3cr3t` and the next commit removes it, the value is still in the repository: in the first commit's tree, in every clone, every fork, and every CI cache that fetched it. Deleting the line fixes nothing. Rewriting history with `git filter-repo` or BFG Repo-Cleaner removes it from *your* copy, but clones and forks made before the rewrite still contain it, and hosting providers may keep cached views for a while.

The consequence is a rule worth memorising: **once a secret has been pushed, treat it as compromised and rotate it.** Rewriting history is cleanup, not remediation.

Prevention is cheaper:

- Keep configuration that differs by environment in placeholders: `spring.datasource.password=${DB_PASSWORD}` is safe to commit; the value is not.
- Add `.env`, `*.pem`, `*.key`, `application-local.yml` and similar to `.gitignore` from the first commit, and commit a `.env.example` with fake values so newcomers know which variables exist.
- Run a secret scanner as a pre-commit hook (next sections), so the secret never reaches a commit.

### Images: layers remember

A container image is a stack of layers, each the filesystem diff of one build step. A `Dockerfile` that copies in a key, uses it, then deletes it in a later step still ships the key in the earlier layer, and anyone who can pull the image can extract it. Build arguments are no better: `ARG NPM_TOKEN` followed by `RUN npm install` records the value in image metadata visible with `docker history`, and `ENV` bakes it into every container.

The fixes are to never put secrets in the image at all, and inject them when the container *runs*. When a build step really needs a credential (pulling from a private package registry), use BuildKit secret mounts, which expose a file only during that one `RUN` step and never write it into a layer:

```dockerfile title="Dockerfile"
# syntax=docker/dockerfile:1
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
# The token is mounted at /run/secrets/maven_settings only for this step.
RUN --mount=type=secret,id=maven_settings,target=/root/.m2/settings.xml \
    ./mvnw -q package -DskipTests
```

It is built with `docker build --secret id=maven_settings,src=$HOME/.m2/settings.xml .`. Scanning images in CI (TruffleHog and others can scan image layers) catches what slips through. The same applies to virtual machine images; see [[c15-no-secrets-in-ami]].

### Logs: the leak nobody plans

Logs are copied to more places than any other data: log aggregators, support tickets, screenshots, third-party monitoring. Secrets reach them through ordinary code: logging a configuration object at startup, an exception message that includes a connection string, a request logger that records `Authorization` headers or query strings containing `api_key=`. Distributed traces carry HTTP headers too.

Two defences work together. First, make secrets hard to print: wrap them in a type whose `toString` hides the value. Second, scrub as a safety net at the logging layer. The program below shows both.

```java title="Main.java"
import java.util.Map;
import java.util.regex.Pattern;

public class Main {
    // A wrapper whose toString can never print the value, even by accident.
    record Secret(String value) {
        @Override public String toString() { return "Secret[****]"; }
    }

    record DbConfig(String url, String user, Secret password) {}

    static final Pattern URL_PASSWORD = Pattern.compile("(://[^:/@]+:)[^@]+@");
    static final Pattern KEY_VALUE = Pattern.compile(
            "(?i)(password|secret|token|api[_-]?key)=([^&\\s]+)");

    static String redact(String line) {
        String out = URL_PASSWORD.matcher(line).replaceAll("$1****@");
        return KEY_VALUE.matcher(out).replaceAll("$1=****");
    }

    static Secret require(Map<String, String> env, String name) {
        String v = env.get(name);
        if (v == null || v.isBlank()) {
            // Fail at startup, naming the variable but never echoing a value.
            throw new IllegalStateException("Missing required secret: " + name);
        }
        return new Secret(v);
    }

    public static void main(String[] args) {
        Map<String, String> env = Map.of("DB_PASSWORD", "s3cr3t-Pa55");
        DbConfig cfg = new DbConfig("jdbc:postgresql://db:5432/app", "app",
                require(env, "DB_PASSWORD"));
        System.out.println(cfg);

        System.out.println(redact("connecting to postgres://app:s3cr3t-Pa55@db:5432/app"));
        System.out.println(redact("GET /callback?code=abc&api_key=AKIA123&page=2"));

        try {
            require(env, "STRIPE_API_KEY");
        } catch (IllegalStateException e) {
            System.out.println(e.getMessage());
        }
    }
}
```

```output
DbConfig[url=jdbc:postgresql://db:5432/app, user=app, password=Secret[****]]
connecting to postgres://app:****@db:5432/app
GET /callback?code=abc&api_key=****&page=2
Missing required secret: STRIPE_API_KEY
```

Records generate a `toString` that prints every component, which is exactly how secrets end up in logs. Overriding `toString` on `Secret` means printing `DbConfig` is safe. The `redact` function catches the two most common shapes, credentials in URLs and `key=value` pairs, and would sit in a logging appender or filter in a real application. The `require` helper reads a variable the way a real service reads `System.getenv()` (a `Map` here so the example is self-contained), fails fast with a clear message if it is missing, and never echoes a value. Regex scrubbing is a safety net, not a guarantee: it misses formats it does not know, which is why the type-level wrapper comes first.

Spring Boot helps too: since 3.0, the `/actuator/env` and `/actuator/configprops` endpoints mask all values by default (`management.endpoint.env.show-values=never`).

## Runtime Ingest from Secrets Manager or Vault {#c9-runtime-secret-ingest}

**Runtime ingestion** means the application obtains its secrets when it starts (or while running) from a dedicated store, instead of carrying them in its code or image. The store is a **secrets manager**: a service that keeps secrets encrypted at rest, controls who can read each one, logs every access, and supports versioning and rotation. Common choices are AWS Secrets Manager ([[c15-secrets-manager]]), Google Secret Manager, Azure Key Vault and HashiCorp Vault.

### How the application proves who it is

A secrets manager raises an obvious question: the application needs a credential to fetch its credentials. The answer is **workload identity**: the platform vouches for the workload, so no bootstrap secret has to be stored.

- On AWS, an EC2 instance profile, ECS task role or EKS pod identity (or IAM Roles for Service Accounts, IRSA) gives the process temporary AWS credentials automatically. The application's IAM role is allowed to read `prod/orders/db` and nothing else.
- With Vault, the Kubernetes auth method lets a pod log in with its service-account token; Vault verifies it with the Kubernetes API and returns a short-lived Vault token bound to a policy.

### Three delivery patterns

**1. The application fetches directly.** Spring Boot can import secrets as configuration at startup. With Spring Cloud AWS 3.x:

```properties title="application.properties"
spring.config.import=aws-secretsmanager:prod/orders/db
spring.datasource.url=jdbc:postgresql://orders-db:5432/orders
# Keys inside the JSON secret become properties, e.g. {"username": ..., "password": ...}
spring.datasource.username=${username}
spring.datasource.password=${password}
```

Spring Cloud Vault offers the equivalent with `spring.config.import=vault://`. The secret arrives in memory only, never on disk, and the service fails to start if it cannot fetch it, which is usually what you want.

**2. The platform injects.** Kubernetes can expose a `Secret` object as environment variables or as files in a mounted volume:

```yaml title="deployment.yaml"
env:
  - name: DB_PASSWORD
    valueFrom:
      secretKeyRef:
        name: orders-db
        key: password
```

The **External Secrets Operator** or the Secrets Store CSI Driver keep those Kubernetes Secrets synchronised from AWS Secrets Manager or Vault, so the source of truth stays in the secrets manager. Mounted files are generally preferred over environment variables: environment variables are inherited by child processes, show up in crash dumps and `/proc/<pid>/environ`, and are more often printed by diagnostics; mounted secret files are also updated in place when the Secret changes (environment variables are not).

> [!WARNING] Kubernetes Secrets are not encrypted by default
> A Kubernetes `Secret` stores values Base64-encoded, which is an encoding, not encryption. Anyone with read access to Secrets in the namespace, or to the cluster's etcd storage or its backups, can read them. Enable encryption at rest for Secrets (an `EncryptionConfiguration`, ideally with a KMS provider), restrict `get`/`list` on Secrets with RBAC, and see [[c14-k8s-security-basics]].

**3. A sidecar or agent writes files.** The Vault Agent injector runs beside the application, authenticates, fetches and renews secrets, and writes them to a shared in-memory volume. The application reads a file and needs no Vault client.

### Dynamic secrets

The strongest form of runtime ingestion is **dynamic secrets**: instead of storing a long-lived database password, Vault's database secrets engine creates a brand-new database user with a lease (for example, one hour) whenever the application asks, and drops it when the lease expires. Every instance has its own credential, the audit log ties each one to a workload, and a leaked credential stops working on its own. The cost is that the application (or its connection pool) must handle renewal or reconnect with new credentials, and the database must permit frequent user creation.

### Failure handling

The secrets manager becomes a startup dependency. Plan for it: cache fetched values in memory with a time-to-live, so a brief outage does not break running instances; replicate the store across regions for multi-region services; and document a **break-glass** procedure (a sealed emergency credential, held by named people, whose use is audited and triggers rotation) for the day the secrets manager itself is down.

## CI/CD Scanning: GitGuardian & TruffleHog {#c9-ci-secret-scanning}

**Secret scanning** is automated detection of credentials in code, commits, images and logs. It accepts that humans make mistakes and puts a net under them at several points: on the developer's machine before a commit, in the pipeline before a merge, and continuously over everything already pushed.

### How scanners find secrets

Scanners combine two techniques. **Pattern detectors** recognise known formats: AWS access key ids start with `AKIA`, GitHub personal access tokens with `ghp_`, Stripe live keys with `sk_live_`, private keys with `-----BEGIN ... PRIVATE KEY-----`. **Entropy analysis** flags long random-looking strings assigned to names like `secret` or `token`, which catches formats without a known prefix but produces more false positives. Better tools add context: they ignore obvious test fixtures, and some **verify** a candidate by making a harmless authenticated call to the provider to see whether the key is live.

### The tools

| Tool | What it is | Typical use |
|---|---|---|
| gitleaks | Open-source, fast, regex rules in a TOML file | Pre-commit hook and CI step |
| TruffleHog | Open-source scanner with hundreds of detectors and live verification | CI, scanning full git history, S3 buckets, Docker images |
| GitGuardian (`ggshield`) | Commercial platform with a CLI and a dashboard | Org-wide monitoring, incident workflow, pre-commit and CI |
| GitHub secret scanning | Built into GitHub, with push protection | Blocks known token formats at `git push`; alerts providers |

Many providers participate in GitHub's partner programme: when their token format is pushed to a public repository, the provider is notified and may revoke the key automatically.

### Where to put scanning

1. **Pre-commit** on developer machines (gitleaks or `ggshield` via the `pre-commit` framework). Catches the secret before it exists in history, which is the only point where no rotation is needed. Developers can skip hooks, so this cannot be the only layer.
2. **CI on every pull request**, scanning only the new commits, failing the build on a verified or high-confidence finding:

```yaml title=".github/workflows/secrets.yml"
name: secret-scan
on: [pull_request]
jobs:
  trufflehog:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
        with:
          fetch-depth: 0   # full history so the PR's commit range can be diffed
      - uses: trufflesecurity/trufflehog@main
        with:
          extra_args: --results=verified,unknown
```

In production you would pin the action to a release tag or commit rather than `@main`. Without arguments for base and head, the TruffleHog action scans the pull request's commit range by default; check its README for the version you pin, as its options change.

3. **Scheduled full-history and image scans**, because new detectors are released and old repositories were never scanned.

### When the scanner fires

A finding on a pushed commit is an incident, and the order of steps matters:

1. **Revoke or rotate the secret first.** The goal is to make the leaked value useless; everything else can wait.
2. Check the provider's access logs for use of the key between the push and the revocation.
3. Remove it from the code and replace it with a runtime reference.
4. Optionally rewrite history, accepting that clones may still contain it.
5. Record why it happened and fix the process (missing hook, missing `.gitignore` entry).

False positives are handled with explicit, reviewed allowlists (a `.gitleaksignore` file or inline annotations for test fixtures), not by turning detectors off.

## Secret Rotation {#c9-secret-rotation}

**Rotation** is replacing a secret with a new value and retiring the old one. It limits how long a leaked value stays useful, ensures departed staff and decommissioned systems lose access, and proves you *can* rotate, which you will need to do under pressure after an incident. A secret that has never been rotated usually cannot be rotated quickly, because nobody knows every place it is used.

### Why naive rotation causes outages

Changing a database password in one step has a gap: the moment the database accepts only the new password, every running instance that still holds the old one fails to open new connections. Restarting instances to pick up the new value takes time, and there will always be one instance that did not get it. Zero-downtime rotation needs a period in which **both** old and new credentials work.

### The dual-credential pattern

```mermaid title="Zero-downtime rotation with two valid credentials"
sequenceDiagram
    participant R as Rotation job
    participant SM as Secrets manager
    participant DB as Database
    participant App as App instances
    R->>DB: Create or reset credential B
    R->>SM: Store B as pending
    R->>DB: Test login with B
    R->>SM: Promote B to current (A becomes previous)
    App->>SM: Refresh secret (TTL expiry or restart)
    App->>DB: New connections use B
    R->>DB: After grace period, disable A
```

The steps mirror AWS Secrets Manager's rotation lifecycle (`createSecret`, `setSecret`, `testSecret`, `finishSecret`). Two database strategies implement them:

- **Alternating users**: two database users (`orders_a`, `orders_b`) with identical grants. Each rotation resets the password of the user *not* currently in use and switches to it. Old connections keep working because their user still exists and still has its old password.
- **Single user**: change the one user's password. Simpler, but existing connections survive while new ones with the old password fail, so a short error window remains unless the application retries with a refreshed secret.

API keys work the same way when the provider allows two active keys at once: create key 2, deploy it, verify traffic has moved (provider dashboards show last-used times), then delete key 1. Signing keys use **key ids**: publish the new public key alongside the old one (for JWTs, both appear in the JWKS document; see [[c9-jwt-jwks]]), start signing with the new key, and remove the old key only after every token it signed has expired.

### The application side

Rotation only works if applications pick up new values without a redeploy. Options are re-reading the secret when its cache TTL expires; reconnecting with a fresh secret when authentication fails; or a rolling restart triggered by the rotation event. Connection pools such as HikariCP hold connections open for up to `maxLifetime` (30 minutes by default), so a grace period shorter than that can break pooled connections in the single-user strategy.

How often to rotate depends on the secret: dynamic secrets rotate every lease; static database passwords and API keys typically every 30–90 days under policy; and every secret **immediately** after a leak, a suspected compromise, or the departure of someone who had access to it. AWS's managed rotation for its own databases, covered in [[c15-secrets-rotation]], removes most of the scripting.

## Least-Privilege Credentials {#c9-least-privilege-credentials}

**Least privilege** means each credential grants only the access its holder needs, to only the resources it needs, for only as long as it needs it. It does not prevent leaks; it limits the **blast radius** when one happens. A leaked read-only key for one bucket is an incident; a leaked administrator key for the whole cloud account can end a company.

### Narrow the scope

- **Per service, per environment.** The orders service in production has its own database user and its own secrets, distinct from the billing service and from staging. A staging leak then cannot touch production, and audit logs show which service did what. Developers' laptops never hold production credentials.
- **Minimal grants.** The orders database user gets `SELECT, INSERT, UPDATE` on its own schema, not `SUPERUSER` and not DDL rights; migrations run under a separate, more privileged user used only by the migration job. A reporting job gets a read-only user on a replica.
- **Scoped API keys.** Most providers offer restricted keys (Stripe restricted keys, GitHub fine-grained tokens with one repository and specific permissions). Use them rather than the account's master key.
- **Narrow secret access.** The IAM policy or Vault policy lets a service read *its* secret paths only. A Vault token with `path "secret/*"` in every pod turns any one compromised pod into a compromise of everything.

### Shorten the lifetime

Long-lived credentials are the biggest single risk, because a leak stays valuable until someone notices. Replace them wherever the platform allows:

- **Cloud workloads** use roles (instance profiles, task roles, pod identity) that issue credentials valid for minutes to hours and refreshed automatically, instead of long-lived access keys. See [[c15-iam-policies-least-privilege]].
- **CI/CD pipelines** use OpenID Connect (OIDC) federation: GitHub Actions, GitLab and others can present a signed token for the specific repository and branch, which the cloud exchanges for short-lived credentials. No cloud key is stored in the CI system. [[c14-secrets-in-pipelines]] covers the setup.
- **Databases** use dynamic secrets (Vault) or IAM database authentication (AWS RDS issues 15-minute auth tokens).
- **Humans** get access through single sign-on with time-bound elevation, not shared static passwords.

### Verify it

Privileges drift upward: someone adds a permission to unblock a deploy and nobody removes it. Review grants periodically, use tools that report unused permissions (AWS IAM Access Analyzer, for example), alert on unusual secret access in the audit log, and make "which credentials can this service use, and what can each do?" a standard question in design review.

## In real systems

A typical well-run Spring Boot service on Kubernetes in AWS looks like this: no secret values anywhere in the repository, only `${...}` placeholders; gitleaks in a pre-commit hook and TruffleHog plus GitHub push protection in CI; the pod runs under a service account mapped to an IAM role that can read only `prod/orders/*` in Secrets Manager; the External Secrets Operator syncs those into Kubernetes Secrets mounted as files, or Spring Cloud AWS reads them directly at startup; the database password rotates monthly through the alternating-users strategy, and the payment provider key rotates quarterly; CI deploys with OIDC-federated credentials; and the logging configuration masks known secret fields. When a scanner fires, an on-call runbook says exactly how to revoke each kind of secret.

## Trade-offs and alternatives

A secrets manager adds a dependency (outages, latency at startup, cost per API call), operational work (policies, rotation functions, break-glass), and a high-value target that must itself be hardened. In return, secrets leave the code, every access is audited, and rotation becomes routine. For almost any production system this is a good trade.

Alternatives fit narrower cases. Encrypted files in git (Mozilla SOPS, Bitnami Sealed Secrets) suit GitOps workflows: ciphertext is committed and decrypted in the cluster, but the decryption key now needs managing, and rotation still means re-encrypting. Platform-native environment variables (a PaaS's config settings) are acceptable for small systems if access to the dashboard is controlled, though they lack versioning and fine-grained audit. Cloud parameter stores are cheaper than full secrets managers but have fewer rotation features; [[c15-secrets-vs-param-store]] compares them.

## Common mistakes

- **Committing a `.env` "temporarily".** It is in history forever. Rotate it, then add the file to `.gitignore`.
- **Deleting the line and calling it fixed.** The value is in every clone. Rotate first.
- **Believing Base64 in a Kubernetes Secret is encryption.** It is not; enable encryption at rest and RBAC.
- **`ARG`/`ENV` for build credentials.** They end up in image metadata. Use BuildKit secret mounts.
- **Logging configuration objects or full request headers.** Wrap secrets so `toString` masks them and scrub logs.
- **Sharing one credential across services or environments.** A single leak then compromises everything, and audit logs cannot tell services apart.
- **Long-lived cloud keys in CI.** Use OIDC federation for short-lived credentials.
- **Rotation that requires a coordinated outage.** Design dual-credential windows so rotation is boring.

## Interview perspective

**"How do you store a database password for a Spring Boot service?"** A good answer: not in the repository; in a secrets manager; the service authenticates with workload identity (an IAM role, Vault Kubernetes auth); the password is loaded at startup via `spring.config.import` or injected as a mounted file; rotation is automated; the database user has minimal grants.

**"A developer pushed an AWS key to GitHub. What do you do?"** Deactivate the key immediately, check CloudTrail for its use, remove it from the code, then clean history. Interviewers listen for *revoke first*; candidates who start with `git filter-repo` miss the point.

**"How do you rotate without downtime?"** Two valid credentials during a grace period: create the new one, distribute it, verify traffic moved, revoke the old. Mention alternating users or JWKS key ids as concrete forms.

**"Are Kubernetes Secrets secure?"** They are Base64, not encrypted, unless encryption at rest is enabled; access is governed by RBAC; many teams source them from an external secrets manager.

## Practice

1. Take the `Secret` and `redact` program and add a detector for `Authorization: Bearer <token>` headers. Write three test lines, including one that should *not* be redacted.
2. List every place the database password for a service you know currently exists (repository, CI variables, laptops, images, logs). For each, decide whether it should exist and how to remove it.
3. Design a rotation for a third-party API key where the provider allows only one active key. What window of failure is unavoidable, and how would you minimise it?
4. Write an IAM-style policy, in prose, for a reporting job that reads one table nightly. Which credential type would you use and how long should it live?

```quiz
Q: A secret was committed, pushed, and removed in the very next commit an hour later. What is the correct first action?
- [ ] Rewrite git history to remove the commit
- [x] Revoke or rotate the secret
- [ ] Nothing, since the latest commit no longer contains it
> The value remains in the earlier commit and in every clone or fork made in that hour, and public pushes are scanned by attackers within minutes. Making the value useless is the only remediation; history rewriting is optional cleanup afterwards.
```

```quiz
Q: Why does a zero-downtime database password rotation need two valid credentials at once?
- [ ] Databases require a backup password
- [x] Running instances still hold the old value until they refresh, so it must keep working during the switch
- [ ] It doubles the strength of authentication
> Instances pick up the new secret at different times. If the old credential stopped working immediately, any instance not yet refreshed would fail to open connections. The old credential is disabled only after a grace period.
```

```quiz
Q: What does a Kubernetes Secret give you by default?
- [ ] Encryption of the value in etcd with a cluster key
- [x] Base64 encoding plus RBAC-controlled access, with encryption at rest only if configured
- [ ] Automatic rotation from a cloud secrets manager
> Base64 is reversible by anyone. Encryption at rest needs an EncryptionConfiguration, and syncing from an external store needs an operator such as External Secrets.
```

## Quick revision {#quick-revision}

- A secret grants access by being known: DB passwords, API keys, client secrets, private and signing keys.
- Git keeps history forever; a pushed secret is compromised; rotate first, rewrite history second.
- Images: deleted files persist in layers; `ARG`/`ENV` show in metadata; use BuildKit `--mount=type=secret` and inject at runtime.
- Logs: mask with a wrapper type whose `toString` hides the value, scrub as a safety net, mask actuator endpoints.
- Runtime ingest: secrets manager or Vault; workload identity instead of bootstrap secrets; `spring.config.import`, mounted files, External Secrets, Vault Agent.
- Kubernetes Secrets are Base64; enable encryption at rest and tight RBAC.
- Dynamic secrets: per-instance credentials with a lease that expire on their own.
- Scanning: pre-commit (gitleaks, ggshield), CI (TruffleHog with verification), push protection, scheduled history and image scans.
- Rotation: dual-credential window (alternating users, two API keys, JWKS key ids); apps refresh via TTL, retry or rolling restart.
- Least privilege: per service and environment, minimal grants, scoped keys, short-lived role and OIDC credentials, periodic review.

## Key takeaways {#key-takeaways}

- Secrets leak through code, history, images and logs; each path has a specific fix, and pushed secrets must be rotated.
- Load secrets at runtime from a dedicated store, authenticated by workload identity rather than another stored secret.
- Scanning in several layers catches the mistakes people will make; revoke first when it fires.
- Rotation is routine only if two credentials can be valid at once and applications refresh without redeploying.
- Least privilege and short lifetimes decide how bad a leak is; prefer credentials that expire on their own.
