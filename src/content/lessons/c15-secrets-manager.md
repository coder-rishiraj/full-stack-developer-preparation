---
summary: AWS Secrets Manager stores credentials such as database passwords and API keys encrypted with KMS, controls access with IAM, logs every read, and can rotate them automatically. You will learn how applications fetch secrets at runtime, how rotation works without downtime, when Parameter Store is the better choice, and why secrets must never be baked into images or user data.
difficulty: intermediate
minutes: 45
objectives:
  - Explain what Secrets Manager stores, how it encrypts secrets and how access is authorized and audited
  - Implement runtime secret retrieval with caching that survives rotation
  - Trace the four steps of a rotation and the AWSCURRENT, AWSPENDING and AWSPREVIOUS labels
  - Choose between Secrets Manager and SSM Parameter Store for a given value
  - Identify where secrets leak through AMIs, container images and EC2 user data, and design around it
---

## Introduction

A backend service needs secrets: the database password, a payment provider's API key, the signing key for webhooks. The easy places to put them — `application.properties`, a `.env` file, an environment variable in a Dockerfile — all share one flaw: the secret ends up copied into places you do not control. It lands in Git history, in every build of the container image, in CI logs, on laptops. Once there, it cannot be recalled, and changing it means redeploying everything that contains it.

**AWS Secrets Manager** is a managed store for such values. A secret is encrypted at rest with an AWS Key Management Service (KMS) key, readable only by IAM principals you allow, and every read is recorded in CloudTrail. Applications fetch the value **at runtime** over an authenticated API call instead of carrying it in their artifacts. Secrets Manager can also **rotate** secrets on a schedule: generate a new password, set it on the database and publish it, with no human ever seeing it.

This lesson is the AWS-specific follow-on to [[c9-secrets]], which covers secret-management principles in general, and it connects to [[c14-devsecops]] for pipeline concerns.

## Before you start

- [[c15-iam]] — roles and policies; reading a secret is an IAM-authorized API call.
- [[c9-secrets]] — why secrets do not belong in code or Git.
- [[c14-docker-images]] — image layers, needed for the section on baked-in secrets.
- [[c15-ec2]] helps for the user-data discussion.

## The intuition

Think of a hotel safe-deposit desk. You do not carry the valuables around; you prove who you are at the desk, the clerk checks the list of who may open box 42, writes your name in the ledger, and hands over the contents. If the hotel changes the lock combination at night, you are unaffected — you just ask the desk again next time.

Secrets Manager is the desk: IAM is the identity check, the secret's policy is the list, CloudTrail is the ledger, and rotation is changing the combination. The analogy is imperfect in one way that matters: once your application has read a secret, it holds a copy in memory. If it keeps that copy forever, rotation can break it, which is why caching strategy is a real topic below.

## What a secret is

A **secret** in Secrets Manager has a name (conventionally hierarchical, like `prod/orders/postgres`), an ARN, a KMS key, optional tags and resource policy, and one or more **versions**. Each version holds a value of up to 64 KB, either a string or binary. Database credentials are usually stored as a JSON string:

```json title="prod/orders/postgres"
{
  "engine": "postgres",
  "host": "orders.cluster-abc123.eu-west-1.rds.amazonaws.com",
  "port": 5432,
  "username": "orders_app",
  "password": "generated-by-rotation",
  "dbname": "orders"
}
```

Versions carry **staging labels**. `AWSCURRENT` marks the version applications should use; `AWSPREVIOUS` marks the one before; `AWSPENDING` marks a version being prepared during rotation. A read without a label returns `AWSCURRENT`.

**Encryption**: the value is encrypted with a KMS key — by default the AWS managed key `aws/secretsmanager`, or a customer managed key you control. A customer managed key adds a second lock: the caller needs both `secretsmanager:GetSecretValue` and `kms:Decrypt` on that key, and it is required if you share the secret with another account.

**Access**: a least-privilege identity policy names the exact secret:

```json title="orders-read-db-secret.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": "secretsmanager:GetSecretValue",
      "Resource": "arn:aws:secretsmanager:eu-west-1:111122223333:secret:prod/orders/postgres-*"
    }
  ]
}
```

The trailing `-*` is needed because Secrets Manager appends six random characters to every secret ARN (for example `prod/orders/postgres-Ab12Cd`), so that a deleted and recreated secret with the same name does not silently inherit old permissions.

**Deletion** is soft by default: a deleted secret enters a recovery window of 7 to 30 days (30 by default) during which it can be restored.

## Runtime Secret Injection {#c15-secrets-runtime-inject}

**Runtime secret injection** means the application receives its secrets when it starts or runs — from Secrets Manager, through IAM-authorized calls — rather than having them built into code, configuration files or images. There are two shapes: the application **fetches** the secret itself with the SDK, or the **platform injects** it (as an environment variable or a file) when it starts the container or function.

### Fetching with the SDK

With the AWS SDK for Java v2, reading a secret is one call. This fragment needs `software.amazon.awssdk:secretsmanager` and Jackson on the classpath:

```java title="DbCredentials.java"
SecretsManagerClient sm = SecretsManagerClient.create(); // credentials from the role
String json = sm.getSecretValue(r -> r.secretId("prod/orders/postgres")).secretString();
JsonNode s = new ObjectMapper().readTree(json);
String url = "jdbc:postgresql://" + s.get("host").asText() + ":" + s.get("port").asInt()
        + "/" + s.get("dbname").asText();
// Pass url, username and password to the connection pool; never log them.
```

The client has no keys configured; it uses the role of the instance, task or function through the default credential chain described in [[c15-iam-instance-profiles]]. That is the whole security chain: the role is allowed to read exactly this secret, and nothing secret is stored anywhere in the deployment.

In Spring Boot 3, Spring Cloud AWS can do this as part of configuration loading: `spring.config.import=aws-secretsmanager:prod/orders/postgres` makes the JSON keys available as properties, so `spring.datasource.password=${password}` resolves at startup.

### Caching and rotation

Calling `GetSecretValue` on every database query would add latency, cost (API calls are billed) and a dependency on Secrets Manager's availability for every request. Applications therefore **cache** the secret. But a cache that never expires misses rotation: after the password changes, the app keeps the old one until restart. The standard compromise is a time-to-live (TTL) plus invalidation on authentication failure. AWS publishes a caching client for Java (`aws-secretsmanager-caching-java`) that implements the TTL part; this self-contained program shows the logic with a fake store and a controllable clock, so its output is deterministic:

```java title="SecretCache.java"
import java.time.Duration;
import java.time.Instant;
import java.util.function.Supplier;

public class SecretCache {
    private final Supplier<String> fetcher;   // stands in for GetSecretValue
    private final Supplier<Instant> clock;
    private final Duration ttl;
    private String value;
    private Instant fetchedAt;

    SecretCache(Supplier<String> fetcher, Supplier<Instant> clock, Duration ttl) {
        this.fetcher = fetcher;
        this.clock = clock;
        this.ttl = ttl;
    }

    synchronized String get() {
        Instant now = clock.get();
        if (value == null || now.isAfter(fetchedAt.plus(ttl))) {
            value = fetcher.get();
            fetchedAt = now;
            System.out.println("  (fetched from Secrets Manager)");
        }
        return value;
    }

    // Called when the database rejects the cached password: rotation happened.
    synchronized void invalidate() { value = null; }

    // A fake store whose AWSCURRENT version changes when we "rotate".
    static String current = "pw-v1";
    static Instant now = Instant.parse("2026-12-01T10:00:00Z");

    public static void main(String[] args) {
        SecretCache cache = new SecretCache(() -> current, () -> now, Duration.ofMinutes(15));

        System.out.println("10:00 -> " + cache.get());
        now = now.plus(Duration.ofMinutes(5));
        System.out.println("10:05 -> " + cache.get());

        current = "pw-v2";                       // rotation finishes at 10:06
        now = now.plus(Duration.ofMinutes(2));
        System.out.println("10:07 -> " + cache.get() + "  (stale but still valid)");

        cache.invalidate();                      // login failed with old password
        System.out.println("10:07 -> " + cache.get());

        now = now.plus(Duration.ofMinutes(20));
        System.out.println("10:27 -> " + cache.get());
    }
}
```

```output
  (fetched from Secrets Manager)
10:00 -> pw-v1
10:05 -> pw-v1
10:07 -> pw-v1  (stale but still valid)
  (fetched from Secrets Manager)
10:07 -> pw-v2
  (fetched from Secrets Manager)
10:27 -> pw-v2
```

At 10:05 the cache serves the stored value without a call. At 10:07 the store has rotated but the cache still returns `pw-v1` — which works only if the old password stays valid for a while after rotation (the alternating-users strategy below guarantees this). When a login fails, `invalidate()` forces an immediate refetch instead of waiting out the TTL. At 10:27 the TTL has expired, so the cache refetches even without a failure. Connection pools such as HikariCP need the same idea: existing connections stay authenticated, and new connections should use a fresh password. The AWS Advanced JDBC Wrapper and the older Secrets Manager JDBC driver implement "retry with a refreshed secret on auth failure" for you.

### Platform injection

Most AWS compute services can inject the secret for you, which keeps the SDK out of your code:

| Platform | Mechanism | When the value is read |
|---|---|---|
| ECS | `secrets` in the container definition, `valueFrom` = secret ARN (optionally a JSON key) | When the task starts; rotation needs new tasks |
| EKS | Secrets Store CSI Driver with the AWS provider, or External Secrets Operator | Mounted file or synced Kubernetes Secret, refreshed on an interval |
| Lambda | AWS Parameters and Secrets Lambda Extension, a local HTTP cache on port 2773 | On demand, cached with a TTL |
| EC2 | SDK in the app, or a startup script that reads the secret into memory | Up to you |

For ECS, the **task execution role** (not the task role) needs `GetSecretValue`, because the ECS agent reads the secret before your container starts. The value appears as an environment variable inside the container. That is convenient, but it is a snapshot: after rotation, running tasks keep the old value until the service deploys new tasks. Environment variables are also visible to anyone who can run `docker inspect` on the host or read `/proc/<pid>/environ`, so for highly sensitive values a fetched-in-memory approach is stronger.

## Secret Rotation {#c15-secrets-rotation}

**Secret rotation** is replacing a secret's value with a new one on a schedule, updating both the place it is stored and the system that checks it (the database, the third-party API). Rotation limits the damage of an undetected leak: a password copied from a log last quarter stops working.

### How Secrets Manager rotates

Rotation is performed by a **rotation function**, a Lambda function. AWS provides templates for RDS, Aurora, Redshift and DocumentDB; for anything else (an API key at a payment provider) you write your own. Many managed services skip the Lambda entirely: RDS and Aurora can **manage the master user password** in Secrets Manager themselves (`--manage-master-user-password`), rotating it every 7 days by default. You configure a schedule (a number of days, or a cron or rate expression down to every four hours), and Secrets Manager invokes the function four times, once per step:

1. **`createSecret`** — generate a new value and store it as a new version labelled `AWSPENDING`.
2. **`setSecret`** — apply the pending value to the target, for example `ALTER USER orders_app WITH PASSWORD '...'`.
3. **`testSecret`** — log in with the pending value to prove it works.
4. **`finishSecret`** — move `AWSCURRENT` to the new version; the old one becomes `AWSPREVIOUS`.

```mermaid title="Staging labels during one rotation"
stateDiagram-v2
  [*] --> V1Current: before rotation
  V1Current --> V2Pending: createSecret adds v2 as AWSPENDING
  V2Pending --> V2Set: setSecret updates database
  V2Set --> V2Tested: testSecret logs in with v2
  V2Tested --> V2Current: finishSecret moves AWSCURRENT to v2, v1 becomes AWSPREVIOUS
  V2Current --> [*]
```

If a step fails, rotation stops and `AWSPENDING` stays on the unfinished version; `AWSCURRENT` still points at the working one, so readers are unaffected. Alarm on rotation failures (Secrets Manager emits events to EventBridge and CloudTrail), because a stuck rotation means the next one will also fail.

### Single user versus alternating users

The order above has a gap. Between `setSecret` (the database now has the new password) and the moment every application has refetched, applications holding the old password cannot open new connections. Two strategies deal with this:

| Strategy | How | Trade-off |
|---|---|---|
| **Single user** | Change the password of the one user in place | Simple; brief window where cached old passwords fail. Retry-on-auth-failure covers it |
| **Alternating users** | Two database users (`orders_app`, `orders_app_clone`); each rotation updates the *inactive* one and flips `AWSCURRENT` to it | Old credentials keep working until the next rotation; needs a superuser secret for the rotation function to clone the user |

Alternating users is what makes the stale-but-valid line in the caching example safe. Whichever strategy you choose, the rotation function needs network access to the database (in its VPC) and to the Secrets Manager endpoint (through a NAT gateway or a VPC interface endpoint).

### Rotation is not just a schedule

The most valuable rotation is often the unscheduled one: when a secret may have leaked, you rotate it immediately with `aws secretsmanager rotate-secret --secret-id prod/orders/postgres`. Having automated rotation means that emergency takes minutes and nobody needs to remember the procedure.

## Secrets Manager vs Parameter Store {#c15-secrets-vs-param-store}

**AWS Systems Manager Parameter Store** is another AWS service for storing configuration values, including encrypted ones. Both can hold a database password; the question is which fits a given value.

Parameter Store holds **parameters** in a hierarchy (`/prod/orders/feature-flags/new-checkout`) of three types: `String`, `StringList` and `SecureString`, which is encrypted with KMS. Standard parameters are free (up to 10,000 per account and region, 4 KB each); advanced parameters cost a small monthly fee and allow 8 KB values and expiry policies. Secrets Manager charges per secret per month (USD 0.40 in most regions at the time of writing) plus a per-API-call fee — check the current pricing page, as these numbers change.

| | Secrets Manager | Parameter Store |
|---|---|---|
| Purpose | Credentials with a lifecycle | General configuration, some secrets |
| Encryption | Always (KMS) | Only `SecureString` |
| Built-in rotation | Yes, with Lambda or managed by RDS | No |
| Max value size | 64 KB | 4 KB standard, 8 KB advanced |
| Cross-account sharing | Resource policy | Advanced tier, via AWS RAM |
| Multi-region replication | Yes, replica secrets | No |
| Cost | Per secret and per call | Standard tier free |
| Version labels | `AWSCURRENT`/`AWSPENDING`/`AWSPREVIOUS` | Version numbers and labels |

A workable rule: anything that is a **credential which should rotate** — database passwords, OAuth client secrets, keys you can re-issue — goes in Secrets Manager. **Configuration** — URLs, feature flags, timeouts — goes in Parameter Store as plain `String`. Static sensitive values that you will never rotate automatically (a licence key, say) can reasonably be a `SecureString` to save cost. The two services cooperate: Parameter Store can read a Secrets Manager secret through the path `/aws/reference/secretsmanager/<secret-name>`, so an application can use one API for both.

Outside AWS's own services, HashiCorp Vault is the common alternative, adding dynamic secrets (credentials created per request with a short lease) and multi-cloud support at the cost of running it.

## No Secrets in AMIs, Images or User Data {#c15-no-secrets-in-ami}

This rule says a secret must never be stored in a **machine image** (an Amazon Machine Image, AMI), a **container image**, or EC2 **user data**. All three are artifacts that get copied, shared and inspected far more widely than anyone intends, and none of them can be "un-leaked".

### Why each one leaks

**AMIs** are snapshots of a disk. A `.env` file or a credentials file present when the image was created is now in every instance launched from it, in every copy of the AMI across regions and accounts, and in the underlying EBS snapshots. AMIs and snapshots are shared deliberately (with other accounts) and occasionally by mistake (made public).

**Container images** are stacks of layers ([[c14-image-layers-cache]]). A secret added in one layer and deleted in the next is still present in the earlier layer; anyone who pulls the image can extract it. `ENV` and `ARG` values are visible in `docker history` and `docker inspect`. Images are pushed to registries, cached on every node and scanned by third-party tools.

**User data** is the script EC2 runs at first boot ([[c15-ec2-user-data-imds]]). It is not a secret store: any process on the instance can read it from the metadata service at `/latest/user-data`, and any IAM principal with `ec2:DescribeInstanceAttribute` can read it through the API. It also often ends up in CloudFormation templates and Terraform state.

```dockerfile title="Dockerfile (wrong)"
FROM eclipse-temurin:21-jre
# Visible to everyone who pulls the image, forever
ENV DB_PASSWORD=s3cr3t
COPY app.jar /app.jar
```

### What to do instead

Artifacts should be **identical across environments and contain no secrets**; the secret is joined to the running process at runtime by identity. Concretely:

- The image or AMI contains the application and, at most, the *name* of the secret (`prod/orders/postgres`), which is not sensitive.
- The instance, task or function has a role allowed to read that secret.
- The application (or the platform, as with ECS `secrets`) reads the value at startup and keeps it in memory.
- User data, if used, contains only commands such as "fetch the secret named X", never the value.

For secrets needed at **build** time — a token for a private Maven repository — use BuildKit secret mounts (`RUN --mount=type=secret,id=maven ...`), which expose the value to one build step without writing it to a layer; see [[c14-pipeline-secrets]] and [[c14-multi-stage]].

If a secret has already been baked in, deleting the artifact is not enough: assume it is compromised, **rotate it**, then rebuild the artifact cleanly. Image scanners and secret scanners in CI ([[c9-ci-secret-scanning]]) catch most of these before they ship.

## In real systems

A typical Spring Boot service on ECS Fargate: the RDS instance manages its master password in Secrets Manager; a separate application user's credentials live in `prod/orders/postgres` with alternating-user rotation every 30 days; the task definition injects them via `secrets`, or the app loads them with Spring Cloud AWS at startup; the task execution role can read only that secret ARN; the KMS key is customer managed so the security team controls who can decrypt; CloudTrail `GetSecretValue` events feed an anomaly alarm. Feature flags and endpoints live in Parameter Store. No secret appears in the image, the Terraform code, or the CI logs. For disaster recovery, the secret is replicated to a second region.

## Trade-offs and alternatives

Secrets Manager centralizes secrets, encrypts them, audits every read and rotates them, removing whole classes of leaks. The costs are a monthly fee per secret, a runtime dependency on an AWS API at startup (retry with backoff, and fail clearly if the secret cannot be read), and the complexity of rotation functions and caching. Parameter Store `SecureString` is cheaper for static secrets; Vault suits multi-cloud or dynamic-secret needs; Kubernetes Secrets alone are base64-encoded, not encrypted by default, and are best fed from Secrets Manager by an operator. For local development, a git-ignored `.env.local` with non-production values is fine; it should never hold production credentials.

## Common mistakes

- **Caching a secret forever.** The app breaks after rotation until restarted. Use a TTL and refetch on authentication failure.
- **`secretsmanager:GetSecretValue` on `*`.** Every service can read every secret. Scope to the secret ARN with `-*`.
- **Logging the secret**, for example printing the whole configuration at startup, or an exception message that includes a JDBC URL with an embedded password.
- **A hardcoded fallback password** "in case Secrets Manager is down". It becomes the real secret, in Git.
- **Granting the task role instead of the task execution role** for ECS `secrets`, so tasks fail to start with a permission error.
- **Rotation function without network access** to the database or the Secrets Manager endpoint, leaving `AWSPENDING` stuck.
- **Deleting an image that contained a secret and considering the matter closed.** Rotate first.

## Interview perspective

**"Where would you store a database password for a service on AWS?"** Secrets Manager, read at runtime through the service's IAM role, cached with a TTL, never in code, images or user data. Strong answers mention CloudTrail auditing and rotation.

**"How do you rotate a database password without downtime?"** Explain the four rotation steps and labels, then the alternating-users strategy (or single user plus retry with a refreshed secret on auth failure), and how connection pools pick up the new value for new connections.

**"Secrets Manager or Parameter Store?"** Rotating credentials and cross-region or cross-account secrets: Secrets Manager. Configuration and static values: Parameter Store, `SecureString` for sensitive ones. Mention cost.

**Follow-up: "What happens to an ECS task's environment variable after rotation?"** Nothing — it was injected at start. New tasks get the new value; force a deployment or fetch in-app.

## Practice

1. Write an IAM policy that lets an ECS task execution role read only `prod/orders/*` secrets and decrypt with one customer managed KMS key.
2. Change `SecretCache` so that two threads calling `get()` after expiry trigger only one fetch. Is the `synchronized` already enough? Explain.
3. Classify each value for Secrets Manager or Parameter Store and justify: Stripe secret key, S3 bucket name, JWT signing key, request timeout, database password.
4. A colleague's Dockerfile has `ARG NPM_TOKEN` followed by `RUN npm ci`. Explain where the token can be recovered from and rewrite the step with a BuildKit secret mount.

```quiz
Q: During rotation, `testSecret` fails. What do applications reading the secret without a label receive?
- [x] The previous working value, because `AWSCURRENT` has not moved
- [ ] The new `AWSPENDING` value
- [ ] An error until an operator fixes the rotation
- [ ] An empty string
> Only `finishSecret` moves `AWSCURRENT`. A failed rotation leaves the new version labelled `AWSPENDING` and readers keep getting the current, working version.
```

```quiz
Q: Why is EC2 user data an unsafe place for a database password?
- [ ] User data is deleted after first boot, so the password is lost
- [x] Any process on the instance can read it from the metadata service, and principals with `ec2:DescribeInstanceAttribute` can read it via the API
- [ ] User data is limited to 1 KB
- [ ] User data is only run on Windows instances
> User data is stored with the instance and readable both locally and through the EC2 API. Pass the secret's name instead and fetch the value with the instance role.
```

```quiz
Q: A team stores a static, never-rotated licence key and 40 feature flags. What is the most cost-effective sound choice?
- [ ] 41 secrets in Secrets Manager
- [x] Parameter Store: the licence key as `SecureString`, the flags as `String`
- [ ] Environment variables in the Dockerfile
- [ ] A JSON file in the AMI
> Without rotation, Secrets Manager's main extra feature goes unused while charging per secret. `SecureString` keeps the key encrypted; flags are not sensitive. Dockerfiles and AMIs must never carry secrets.
```

## Quick revision {#quick-revision}

- Secrets Manager: encrypted (KMS) secrets up to 64 KB, IAM-authorized reads, CloudTrail audit, rotation, replication, soft delete with 7–30 day recovery.
- Secret ARNs end with 6 random characters; scope policies with `name-*`. Customer managed KMS key requires `kms:Decrypt` too.
- Runtime injection: SDK `GetSecretValue` with the role's credentials; Spring Cloud AWS `spring.config.import=aws-secretsmanager:...`; ECS `secrets` (task execution role, read at task start); EKS CSI driver/External Secrets; Lambda extension.
- Cache with TTL plus refetch on auth failure; never cache forever, never call per query.
- Rotation: Lambda steps `createSecret` → `setSecret` → `testSecret` → `finishSecret`; labels `AWSPENDING`, `AWSCURRENT`, `AWSPREVIOUS`; RDS can manage master passwords itself.
- Single-user vs alternating-users rotation; alternating keeps old creds valid until next rotation.
- Parameter Store: `String`/`StringList`/`SecureString`, standard tier free (4 KB), no built-in rotation; reference secrets via `/aws/reference/secretsmanager/`.
- Never put secrets in AMIs, image layers, `ENV`/`ARG`, or user data; ship the secret's name, fetch by role; use BuildKit secret mounts for build-time secrets; rotate anything that leaked.

## Key takeaways {#key-takeaways}

- Secrets belong in a store that encrypts, authorizes and audits them, and applications should read them at runtime using their IAM role.
- Caching is necessary for performance but must expire or refresh, or rotation will break the application.
- Rotation runs in four steps and only switches `AWSCURRENT` once the new value is proven to work.
- Use Secrets Manager for credentials that rotate, Parameter Store for configuration and cheap static values.
- Images, AMIs and user data are copied widely and cannot be cleaned retroactively; a secret that touched them must be rotated.
