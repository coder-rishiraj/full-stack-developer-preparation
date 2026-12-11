---
summary: AWS Lambda runs your code in response to events without you managing any servers. You will learn how events reach a function, how to build and deploy a Java handler, what timeouts, memory and cold starts mean for your design, how execution roles grant permissions, and how API Gateway turns a function into an HTTP API.
difficulty: intermediate
minutes: 65
objectives:
  - Explain the Lambda execution model, including init, invoke, environment reuse and scaling
  - Compare synchronous, asynchronous and poll-based event sources and how each one retries failures
  - Write and deploy a Java handler, and choose sensible timeout and memory settings
  - Diagnose cold-start latency and choose between SnapStart, provisioned concurrency and other fixes
  - Design a least-privilege execution role and resource-based policy for a function
  - Configure API Gateway in front of a function and choose between HTTP APIs and REST APIs
---

## Introduction

Suppose your application needs a thumbnail every time a user uploads a photo. Uploads arrive in bursts: none at 3 a.m., hundreds during an evening promotion. With [[c15-ec2|EC2]] you would run a server all day so that it is ready for the bursts, patch its operating system, and size it for the peak while paying for it at the trough. Most of the time it would sit idle.

**AWS Lambda** takes a different deal. You upload a function — a piece of code with one entry point — and tell AWS which **events** should run it: "a new object landed in this S3 bucket", "an HTTP request hit this API", "a message is waiting on this queue". When an event happens, Lambda finds or creates an isolated environment, runs your function with the event as input, and bills you for the milliseconds it ran and the memory you allocated. With no events, nothing runs and you pay nothing for compute.

This model is called **serverless**. There are still servers, of course; the point is that you never see them. You do not choose instance types, patch kernels, configure auto scaling groups or SSH into anything. In exchange you accept constraints: a function may run for at most 15 minutes, its local disk is temporary, it may be started cold, and it must tolerate being called more than once with the same event.

For a backend engineer, Lambda shows up in three places. It is the glue that reacts to events inside AWS (S3 uploads, queue messages, DynamoDB changes, scheduled jobs). It can serve a lightweight HTTP API behind API Gateway. And it is a common interview topic, because choosing Lambda well means understanding exactly where those constraints bite.

## Before you start

- [[c15-cloud-foundations]] — what an AWS account and region are.
- [[c15-iam]] — roles and policies; Lambda's permissions are IAM roles and policies.
- [[c15-ec2]] — the "you manage the server" model that Lambda is the alternative to.
- [[c15-sqs]] and [[c15-s3]] — helpful for the event-source section, though it explains what it needs.
- Basic Java: interfaces, generics and static fields.

## The intuition

Think of a Lambda function as a recipe handed to a kitchen that hires cooks on demand. When an order arrives and a cook is free, that cook prepares the dish straight away. When every cook is busy, the kitchen hires another one — but a new cook first has to set up a station (unpack knives, preheat the oven), so the first dish they make is slower. Cooks who sit idle for a while are let go. Two orders arriving at once are cooked by two different cooks; one cook never works on two orders at the same time.

The "station setup" is the **cold start**. A cook working through orders one after another is a **warm** environment being **reused**. The number of cooks busy at one moment is the function's **concurrency**.

The analogy stops working in one place: a real cook remembers the last order. A Lambda environment *may* keep state in memory between invocations, but you can never rely on getting the same environment again, so anything that must survive belongs in S3, DynamoDB or a database.

## The execution model

A Lambda function has a few parts you configure:

- **Code**: a ZIP file (for Java, usually a "fat" JAR) or a container image.
- **Runtime**: the language environment, such as `java21`, `python3.12` or `nodejs22.x`.
- **Handler**: the entry point, for Java written as `com.example.OrderHandler::handleRequest`.
- **Memory**, **timeout**, **environment variables** and an **execution role**.

When the function runs, Lambda creates an **execution environment**: a lightweight micro-VM (AWS built Firecracker for this) containing your runtime and code. Each environment goes through a lifecycle:

1. **Init phase** — download the code, start the runtime (for Java, start a JVM), load your handler class and run its static initialisers and constructor. This is the cold-start cost.
2. **Invoke phase** — call the handler method with the event. Repeats for every invocation this environment serves.
3. **Shutdown phase** — after a period without traffic (not documented as a fixed number), Lambda freezes and then discards the environment.

One environment handles **one invocation at a time**. If ten requests arrive at the same instant, Lambda needs ten environments. This is why concurrency, not requests per second, is the number that matters: concurrency is roughly requests per second multiplied by average duration in seconds. A function taking 200 ms at 500 requests per second needs about 100 concurrent environments.

```mermaid title="One environment's lifecycle"
stateDiagram-v2
    [*] --> Init: first request or scale-out
    Init --> Invoke: handler ready
    Invoke --> Idle: response returned
    Idle --> Invoke: next request reuses it
    Idle --> Shutdown: no traffic for a while
    Shutdown --> [*]
```

### What reuse looks like in code

The following program does not use AWS at all; it simulates how Lambda routes requests to environments so you can see the consequences. The handler is shaped like the real `RequestHandler` interface, with an expensive constructor standing in for the init phase.

```java title="LambdaSimulator.java"
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class LambdaSimulator {

    // Stands in for the Lambda runtime's Context: only the request id is used here.
    record Context(String requestId) {}

    // A handler shaped like com.amazonaws.services.lambda.runtime.RequestHandler.
    static class OrderHandler {
        private static int instances = 0;
        private final int envId;
        private int invocations = 0;

        OrderHandler() {
            envId = ++instances;
            System.out.println("INIT  env-" + envId + " (expensive setup: clients, config)");
        }

        String handleRequest(Map<String, String> event, Context ctx) {
            invocations++;
            return "env-" + envId + " handled " + event.get("orderId")
                    + " (call " + invocations + " in this env, " + ctx.requestId() + ")";
        }
    }

    public static void main(String[] args) {
        List<OrderHandler> idle = new ArrayList<>();
        String[] orders = {"o-1", "o-2", "o-3"};
        int req = 0;
        // Sequential traffic: one environment is reused.
        for (String id : orders) {
            OrderHandler h = idle.isEmpty() ? new OrderHandler() : idle.remove(0);
            System.out.println(h.handleRequest(Map.of("orderId", id), new Context("req-" + ++req)));
            idle.add(h);
        }
        // Two requests arrive at the same moment: one must use a new environment.
        OrderHandler a = idle.isEmpty() ? new OrderHandler() : idle.remove(0);
        OrderHandler b = idle.isEmpty() ? new OrderHandler() : idle.remove(0);
        System.out.println(a.handleRequest(Map.of("orderId", "o-4"), new Context("req-" + ++req)));
        System.out.println(b.handleRequest(Map.of("orderId", "o-5"), new Context("req-" + ++req)));
    }
}
```

```output
INIT  env-1 (expensive setup: clients, config)
env-1 handled o-1 (call 1 in this env, req-1)
env-1 handled o-2 (call 2 in this env, req-2)
env-1 handled o-3 (call 3 in this env, req-3)
INIT  env-2 (expensive setup: clients, config)
env-1 handled o-4 (call 4 in this env, req-4)
env-2 handled o-5 (call 1 in this env, req-5)
```

Three lessons sit in this output. First, setup in the constructor (or in static fields) ran once for the first three requests, so that is where real code creates its S3 client, database connection pool or parsed configuration. Second, the `invocations` field kept counting across requests — state leaks between invocations in the same environment, which is useful for caches and dangerous for request-specific data. Third, concurrent requests caused a second init: scaling out always means cold starts.

### Billing and scaling

Lambda charges per request plus **GB-seconds**: allocated memory in GB multiplied by run time, measured in 1 ms increments. A 512 MB function running 200 ms costs 0.5 × 0.2 = 0.1 GB-seconds per call. Prices vary by region and CPU architecture (Arm/Graviton is cheaper per GB-second than x86), so look them up rather than memorising them.

Each account has a regional **concurrency limit**, 1,000 concurrent executions by default (new accounts can start lower; it can be raised through Service Quotas). All functions in the region share it. Since late 2023, each function can scale up by 1,000 concurrent environments every 10 seconds. A request that cannot get an environment is **throttled**: synchronous callers get HTTP 429 (`TooManyRequestsException`), while asynchronous and queue-based sources retry.

Two concurrency controls protect you:

- **Reserved concurrency** sets aside part of the regional pool for one function *and* caps it there. Setting it to 50 guarantees the function 50 environments and prevents it from ever using more, which also protects a fragile downstream database. Setting it to 0 stops the function entirely — a useful emergency switch.
- **Provisioned concurrency** keeps a number of environments initialised and ready, removing cold starts for that many concurrent requests. You pay for it whether used or not. It is covered under cold starts below.

## Event Sources (S3, API Gateway, SQS) {#c15-lambda-event-sources}

An **event source** is whatever causes a Lambda function to run. The function never asks for work by itself; something hands it an event, which is a JSON document describing what happened. Lambda supports dozens of sources, but they all fall into three **invocation models**, and the model decides how errors and retries behave. Understanding the model matters more than memorising the list.

### Synchronous invocation

The caller sends the event and waits for the function's return value. **API Gateway**, Application Load Balancer, the AWS CLI (`aws lambda invoke`) and SDK calls with `InvocationType=RequestResponse` work this way. Lambda does **not** retry on errors: if the handler throws, the caller receives the error and decides what to do. For API Gateway, that means the HTTP client sees a 5xx response. The request and response payload limit is 6 MB each.

### Asynchronous invocation

The caller hands the event to Lambda and gets an immediate acknowledgement (HTTP 202) without waiting. Lambda places the event on an internal queue and invokes the function from there. **S3 event notifications**, SNS, EventBridge and `InvocationType=Event` calls are asynchronous.

Because nobody is waiting, Lambda handles failure itself: if the function throws or times out, it **retries twice more** by default (with delays between attempts), and keeps trying throttled events for up to 6 hours by default. Both numbers are configurable (0–2 retries, 60 seconds to 6 hours maximum event age). When an event finally fails, it is lost unless you configure an **on-failure destination** (an SQS queue, SNS topic, EventBridge bus, another function or an S3 bucket) or the older **dead-letter queue** setting. Destinations also record why the event failed, so prefer them for new work. The async payload limit is far smaller than the synchronous one — historically 256 KB — so large data travels by reference (an S3 key), not inside the event.

An S3 notification event, trimmed to the fields a handler usually reads, looks like this:

```json title="s3-put-event.json"
{
  "Records": [
    {
      "eventSource": "aws:s3",
      "eventName": "ObjectCreated:Put",
      "s3": {
        "bucket": { "name": "photos-uploads" },
        "object": { "key": "users/42/cat+photo.jpg", "size": 482113 }
      }
    }
  ]
}
```

Two details catch people out. The object key is URL-encoded (`cat+photo.jpg` is really `cat photo.jpg`), so decode it before calling S3. And S3 delivers notifications **at least once**: occasionally the same upload produces two events.

### Poll-based sources: event source mappings

For SQS, Kinesis, DynamoDB Streams, Amazon MQ and Kafka, nothing pushes events to Lambda. Instead, Lambda runs a poller on your behalf, configured by an **event source mapping**. The poller reads a batch of records, invokes your function synchronously with the batch, and acts on the result.

For **SQS** ([[c15-sqs]]) the flow is:

1. The poller receives up to *batch size* messages (default 10; up to 10,000 for standard queues when a batching window is set). The messages become invisible to other consumers for the queue's **visibility timeout**.
2. Lambda invokes the function with all of them in one event.
3. If the function succeeds, the poller deletes the messages. If it throws, nothing is deleted; after the visibility timeout the messages reappear and are retried.
4. After the queue's `maxReceiveCount` attempts, SQS moves the message to the queue's **dead-letter queue** ([[c15-sqs-visibility-dlq]]).

Without extra configuration, one bad message fails the whole batch, and the nine good messages are reprocessed too. Enable **`ReportBatchItemFailures`** on the mapping and return the IDs of only the failed messages; the poller then deletes the rest. AWS also recommends setting the queue's visibility timeout to at least six times the function timeout, so that a message is not redelivered while a slow invocation (plus retries of throttled batches) is still working on it.

### Why every handler must be idempotent

Asynchronous retries, SQS redelivery and S3's duplicate notifications all mean the same thing: **your function will sometimes see the same event twice**. An **idempotent** handler produces the same final result no matter how many times it processes an event. A thumbnail generator is naturally idempotent (writing the same thumbnail twice is harmless). A payment handler is not: it needs an idempotency key — such as the order ID — recorded in a database with a conditional write, so the second attempt notices the first and stops. [[c12-idempotency-keys]] and [[c11-idempotent-consumers]] teach the pattern in depth.

### Other common sources

| Source | Model | Typical use |
|---|---|---|
| API Gateway, ALB, function URL | Synchronous | HTTP APIs and webhooks |
| S3, SNS, EventBridge | Asynchronous | React to uploads, fan-out notifications, scheduled (cron) jobs |
| SQS, Kinesis, DynamoDB Streams | Poll-based mapping | Queue workers, stream processing, change data capture ([[c15-dynamodb-streams-lambda]]) |

**EventBridge Scheduler** (or an EventBridge rule with a schedule) is the standard way to run a function on a timetable, replacing a cron job on a server. See [[c15-eventbridge-kinesis]].

> [!WARNING] Recursive loops
> A function triggered by uploads to bucket X that writes its output back to bucket X triggers itself, forever, and bills you for every round. Write output to a different bucket or prefix, and filter the notification by prefix. Lambda now detects some recursive loops (involving SQS, SNS, S3 and Lambda) and stops them after about 16 iterations, but do not design around that safety net.

## Creating & Deploying Functions {#c15-lambda-create-deploy}

Creating a Lambda function means giving AWS three things: a deployment package containing your code, a runtime plus handler name so Lambda knows how to call it, and an execution role so the code has permissions. Deploying a change means uploading a new package. This section builds a small Java function end to end.

### Writing a Java handler

Java handlers usually implement `RequestHandler<I, O>` from the `com.amazonaws:aws-lambda-java-core` library. Lambda deserialises the incoming JSON into type `I`, calls `handleRequest`, and serialises the returned `O` back to JSON. For AWS event shapes, `aws-lambda-java-events` provides classes such as `S3Event`, `SQSEvent` and `APIGatewayV2HTTPEvent`.

```java title="ThumbnailHandler.java"
package com.example;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.S3Event;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

public class ThumbnailHandler implements RequestHandler<S3Event, String> {

    // Created once per execution environment, during init, then reused.
    private static final S3Client S3 = S3Client.create();
    private static final String OUTPUT_BUCKET = System.getenv("OUTPUT_BUCKET");

    @Override
    public String handleRequest(S3Event event, Context context) {
        for (var record : event.getRecords()) {
            String bucket = record.getS3().getBucket().getName();
            String key = URLDecoder.decode(
                    record.getS3().getObject().getKey(), StandardCharsets.UTF_8);
            byte[] original = S3.getObjectAsBytes(b -> b.bucket(bucket).key(key)).asByteArray();
            byte[] thumb = ImageResizer.resize(original, 200); // your own helper
            S3.putObject(b -> b.bucket(OUTPUT_BUCKET).key("thumbs/" + key),
                    RequestBody.fromBytes(thumb));
            context.getLogger().log("Wrote thumbnail for " + key);
        }
        return "ok";
    }
}
```

This is a fragment of a real project: it needs `aws-lambda-java-core`, `aws-lambda-java-events`, the AWS SDK v2 `s3` module and an `ImageResizer` class you write, so it does not run on its own. Walk through its design choices:

- The `S3Client` is a **static field**, built during init. Creating it inside `handleRequest` would rebuild an HTTP connection pool on every call and add tens of milliseconds each time.
- The output bucket comes from an **environment variable**, so the same JAR deploys to staging and production. It is a *different* bucket from the input, avoiding the recursive loop described above.
- The handler loops over `getRecords()`. S3 currently sends one record per event, but the format is a list, and code that reads only `get(0)` breaks silently if that changes or the same handler is reused for SQS-wrapped events.
- Logging through `context.getLogger()` (or plain `System.out`) goes to **CloudWatch Logs**, in a log group named `/aws/lambda/<function-name>` that Lambda creates for you ([[c15-cloudwatch-logs]]).

### Packaging

Lambda's Java runtime needs a single archive with your classes and all dependencies. With Maven, the Shade plugin (or Gradle's Shadow plugin) builds this "fat JAR". Limits to know: 50 MB for a ZIP uploaded directly, 250 MB unzipped (including layers), and 10 GB for a **container image**. Container images (built from AWS base images such as `public.ecr.aws/lambda/java:21`, pushed to ECR) are the better fit for large dependencies or teams that already build Docker images; they are still invoked exactly like ZIP functions.

**Layers** are separately versioned ZIP archives that several functions can share, such as a common library or a monitoring agent. A function can use up to five. They save upload time but do not reduce cold starts — the code still has to load.

### Deploying with the CLI

```bash title="deploy.sh"
# Build the fat JAR.
mvn -q package

# Create the function (once).
aws lambda create-function \
  --function-name thumbnail \
  --runtime java21 \
  --handler com.example.ThumbnailHandler::handleRequest \
  --role arn:aws:iam::123456789012:role/thumbnail-lambda-role \
  --zip-file fileb://target/thumbnail-1.0.jar \
  --memory-size 1024 --timeout 30 \
  --environment "Variables={OUTPUT_BUCKET=photos-thumbs}"

# Ship a new version of the code later.
aws lambda update-function-code \
  --function-name thumbnail \
  --zip-file fileb://target/thumbnail-1.0.jar --publish
```

`--publish` creates a numbered, immutable **version** (1, 2, 3…). An **alias** such as `prod` is a named pointer to a version. Event sources and API Gateway should invoke the alias, so a release is "move `prod` from version 6 to version 7" and a rollback is moving it back. Aliases can also split traffic (for example 90% to version 6 and 10% to version 7), which AWS CodeDeploy uses for canary deployments. Without versions, everything invokes `$LATEST`, the mutable working copy — fine for experiments, risky in production.

In real teams, nobody types these commands by hand. Functions are defined in infrastructure as code — AWS SAM, the CDK, CloudFormation ([[c15-cloudformation]]) or Terraform ([[c14-terraform]]) — and deployed from a pipeline ([[c14-cicd]]). SAM also offers `sam local invoke`, which runs a handler inside a Docker container that mimics the Lambda environment, so you can test with a sample event before deploying.

### Testing an invocation

```bash title="invoke.sh"
aws lambda invoke --function-name thumbnail:prod \
  --cli-binary-format raw-in-base64-out \
  --payload file://s3-put-event.json response.json
```

The command prints a status (200 if Lambda ran the function, even if your handler threw; a handler error shows up as a `FunctionError` field) and writes the return value to `response.json`. The function's logs appear in CloudWatch, each invocation ending with a `REPORT` line showing duration, billed duration, memory size, max memory used, and — for cold starts — `Init Duration`.

## Timeouts, Memory & Cold Starts {#c15-lambda-limits-cold-start}

Lambda's resource settings are small in number but shape everything about how a function behaves. The **timeout** is how long one invocation may run before Lambda kills it. The **memory** setting decides both RAM and CPU power. A **cold start** is the extra delay when a request needs a brand-new execution environment. Each has a design consequence.

### Timeout

The timeout defaults to 3 seconds and can be set up to **900 seconds (15 minutes)**. When it expires, Lambda stops the invocation mid-flight and reports `Task timed out`. Nothing after that point runs: no `finally` block that was waiting, no cleanup. If the function had written half its results, they stay half-written — another reason to design for idempotent retry.

Set the timeout from measured behaviour, not to the maximum. A function that normally takes 300 ms with a 15-minute timeout will, when a downstream service hangs, sit there for 15 minutes per request, consuming concurrency and money. A timeout a few times the normal p99 duration fails fast instead. Remember the caller's limit too: API Gateway gives up on an integration after about 29–30 seconds by default, so a 60-second API function is pointless.

Work that genuinely needs more than 15 minutes does not belong in one invocation. Split it into steps coordinated by **AWS Step Functions**, fan it out across many invocations via SQS, or run it as a container on [[c15-ecs|ECS/Fargate]] or a batch job.

### Memory and CPU

Memory ranges from **128 MB to 10,240 MB** in 1 MB steps. Lambda allocates CPU in proportion to memory: at about **1,769 MB** a function gets the equivalent of one full vCPU, and at the 10,240 MB maximum it gets up to six vCPUs. There is no separate CPU setting.

This coupling creates a counter-intuitive result: **raising memory can lower cost**. Cost is memory × duration. If doubling memory from 512 MB to 1,024 MB halves the duration of a CPU-bound function, the GB-seconds are unchanged and the user gets a faster response. Java in particular is slow at 128–256 MB, because JVM startup and JIT compilation are CPU-hungry. Measure with different settings (the open-source AWS Lambda Power Tuning tool automates this) instead of guessing.

Other limits to know: `/tmp` gives 512 MB of local disk by default, configurable up to 10,240 MB, and it is wiped when the environment is discarded. Environment variables are limited to 4 KB in total. Exceeding memory kills the invocation with an out-of-memory error, which for Java often appears as the runtime exiting rather than a tidy `OutOfMemoryError` stack trace.

### Cold starts

A **cold start** happens whenever Lambda must run the init phase: the first request after deployment, a request after the function has been idle, or any request beyond the number of currently warm environments (scale-out). The `REPORT` log line shows `Init Duration` only on those requests.

The init cost depends on what has to happen before your handler can run:

| Part of init | Who controls it | Typical effect |
|---|---|---|
| Creating the micro-VM, downloading code | AWS; bigger packages take longer | Tens to low hundreds of ms |
| Starting the runtime | Language choice; the JVM is slower to start than Node or Python | Hundreds of ms for Java |
| Your static init: frameworks, clients, DI containers | You | From nothing to several seconds (Spring Boot with many beans) |
| Attaching to a VPC | Mostly solved since 2019 by shared network interfaces | Small today |

The numbers are illustrative orders of magnitude, not guarantees; they vary with package size, memory and region. For Java, a plain handler with the AWS SDK typically cold-starts in under a couple of seconds at 1 GB, while a full Spring Boot application can take much longer. For a queue worker this rarely matters. For a user-facing API, a multi-second p99 is a real problem.

### Reducing cold starts

- **SnapStart** (Java 11 and later managed runtimes; also Python and .NET since late 2024): when you publish a version, Lambda runs init once, takes a snapshot of the memory and disk of the initialised environment, and later starts new environments by restoring the snapshot. Java cold starts typically drop to a few hundred milliseconds. It only applies to published versions, not `$LATEST`. Restored environments share the snapshot's state, so anything that must be unique — random seeds, generated IDs, open network connections — must be refreshed after restore (the CRaC `afterRestore` hook exists for this).
- **Provisioned concurrency**: keeps N environments initialised at all times for an alias or version. Requests up to N never see a cold start; requests beyond N still can. You pay hourly for the provisioned environments. It suits predictable, latency-sensitive traffic, and can be scheduled with Application Auto Scaling (more during business hours).
- **Do less at init**: prefer a lightweight framework or none, avoid classpath scanning, and trim dependencies. Frameworks such as Quarkus and Micronaut, or GraalVM native images on a custom runtime, start much faster than a standard Spring Boot JVM.
- **Choose memory deliberately**: more memory means more CPU during init too.

"Keep-warm" pings (a scheduled event every few minutes) keep only one environment warm and do nothing for scale-out cold starts. Provisioned concurrency is the supported version of that idea.

> [!INTERVIEW] "How would you reduce Java Lambda cold starts?"
> A strong answer separates causes from fixes: JVM start and framework init dominate, so first trim init (static clients, fewer dependencies, a light framework), then enable SnapStart for published versions, and use provisioned concurrency only where a latency target requires it, because it costs money even when idle. Mention that cold starts only matter on latency-sensitive paths; a queue worker can ignore them.

## Execution Roles & Least Privilege {#c15-lambda-iam-permissions}

A Lambda function's permissions come from two different IAM policies that face in opposite directions. The **execution role** answers "what may this function's code do to other AWS services?". The function's **resource-based policy** answers "who may invoke this function?". Confusing the two is the most common reason a new function fails with `AccessDenied`. Both build on [[c15-iam]], especially [[c15-iam-policies-least-privilege]].

### The execution role

Every function has exactly one execution role, an IAM role whose **trust policy** allows the Lambda service to assume it:

```json title="trust-policy.json"
{
  "Version": "2012-10-17",
  "Statement": [{
    "Effect": "Allow",
    "Principal": { "Service": "lambda.amazonaws.com" },
    "Action": "sts:AssumeRole"
  }]
}
```

When an environment starts, Lambda assumes this role and puts temporary credentials into the environment (as the `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` and `AWS_SESSION_TOKEN` variables). The AWS SDK's default credential chain finds them automatically, so `S3Client.create()` in the handler above needs no keys in code or configuration. The credentials expire and are refreshed by Lambda; you never handle a long-lived key.

At minimum the role needs permission to write logs. The AWS managed policy `AWSLambdaBasicExecutionRole` grants `logs:CreateLogGroup`, `logs:CreateLogStream` and `logs:PutLogEvents`. Without it, the function runs but you see no logs — a confusing first experience.

Then add exactly what the code does. For the thumbnail function:

```json title="thumbnail-permissions.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Action": "s3:GetObject",
      "Resource": "arn:aws:s3:::photos-uploads/users/*"
    },
    {
      "Effect": "Allow",
      "Action": "s3:PutObject",
      "Resource": "arn:aws:s3:::photos-thumbs/thumbs/*"
    }
  ]
}
```

Read access to the source prefix, write access to the destination prefix, nothing else. If this function were compromised (a malicious image exploiting the resizing library, say), the attacker could read uploads and write thumbnails — not delete buckets, not read the user database. That containment is the point of **least privilege**.

### Extra permissions some features need

- **SQS event source mapping**: the *poller* uses the function's execution role, so the role needs `sqs:ReceiveMessage`, `sqs:DeleteMessage` and `sqs:GetQueueAttributes` on the queue (the managed policy `AWSLambdaSQSQueueExecutionRole` grants them). This surprises people because it looks like an "inbound" permission.
- **VPC access**: attaching a function to a VPC ([[c15-vpc]]) so it can reach a private RDS database requires network-interface permissions (`AWSLambdaVPCAccessExecutionRole`) plus security group rules ([[c15-security-groups]]). A function in a private subnet also loses internet access unless the subnet routes through a NAT gateway or VPC endpoints.
- **Secrets**: rather than putting a database password in an environment variable (visible to anyone who can read the function's configuration), grant `secretsmanager:GetSecretValue` on one secret and read it at init ([[c15-secrets-runtime-inject]]).
- **Destinations and DLQs**: permission to send to the target queue or topic.

### The resource-based policy: who may invoke

Push-style sources need permission to call `lambda:InvokeFunction`, granted on the function itself:

```bash title="allow-s3.sh"
aws lambda add-permission \
  --function-name thumbnail:prod \
  --statement-id s3-invoke \
  --action lambda:InvokeFunction \
  --principal s3.amazonaws.com \
  --source-arn arn:aws:s3:::photos-uploads \
  --source-account 123456789012
```

The `--source-arn` and `--source-account` conditions matter: without them, *any* S3 bucket configured to notify this function could invoke it, including one in another account (the "confused deputy" problem). API Gateway, SNS and EventBridge get the same kind of statement; the console adds it for you when you wire a trigger, which is why it is easy to forget it exists.

```mermaid title="Two policies, two directions"
flowchart LR
    S3["S3 bucket"] -->|"allowed by resource-based policy"| F["Lambda function"]
    F -->|"allowed by execution role"| OUT["S3 output bucket"]
    F -->|"allowed by execution role"| CW["CloudWatch Logs"]
```

### Practices that hold up in production

Give **one role per function**. A shared "lambda-role" used by twenty functions accumulates the union of their permissions, and every function can then do what any of them can. Prefer resource ARNs over `*`, and add conditions where they help. Use IAM Access Analyzer's policy generation, which reads CloudTrail activity ([[c15-cloudtrail]]) to suggest a policy based on what the function actually called. Finally, remember that the people who *deploy* functions need `iam:PassRole` for the execution role; restricting which roles they may pass prevents someone from deploying a function with an admin role attached.

## API Gateway Basics {#c15-api-gateway-basics}

**Amazon API Gateway** is a managed service that accepts HTTP requests from clients and forwards them to a backend — very often a Lambda function, but also HTTP services or other AWS APIs. It provides what a web server or reverse proxy would: a public HTTPS endpoint, routing by method and path, request throttling, authentication, CORS handling and custom domains. Pairing it with Lambda gives you an HTTP API with no servers at all.

### The flavours

API Gateway offers three API types:

| | HTTP API | REST API | WebSocket API |
|---|---|---|---|
| Purpose | Simple, fast proxy to Lambda or HTTP backends | Full-featured API management | Two-way persistent connections |
| Cost | Lower per request | Higher | Per message and connection minute |
| Auth | IAM, Lambda authorizers, JWT authorizers (OIDC/Cognito) | IAM, Lambda authorizers, Cognito user pools, API keys | IAM, Lambda authorizers |
| Extra features | Fewer | Usage plans and API keys, request validation, transformations, caching, AWS WAF, private APIs | Route on message content |

For a new Lambda-backed API, AWS recommends starting with an **HTTP API** unless you need a REST-API-only feature such as usage plans for third-party API keys, response caching or WAF integration. The names are confusing: both serve RESTful HTTP APIs; "REST API" is simply the older, richer product.

### How a request flows

1. A client sends `GET https://abc123.execute-api.eu-west-1.amazonaws.com/orders/42`.
2. API Gateway matches a **route** — a method plus path such as `GET /orders/{id}` — and runs any authorizer configured on it. A failed check returns 401 or 403 without invoking Lambda.
3. If the client exceeds throttling limits, API Gateway returns 429.
4. The **integration** invokes the Lambda function synchronously with an event containing the method, path, headers, query string, path parameters and body.
5. The function returns a status code, headers and body; API Gateway turns that into the HTTP response.

```mermaid title="An HTTP request through API Gateway to Lambda"
sequenceDiagram
    participant C as Client
    participant G as API Gateway
    participant L as Lambda (orders:prod)
    participant D as DynamoDB
    C->>G: GET /orders/42 + JWT
    G->>G: match route, validate JWT, check throttle
    G->>L: invoke with event (pathParameters.id = 42)
    L->>D: GetItem order 42
    D-->>L: item
    L-->>G: statusCode 200, body JSON
    G-->>C: HTTP 200 + JSON
```

With **proxy integration** (the default for HTTP APIs), API Gateway passes the whole request through and your function must return a specific shape:

```java title="GetOrderHandler.java"
package com.example;

import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestHandler;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPEvent;
import com.amazonaws.services.lambda.runtime.events.APIGatewayV2HTTPResponse;
import java.util.Map;

public class GetOrderHandler
        implements RequestHandler<APIGatewayV2HTTPEvent, APIGatewayV2HTTPResponse> {

    private static final OrderRepository ORDERS = new OrderRepository(); // your DynamoDB code

    @Override
    public APIGatewayV2HTTPResponse handleRequest(APIGatewayV2HTTPEvent event, Context ctx) {
        String id = event.getPathParameters().get("id");
        return ORDERS.find(id)
                .map(json -> response(200, json))
                .orElseGet(() -> response(404, "{\"error\":\"order not found\"}"));
    }

    private static APIGatewayV2HTTPResponse response(int status, String body) {
        return APIGatewayV2HTTPResponse.builder()
                .withStatusCode(status)
                .withHeaders(Map.of("Content-Type", "application/json"))
                .withBody(body)
                .build();
    }
}
```

The handler decides the HTTP status itself: a missing order is a normal 404 response, not an exception. If the handler *throws*, API Gateway returns a generic 500 and the client learns nothing useful, so map expected failures to proper status codes and let only genuine bugs escape. (This fragment needs the AWS libraries and an `OrderRepository` you write.)

### Stages, throttling and limits

A **stage** is a deployed snapshot of the API at a URL, such as `prod` or `dev`; the default stage of an HTTP API is `$default`. Stage variables or Lambda aliases let `dev` call `orders:dev` and `prod` call `orders:prod`. **Custom domain names** map `api.example.com` to a stage with a certificate from AWS Certificate Manager.

API Gateway throttles with a token bucket: an account-level default of 10,000 requests per second with a burst of 5,000 per region, which you can lower per stage or route to protect the backend. Integration timeouts are short — 30 seconds maximum for HTTP APIs and 29 seconds by default for REST APIs (regional REST APIs can request more since 2024) — and the payload limit is 10 MB. Long-running work should accept the request, put a job on a queue, return 202 Accepted, and let the client poll or receive a callback.

**CORS** (cross-origin resource sharing) must be configured if a browser on another origin calls the API; HTTP APIs can answer the preflight `OPTIONS` request for you once you list allowed origins, methods and headers.

### Alternatives

A **Lambda function URL** gives a single function its own HTTPS endpoint with no API Gateway at all — free, simple, and limited to IAM auth or none. It suits webhooks and internal tools. An **Application Load Balancer** ([[c15-alb-nlb-clb]]) can also target Lambda functions, which makes sense when the same domain already routes to containers. API Gateway is the choice when you want routes, authorizers, throttling and stages managed for you.

## In real systems

A typical serverless backend combines these pieces: API Gateway plus Lambda for the synchronous API, SQS plus Lambda for background work the API enqueues, S3 notifications for file processing, and EventBridge schedules for nightly jobs. Teams define everything in SAM, CDK or Terraform and deploy through a pipeline that publishes versions and shifts an alias gradually.

Observability matters more than on servers, because you cannot log in to look around. Production functions emit structured JSON logs, publish metrics to CloudWatch ([[c15-cloudwatch]]) and use AWS X-Ray or OpenTelemetry for tracing across services. The metrics to alarm on are `Errors`, `Throttles`, `Duration` (p99 against the timeout), `ConcurrentExecutions` and, for SQS sources, the age of the oldest message in the queue.

Lambda is a poor fit for steady, high, round-the-clock traffic, where an always-on container on [[c15-ecs|Fargate]] or EC2 is often cheaper; for long-lived connections such as WebSockets held open by the server; and for jobs over 15 minutes. It is an excellent fit for spiky or low traffic, event glue between AWS services, and teams that want to spend no time on servers.

## Trade-offs and alternatives

| | Lambda | ECS on Fargate | EC2 |
|---|---|---|---|
| You manage | Code and config | Container image and task size | Operating system and everything above |
| Scaling | Automatic per request, to zero | Auto scaling rules, minimum usually 1 task | Auto scaling groups |
| Billing | Per request and GB-second | Per vCPU and GB per second while tasks run | Per instance-second while running |
| Max duration | 15 minutes | Unlimited | Unlimited |
| Cold starts | Yes | Only at task start | Only at instance launch |
| Best for | Events, spiky APIs, glue | Long-running services | Steady load, special hardware, full control |

The main advantage of Lambda is operational: no fleet to patch or scale, and no idle cost. The main costs are the limits (duration, payload, cold starts), harder local debugging, and per-request pricing that becomes more expensive than containers once traffic is high and constant. "Serverless is always cheaper" is a misconception; it is cheaper for idle and spiky workloads.

## Common mistakes

- **Creating clients inside the handler.** Building an SDK client or database pool per invocation adds latency every time. Create them once in static fields or the constructor.
- **Assuming exactly-once delivery.** Retries and duplicate events are normal. Make handlers idempotent, especially anything that charges money or sends email.
- **Storing per-request data in static fields.** A warm environment reuses them, so one user's data can leak into the next request. Keep request data in local variables.
- **Setting the timeout to 15 minutes "to be safe".** It turns a hung dependency into minutes of wasted concurrency per request. Use a few times the measured p99.
- **Allocating 128 MB to a Java function.** You also get a sliver of CPU, so the JVM starts and runs slowly. Measure at 512 MB to 2 GB.
- **One wide role for every function.** Use one least-privilege role per function, and remember the resource-based policy for invokers.
- **SQS visibility timeout shorter than the function timeout.** Messages reappear while still being processed and run twice. Set it to at least six times the function timeout.
- **Writing output to the bucket that triggers the function.** This creates a recursive loop; use a separate bucket or prefix filter.

## Interview perspective

**"When would you choose Lambda over a container?"** Strong answers reason about traffic shape and constraints: Lambda for spiky or low traffic and event processing; containers for steady high traffic (cheaper), work longer than 15 minutes, long-lived connections, or latency targets that cold starts would break.

**"An SQS-triggered Lambda processes some messages twice. Why?"** At-least-once delivery from SQS, a visibility timeout shorter than processing time, or a whole batch being retried because one message failed. The fixes are idempotent processing, a longer visibility timeout and `ReportBatchItemFailures`.

**"How does a Lambda function get credentials to call S3?"** Through its execution role: Lambda assumes the role and injects temporary credentials into the environment, which the SDK reads. No keys in code. A good follow-up point is the separate resource-based policy that lets S3 invoke the function.

**"What happens when a function is throttled?"** It depends on the invocation model: synchronous callers receive 429 and must retry; async events are retried by Lambda for up to six hours; SQS messages return to the queue.

```quiz
Q: A function that resizes images runs at 512 MB and takes 800 ms. At 1,024 MB it takes 400 ms. What happens to its compute cost per invocation?
- [ ] It doubles, because memory doubled
- [x] It stays about the same, because GB-seconds = 0.5 × 0.8 = 1 × 0.4
- [ ] It halves, because duration halved
- [ ] It cannot be compared without knowing the vCPU count
> Lambda bills memory multiplied by duration. Doubling memory also doubles CPU, so a CPU-bound function finishes in half the time and the product is unchanged (0.4 GB-seconds either way), while the user gets a faster response. Doubling memory only doubles cost when the function is not CPU-bound and its duration stays the same.
```

```quiz
Q: An S3 upload triggers a Lambda function that throws an exception every time. What does Lambda do by default?
- [ ] Returns an error to S3, which retries the upload
- [ ] Nothing; the event is discarded after the first failure
- [x] Retries the event twice more, then discards it unless an on-failure destination or DLQ is configured
- [ ] Retries until the message reaches the SQS dead-letter queue
> S3 invokes asynchronously, so Lambda owns retries: two retries by default, then the event is dropped unless a destination or DLQ captures it. S3 does not retry the upload, and there is no SQS queue involved unless you configure one as the failure destination.
```

```quiz
Q: A function needs to read messages from an SQS queue through an event source mapping. Where must `sqs:ReceiveMessage` be allowed?
- [x] In the function's execution role
- [ ] In the function's resource-based policy
- [ ] In the queue's access policy for the principal `lambda.amazonaws.com` only
- [ ] Nowhere; event source mappings are trusted automatically
> For poll-based sources the Lambda poller reads the queue using the function's execution role, so the role needs receive, delete and get-attributes permissions. The resource-based policy controls who may push invocations to the function, which is how S3 and API Gateway work, not SQS.
```

## Practice

1. Run `LambdaSimulator` and change it so three requests arrive at once. Predict how many `INIT` lines appear before running it.
2. Write the execution-role policy for a function triggered by an SQS queue `orders-queue` that writes items to a DynamoDB table `orders`. Include logging.
3. A user-facing Java API on Lambda has a p50 of 40 ms and a p99 of 2.8 seconds. List what you would check and in what order, and which fix you would try first.
4. Design an API for generating PDF reports that can take 5 minutes, using API Gateway, Lambda and SQS, without hitting the 30-second integration timeout.
5. Explain why setting reserved concurrency to 20 on a function that writes to a small PostgreSQL database can prevent an outage.

## Quick revision {#quick-revision}

- Lambda runs a handler per event in an isolated execution environment; one environment serves one request at a time and is reused while warm.
- Lifecycle: init (runtime start, static setup — the cold start), invoke (repeated), shutdown.
- Billing: requests plus GB-seconds (memory × duration, 1 ms granularity). CPU scales with memory; about 1,769 MB = 1 vCPU; 128 MB to 10,240 MB.
- Timeout default 3 s, maximum 900 s; `/tmp` 512 MB default, up to 10 GB; sync payload 6 MB.
- Concurrency: regional default 1,000; reserved concurrency guarantees and caps; provisioned concurrency pre-warms (and costs while idle).
- Invocation models: synchronous (API Gateway; caller handles errors), asynchronous (S3, SNS, EventBridge; two retries, then destination/DLQ), poll-based (SQS, Kinesis, DynamoDB Streams; event source mapping).
- SQS: batch failure retries the whole batch unless `ReportBatchItemFailures`; visibility timeout at least 6 × function timeout; DLQ via `maxReceiveCount`.
- All sources can deliver duplicates: handlers must be idempotent.
- Deploy: fat JAR (50 MB zipped / 250 MB unzipped) or container image (10 GB); publish versions; point aliases at versions; define in SAM/CDK/Terraform.
- Cold-start fixes for Java: trim init, SnapStart, provisioned concurrency, enough memory.
- Execution role = what the function may do (trust `lambda.amazonaws.com`, logs plus least privilege). Resource-based policy = who may invoke (scope with `source-arn`/`source-account`).
- API Gateway: HTTP API (cheaper, simpler, JWT auth) vs REST API (usage plans, caching, WAF); routes, authorizers, stages, throttling; ~29–30 s integration timeout.

## Key takeaways {#key-takeaways}

- Lambda trades control for zero server management and zero idle cost; it fits events and spiky traffic, not steady heavy load or long jobs.
- The invocation model of each event source decides how failures retry, so know whether a source is synchronous, asynchronous or polled.
- Expect duplicates and retries: idempotent handlers are a requirement, not an optimisation.
- Memory buys CPU, so tune memory by measuring; and keep timeouts close to real durations.
- Cold starts come from init work; for Java, reduce init first, then use SnapStart or provisioned concurrency where latency matters.
- Give each function its own least-privilege execution role, and lock down who may invoke it with a scoped resource-based policy.
- API Gateway turns functions into a managed HTTP API, but its short integration timeout pushes long work onto queues.
