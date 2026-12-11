---
summary: AWS Identity and Access Management (IAM) decides who may call which AWS API on which resource. You will learn its identities (users, groups, roles), how JSON policies are evaluated, how applications on EC2 get credentials without keys, and how MFA, federation and deny guardrails keep an account safe.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the difference between IAM users, groups and roles, and choose the right identity for a human, a server and a CI pipeline
  - Write a least-privilege identity policy using actions, resource ARNs and conditions
  - Trace how AWS evaluates a request across explicit deny, allow and implicit deny
  - Explain how an instance profile delivers temporary role credentials to code running on EC2
  - Design guardrails with MFA requirements, federation and explicit-deny policies
---

## Introduction

Every action in AWS is an **API call**. Clicking "Launch instance" in the console, running `aws s3 cp` in a terminal and calling `s3Client.getObject(...)` from a Spring Boot service all end up as signed HTTPS requests to an AWS endpoint. Before AWS does anything, it has to answer two questions about each request: *who is asking?* (authentication) and *are they allowed to do this to that resource?* (authorization).

**AWS Identity and Access Management (IAM)** is the service that answers both. It holds the identities that can sign requests, and the **policies** — JSON documents — that say what those identities may do. IAM is global (not tied to a region), it costs nothing extra, and it is involved in literally every request your account receives.

For a backend engineer IAM is unavoidable. Your service needs permission to read an S3 bucket, your pipeline needs permission to push an image and update an ECS service, and your teammates need console access that does not let them delete the production database by accident. Getting IAM wrong fails in two directions: too tight, and deployments break with `AccessDenied`; too loose, and one leaked credential lets an attacker take over the account. Most real AWS breaches are IAM mistakes — a long-lived access key committed to Git, a CI role with `AdministratorAccess`, a bucket policy that allows `*`.

One thing IAM is *not*: it is not a login system for your application's customers. IAM identities are for people and software that operate your AWS account. Your end users sign in through your own auth ([[c9-authentication]], [[c9-oidc]]) or a service such as Amazon Cognito.

## Before you start

- [[c15-cloud-foundations]] — what an AWS account and a region are.
- [[c9-authentication]] — the difference between proving who you are and being allowed to act.
- Basic JSON — every IAM policy is a JSON document.
- [[c15-ec2]] helps for the instance-profile section, but the lesson explains what it needs.

## The intuition

Picture an office building with an electronic badge system. Every door has a reader, and every badge carries a list of doors it opens. **Employees** have permanent badges with their photo on them. **Visitors and contractors** do not get permanent badges; they collect a temporary one at reception, which works for the day and then stops. Teams share access lists: give the "Finance" list to a badge and it opens every finance door.

IAM maps onto that closely. An **IAM user** is a permanent badge for one person or program. An **IAM group** is a shared access list. An **IAM role** is the temporary visitor badge: nobody owns it permanently, it is handed out to whoever is trusted to collect it, and it expires. A **policy** is the list of doors, written as JSON.

Two details where the analogy stops working. First, the default in IAM is *no*: a new identity with no policies can do nothing at all, not even list its own permissions. Second, IAM has explicit "never" rules. A single `Deny` anywhere that matches the request overrides any number of `Allow`s, which a building's door list usually has no equivalent for.

## How a request is authenticated

When code calls AWS, the SDK signs the request with a credential using **Signature Version 4 (SigV4)**: it computes an HMAC over the method, path, headers and body using a secret key. The secret itself never crosses the network; AWS recomputes the signature on its side and compares. A credential has two or three parts:

| Part | Example shape | Meaning |
|---|---|---|
| Access key ID | `AKIA...` (long-lived) or `ASIA...` (temporary) | Public identifier, like a username |
| Secret access key | 40 characters | Used to sign; never sent |
| Session token | long string | Present only for temporary credentials |

The prefix tells you a lot. `AKIA` keys belong to an IAM user and never expire until someone deletes them. `ASIA` keys come from the **AWS Security Token Service (STS)**, which issues temporary credentials when someone assumes a role; they expire after minutes or hours. A leaked `ASIA` key is a problem for at most its remaining lifetime; a leaked `AKIA` key is a problem until a human notices.

Once the signature checks out, AWS knows the **principal** — the identity making the call — and moves on to authorization, which is the job of policies.

## Users, Groups & Roles {#c15-iam-users-groups-roles}

IAM has three kinds of identity you create yourself, plus one you are given. Choosing the right one for each caller is the first and most important IAM decision.

### The root user

When an AWS account is created, it comes with a **root user**: the email address and password used at sign-up. Root can do everything, and policies cannot restrict it inside its own account (only an organization-level guardrail can, see [[c15-iam-deny-patterns|deny patterns]]). A handful of tasks require root — closing the account, changing the support plan, restoring access if all administrators are locked out. For everything else, root should be locked away: strong password, MFA enabled, no access keys, used a few times a year. Day-to-day administration happens through other identities.

### IAM users

An **IAM user** is a long-lived identity inside one account. It can have a console password, up to two access keys, or both. Users were the original way to give a person or a program access to AWS, and they still work — but they carry long-lived secrets, and long-lived secrets leak.

Current AWS guidance is to avoid IAM users for both cases they used to serve. Humans should sign in through federation (IAM Identity Center or a SAML/OIDC identity provider, covered in [[c15-iam-federation-saml|federation]]) and receive temporary credentials. Programs running *on* AWS should use roles. The remaining legitimate uses are narrow: a third-party tool that only accepts static keys, or an emergency "break-glass" user kept for when federation is broken.

### IAM groups

An **IAM group** is a collection of IAM users. You attach policies to the group and every member inherits them. Groups exist purely for management convenience: moving a developer from the `backend` group to the `platform` group changes their access in one step instead of editing their personal policies.

Groups have limits worth knowing. A group is not a principal — you cannot name a group in a resource policy or a trust policy, and a group cannot sign a request. Groups cannot contain other groups. And because they only hold IAM users, they matter less in federated setups, where the equivalent is a group in your identity provider mapped to a permission set or role.

### IAM roles

An **IAM role** is an identity with permissions but no permanent credentials. Instead of signing in as a role, a trusted principal **assumes** it by calling `sts:AssumeRole` (or one of its variants), and STS returns temporary credentials — access key, secret key and session token — that act as the role until they expire. The default session length is one hour; the role's *maximum session duration* can be set from 1 to 12 hours.

A role has two separate policies, and confusing them is the most common beginner mistake:

- The **trust policy** says *who may assume the role*. It is a resource policy on the role itself, and its principal can be an AWS service (`ec2.amazonaws.com`, `lambda.amazonaws.com`, `ecs-tasks.amazonaws.com`), another account, a federated identity provider, or a specific user or role.
- The **permissions policies** say *what the role can do* once assumed.

Here is a trust policy that lets EC2 instances assume a role:

```json title="trust-policy.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": { "Service": "ec2.amazonaws.com" },
      "Action": "sts:AssumeRole"
    }
  ]
}
```

This document grants no access to S3, DynamoDB or anything else. It only answers "who can wear this badge". What the badge opens comes from the permissions policies attached separately.

Roles are the right identity for nearly every non-human caller: an EC2 instance (through an [[c15-iam-instance-profiles|instance profile]]), a Lambda function (its execution role), an ECS task (its task role, see [[c14-ecs]]), a CI pipeline (through OIDC federation), and access from another AWS account. They are also how federated humans get access: the identity provider vouches for the person, and they assume a role.

### Choosing an identity

| Caller | Use | Why |
|---|---|---|
| A developer at the console or CLI | Federation via IAM Identity Center, which assumes a role | No long-lived password or key in AWS; leaving the company is handled in one place |
| Spring Boot service on EC2 | Role through an instance profile | Credentials rotate automatically; nothing on disk |
| Lambda function | Execution role | Same reason; Lambda injects the credentials |
| GitHub Actions deploy job | Role assumed with OIDC | No AWS secret stored in GitHub |
| Another AWS account's service | Role in your account trusting that account | Access is revocable by editing one trust policy |
| Legacy tool that needs static keys | IAM user, narrowly scoped, keys rotated | The exception, not the rule |

> [!MISTAKE] "I'll create an IAM user for the app and put its keys in the config"
> Keys in `application.properties`, a `.env` file or a container image end up in Git history, build logs and every copy of the image. An IAM role gives the same access with credentials that expire and that the SDK fetches by itself. If code runs on AWS, it should never need an access key.

## Policies & Least Privilege {#c15-iam-policies-least-privilege}

A **policy** is a JSON document that grants or denies permissions. Every authorization decision comes down to which policies apply to a request and what they say. **Least privilege** is the practice of granting only the actions, on only the resources, under only the conditions a caller genuinely needs — so that a bug or a stolen credential can do as little damage as possible.

### Anatomy of a policy

```json title="orders-service-policy.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "ReadInvoiceTemplates",
      "Effect": "Allow",
      "Action": ["s3:GetObject"],
      "Resource": "arn:aws:s3:::acme-invoices/templates/*"
    },
    {
      "Sid": "WriteOrdersTable",
      "Effect": "Allow",
      "Action": ["dynamodb:GetItem", "dynamodb:PutItem", "dynamodb:UpdateItem"],
      "Resource": "arn:aws:dynamodb:eu-west-1:111122223333:table/orders",
      "Condition": {
        "StringEquals": { "aws:RequestedRegion": "eu-west-1" }
      }
    }
  ]
}
```

Reading it element by element:

- `Version` is the policy *language* version, not a date you choose. Always use `"2012-10-17"`; the older `2008-10-17` lacks features such as policy variables.
- `Statement` is a list; each statement is evaluated independently.
- `Sid` is an optional label for humans.
- `Effect` is `Allow` or `Deny`.
- `Action` names API operations as `service:Operation`. Wildcards are allowed: `s3:Get*`, `s3:*`, `*`. Action names are case-insensitive.
- `Resource` names the objects the actions apply to, as **Amazon Resource Names (ARNs)**. The shape is `arn:partition:service:region:account-id:resource`. S3 bucket ARNs have empty region and account fields, which is why you see `arn:aws:s3:::`.
- `Condition` adds extra tests on the request context — the source IP, whether MFA was used, a tag on the resource, the region.

There are also negative forms, `NotAction` and `NotResource`, which match everything *except* what is listed. They are useful in deny statements (shown later) and dangerous in allow statements, because "allow everything except IAM" quietly includes every service AWS launches next year.

### Identity policies and resource policies

Policies attach in two places. An **identity-based policy** is attached to a user, group or role and says what that identity can do; it has no `Principal` element because the principal is whoever it is attached to. A **resource-based policy** is attached to a resource — an S3 bucket policy, an SQS queue policy, a KMS key policy, a role's trust policy — and says who can do what to *this* resource, so it must name a `Principal`.

Identity policies come in two flavours. **AWS managed policies** such as `AmazonS3ReadOnlyAccess` are written and updated by AWS; they are convenient but broad (that one reads *every* bucket in the account). **Customer managed policies** are ones you write and can attach to several identities. Inline policies are embedded in a single identity and deleted with it; they are fine for a one-off but harder to audit.

### Least privilege in practice

Compare three policies a service could be given to read report files:

| Policy | Blast radius if the credential leaks |
|---|---|
| `"Action": "*", "Resource": "*"` | The entire account |
| `"Action": "s3:*", "Resource": "*"` | Read, overwrite or delete every bucket, change bucket policies to make data public |
| `"Action": "s3:GetObject", "Resource": "arn:aws:s3:::acme-reports/exports/*"` | Read files under one prefix of one bucket |

The third is what least privilege looks like. It narrows the **action** (read only), the **resource** (one prefix) and, if you add a condition, the **context**. Writing it is more work up front, so teams usually get there iteratively: start from a scoped guess, deploy to a test environment, read the `AccessDenied` messages (they name the missing action and resource), and add exactly that. IAM Access Analyzer can generate a policy from the actions a role actually used in CloudTrail logs, and it flags resources shared publicly or with other accounts.

One S3 subtlety catches almost everyone. `s3:ListBucket` applies to the *bucket* ARN (`arn:aws:s3:::acme-reports`), while `s3:GetObject` applies to *object* ARNs (`arn:aws:s3:::acme-reports/*`). A policy that lists only `acme-reports/*` lets you read a file you know the name of but fails on listing.

### How AWS evaluates a request

For a request inside a single account, AWS applies this logic:

1. Start from **implicit deny**: nothing is allowed unless something allows it.
2. Collect every applicable policy: organization guardrails (service control policies), resource policies, identity policies, permissions boundaries and session policies.
3. If any matching statement says `Deny`, the answer is **explicit deny**. Nothing can override it.
4. Every guardrail layer that applies — service control policies, a permissions boundary, a session policy — must also allow the action; they cap permissions but never grant any.
5. If an identity policy or a resource policy allows it, the answer is **allow**. Otherwise it stays implicitly denied.

```mermaid title="Simplified IAM evaluation for one account"
flowchart TD
  A["Request arrives, signed by a principal"] --> B{"Any matching explicit Deny?"}
  B -- yes --> D1["Denied (explicit)"]
  B -- no --> C{"SCPs, boundary, session policy allow it (where present)?"}
  C -- no --> D2["Denied (implicit)"]
  C -- yes --> E{"Identity or resource policy allows it?"}
  E -- yes --> OK["Allowed"]
  E -- no --> D3["Denied (implicit)"]
```

**Cross-account** access adds one rule: both sides must agree. The caller's identity policy in account A must allow the action, *and* the resource policy (or the trust policy of a role) in account B must allow account A's principal.

The core of step 3 and step 5 fits in a few lines of Java. This toy evaluator handles one identity policy with `*` and `?` wildcards; real IAM adds conditions, many policy types and case-insensitive action matching, but the ordering is the same.

```java title="PolicyEval.java"
import java.util.List;

public class PolicyEval {
    enum Effect { ALLOW, DENY }

    record Statement(Effect effect, String action, String resource) {}

    // IAM wildcards: '*' matches any run of characters, '?' matches one character.
    static boolean matches(String pattern, String value) {
        String regex = pattern.replace(".", "\\.").replace("*", ".*").replace("?", ".");
        return value.matches(regex);
    }

    static String decide(List<Statement> policy, String action, String resource) {
        boolean allowed = false;
        for (Statement s : policy) {
            if (!matches(s.action(), action) || !matches(s.resource(), resource)) continue;
            if (s.effect() == Effect.DENY) return "EXPLICIT DENY";
            allowed = true;
        }
        return allowed ? "ALLOW" : "IMPLICIT DENY";
    }

    public static void main(String[] args) {
        List<Statement> policy = List.of(
            new Statement(Effect.ALLOW, "s3:*", "arn:aws:s3:::reports/*"),
            new Statement(Effect.DENY, "s3:DeleteObject", "*"));

        String[][] requests = {
            {"s3:GetObject", "arn:aws:s3:::reports/2026/q3.csv"},
            {"s3:DeleteObject", "arn:aws:s3:::reports/2026/q3.csv"},
            {"s3:GetObject", "arn:aws:s3:::payroll/salaries.csv"},
            {"ec2:TerminateInstances", "arn:aws:ec2:eu-west-1:111122223333:instance/i-0abc"}
        };
        for (String[] r : requests) {
            System.out.printf("%-24s %-40s -> %s%n", r[0], r[1], decide(policy, r[0], r[1]));
        }
    }
}
```

```output
s3:GetObject             arn:aws:s3:::reports/2026/q3.csv         -> ALLOW
s3:DeleteObject          arn:aws:s3:::reports/2026/q3.csv         -> EXPLICIT DENY
s3:GetObject             arn:aws:s3:::payroll/salaries.csv        -> IMPLICIT DENY
ec2:TerminateInstances   arn:aws:ec2:eu-west-1:111122223333:instance/i-0abc -> IMPLICIT DENY
```

The second line is the important one: `s3:*` on `reports/*` matched, but the deny matched too, and the evaluator returns as soon as it sees a deny — the order of statements in the document does not matter. The third and fourth requests show implicit deny: no statement mentions the payroll bucket or EC2, so they are refused without any rule saying so.

### Permissions boundaries

A **permissions boundary** is a managed policy attached to a user or role that sets the *maximum* permissions it can ever have. Effective permissions are the intersection of the identity policies and the boundary. Boundaries solve delegation: you can let a team create roles for their own Lambda functions, with a condition that every role they create must carry the `team-boundary` policy, so they cannot create a role more powerful than the boundary even though they control its policies.

## Instance Profiles & Roles for EC2 {#c15-iam-instance-profiles}

An **instance profile** is the container that attaches an IAM role to an EC2 instance. Code running on the instance then gets the role's temporary credentials automatically, so it can call AWS without any access key stored on the machine.

### Why a separate object exists

EC2 does not attach roles directly; it attaches an instance profile, and the profile contains exactly one role. The extra layer is historical, and in the console you rarely notice it: creating a role for EC2 creates an instance profile with the same name. With the CLI, CloudFormation or Terraform you create both explicitly:

```bash title="create-profile.sh"
aws iam create-role --role-name orders-api \
  --assume-role-policy-document file://trust-policy.json
aws iam attach-role-policy --role-name orders-api \
  --policy-arn arn:aws:iam::111122223333:policy/orders-service-policy
aws iam create-instance-profile --instance-profile-name orders-api
aws iam add-role-to-instance-profile \
  --instance-profile-name orders-api --role-name orders-api
aws ec2 run-instances --image-id ami-0123456789abcdef0 --instance-type t3.small \
  --iam-instance-profile Name=orders-api
```

The trust policy must name `ec2.amazonaws.com` as principal (the one shown in the users-and-roles section); without it, EC2 is not allowed to assume the role on the instance's behalf. The person running `run-instances` also needs **`iam:PassRole`** on that role. PassRole exists to stop privilege escalation: without it, a developer allowed to launch instances could attach an administrator role to one, log in, and act as administrator.

### How credentials reach your code

```mermaid title="Credential flow for an EC2 instance profile"
sequenceDiagram
  participant App as Spring Boot app
  participant SDK as AWS SDK
  participant IMDS as Instance metadata service
  participant STS as AWS STS
  participant S3 as Amazon S3
  STS->>IMDS: Temporary credentials for role orders-api
  App->>SDK: s3.getObject(...)
  SDK->>IMDS: PUT /latest/api/token (IMDSv2 session)
  SDK->>IMDS: GET /latest/meta-data/iam/security-credentials/orders-api
  IMDS-->>SDK: AccessKeyId, SecretAccessKey, Token, Expiration
  SDK->>S3: Request signed with the temporary credentials
  S3-->>SDK: Object bytes
```

EC2 obtains credentials for the role from STS and serves them from the **Instance Metadata Service (IMDS)**, a link-local HTTP endpoint at `169.254.169.254` reachable only from inside the instance. AWS refreshes them before they expire. The AWS SDKs look for credentials in a fixed order — the **default credential provider chain** — which checks environment variables, then the shared credentials file and profiles, and later the container and instance metadata endpoints. On an EC2 instance with no other configuration, the chain reaches IMDS and uses the role. Your code does nothing special:

```java title="ReportReader.java"
// Fragment: needs the AWS SDK for Java v2 (software.amazon.awssdk:s3) on the classpath.
S3Client s3 = S3Client.builder().region(Region.EU_WEST_1).build(); // no credentials given
String csv = s3.getObjectAsBytes(b -> b.bucket("acme-reports").key("exports/q3.csv"))
               .asUtf8String();
```

Because no credentials are passed, the builder uses the default chain, and the SDK caches the credentials and refreshes them before `Expiration`. That fallback order matters for debugging: if someone set `AWS_ACCESS_KEY_ID` in the environment, those keys win over the role, and the app may be running with a developer's personal access.

IMDSv2 (the token step in the diagram) is a session-oriented version of the metadata service that blocks a class of server-side request forgery attacks; it is covered in [[c15-ec2-user-data-imds]]. Require it on every instance.

### The same pattern elsewhere

Every AWS compute service has its own way to hand a role to code: Lambda has the **execution role**, ECS has the **task role** (distinct from the task *execution* role, which pulls images and reads secrets for the agent, see [[c14-ecs]]), and EKS maps Kubernetes service accounts to roles (IAM Roles for Service Accounts, or EKS Pod Identity). The principle is identical: the platform fetches temporary credentials and the SDK's default chain finds them.

## MFA for Root & Privileged Users {#c15-iam-mfa}

**Multi-factor authentication (MFA)** requires a person to present something they *have* — a security key, a phone app code — in addition to something they *know*, the password. For AWS it is the single cheapest protection against a stolen password turning into a stolen account.

### Which identities need it

The **root user** needs MFA without exception, because nothing inside the account can restrict root. AWS has been enforcing this progressively since 2024, requiring MFA for root sign-in on many accounts. For accounts in AWS Organizations, AWS also offers centralized root access management, which lets the management account remove root credentials from member accounts entirely — a stronger position than protecting them.

Every **human with privileged access** needs MFA too: anyone who can change IAM, read production data, or delete resources. With federation, MFA is enforced in the identity provider (Okta, Entra ID, Google Workspace, or IAM Identity Center's own directory), so one policy covers all accounts. For any remaining IAM users, MFA is configured per user.

### MFA device types

| Type | How it works | Phishing-resistant? |
|---|---|---|
| Passkey or FIDO2 security key | Hardware key or platform authenticator signs a challenge bound to the AWS domain | Yes |
| Virtual authenticator app | Time-based one-time password (TOTP) on a phone | No — a fake login page can relay the code |
| Hardware TOTP token | Key-fob that displays a code | No, for the same reason |

AWS allows up to eight MFA devices per root or IAM user, which lets you register a backup key and avoid a lockout. Passkeys and security keys are preferred for privileged users because the browser only releases the signature to the genuine AWS sign-in domain.

### Requiring MFA in policies

Signing in to the console with MFA is one thing; making sensitive *API calls* require MFA is another. STS records whether MFA was used in the request context as `aws:MultiFactorAuthPresent`, and policies can test it. The usual pattern is a deny statement:

```json title="deny-without-mfa.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "DenyDestructiveWithoutMfa",
      "Effect": "Deny",
      "Action": ["ec2:TerminateInstances", "rds:DeleteDBInstance", "iam:*"],
      "Resource": "*",
      "Condition": {
        "BoolIfExists": { "aws:MultiFactorAuthPresent": "false" }
      }
    }
  ]
}
```

The operator `BoolIfExists` is deliberate. Requests signed with long-lived access keys carry no `aws:MultiFactorAuthPresent` key at all. A plain `Bool ... "false"` would not match those requests (the key is missing, not false), so the deny would not fire and an access key would bypass the rule. `BoolIfExists` treats a missing key as matching, so both "MFA explicitly absent" and "MFA unknown" are denied.

For CLI users with IAM users, the workflow is to call `aws sts get-session-token --serial-number <device-arn> --token-code 123456`, which returns temporary credentials carrying the MFA flag. Federated users get the flag automatically when their IdP enforced MFA and the role session records it.

> [!WARNING] MFA does not protect access keys
> An access key signs requests without any MFA step. If an IAM user has an `AKIA` key, enforcing console MFA does nothing for that key. This is one more reason human access should go through federation with no long-lived keys at all.

## Federation & SAML Overview {#c15-iam-federation-saml}

**Federation** means AWS trusts an external identity provider (IdP) to authenticate people or workloads, and then issues them temporary AWS credentials for a role. Nobody needs an IAM user; the identity lives in one place — your company directory, or GitHub for CI jobs — and AWS maps it to roles.

### Why federate

Without federation, a company with 200 engineers and 15 AWS accounts manages thousands of IAM users, passwords and keys, and has to remember to delete all of them when someone leaves. With federation, the company directory already knows who works there and which team they are on. Disabling someone in the directory removes their AWS access everywhere at once, MFA is enforced in one place, and every AWS session is temporary.

### SAML 2.0

**Security Assertion Markup Language (SAML) 2.0** is an XML-based standard for single sign-on between an identity provider and a service provider. In AWS's case:

1. You create a SAML identity provider in IAM by uploading the IdP's metadata document (its signing certificate and endpoints).
2. You create roles whose trust policy names that provider as `Principal: { "Federated": "arn:aws:iam::111122223333:saml-provider/Okta" }` with action `sts:AssumeRoleWithSAML`.
3. A user signs in at the IdP (with password and MFA). The IdP produces a signed **SAML assertion** listing who they are and which roles they may use.
4. The browser posts the assertion to the AWS sign-in endpoint (or a CLI tool passes it to `AssumeRoleWithSAML`). AWS validates the signature against the uploaded certificate and returns temporary credentials for the chosen role.

```mermaid title="SAML federation to the AWS console"
sequenceDiagram
  participant U as Engineer's browser
  participant IdP as Corporate IdP
  participant AWS as AWS sign-in and STS
  U->>IdP: Sign in (password + MFA)
  IdP-->>U: Signed SAML assertion (user, allowed roles)
  U->>AWS: POST assertion
  AWS->>AWS: Verify signature, check role trust policy
  AWS-->>U: Console session as role ReadOnly (temporary)
```

### IAM Identity Center

Wiring SAML into every account by hand does not scale, so most organizations use **AWS IAM Identity Center** (the successor to AWS Single Sign-On). It connects once to your IdP (by SAML, and usually SCIM for user and group sync), and you define **permission sets** — bundles of policies — that you assign to groups for specific accounts. Identity Center creates and manages the underlying roles in each account. Engineers get a portal listing their accounts and roles, and short-lived CLI credentials through `aws sso login` (the AWS CLI v2 command).

### OIDC federation for workloads

SAML is for people in browsers. For workloads outside AWS — CI pipelines, Kubernetes clusters elsewhere — the common choice is **OpenID Connect (OIDC)** federation, using `sts:AssumeRoleWithWebIdentity`. GitHub Actions is the standard example: GitHub issues each job a signed JSON Web Token (JWT), and an AWS role trusts GitHub's OIDC provider for specific repositories and branches.

```json title="github-deploy-trust-policy.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Effect": "Allow",
      "Principal": {
        "Federated": "arn:aws:iam::111122223333:oidc-provider/token.actions.githubusercontent.com"
      },
      "Action": "sts:AssumeRoleWithWebIdentity",
      "Condition": {
        "StringEquals": {
          "token.actions.githubusercontent.com:aud": "sts.amazonaws.com",
          "token.actions.githubusercontent.com:sub": "repo:acme/orders-api:ref:refs/heads/main"
        }
      }
    }
  ]
}
```

The `sub` condition is the security boundary. Without it, *any* GitHub repository in the world could request a token from GitHub and assume your role. With it, only workflows on the `main` branch of `acme/orders-api` can. No AWS secret is stored in GitHub at all; see [[c14-github-actions]] and [[c14-pipeline-secrets]] for the workflow side.

The concepts behind OIDC — ID tokens, issuers, audiences — are taught in [[c9-oidc]] and [[c9-jwt]].

## Explicit Deny & Guardrail Policies {#c15-iam-deny-patterns}

An **explicit deny** is a policy statement with `"Effect": "Deny"`. Because a matching deny overrides every allow, deny statements are the tool for **guardrails**: rules that must hold no matter what permissions someone is granted elsewhere, by whoever wrote those other policies.

### Why deny instead of not allowing

Not granting a permission is fragile. Your policy may omit `cloudtrail:StopLogging`, but next month someone attaches `AdministratorAccess` to the same role for a quick fix, and the omission means nothing. An explicit deny survives that: the administrator policy allows it, the deny matches, and deny wins. Guardrails are written as denies precisely so they cannot be undone by adding allows.

### Service control policies

In **AWS Organizations**, a **service control policy (SCP)** applies to every principal in the member accounts it is attached to — including those accounts' root users. SCPs never grant anything; they only set a ceiling, and in practice they are mostly lists of denies. Two caveats: SCPs do not apply to the organization's management account, and they do not apply to service-linked roles. See [[c15-organizations-governance]] for how accounts and organizational units are structured.

### Common guardrail patterns

**Restrict regions.** Data-residency rules or simple hygiene say "we only run in `eu-west-1` and `eu-central-1`". Global services such as IAM, CloudFront and Route 53 are served from `us-east-1`, so they must be excluded with `NotAction`:

```json title="scp-region-restriction.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "DenyOutsideApprovedRegions",
      "Effect": "Deny",
      "NotAction": ["iam:*", "sts:*", "organizations:*", "cloudfront:*", "route53:*",
                    "support:*", "budgets:*"],
      "Resource": "*",
      "Condition": {
        "StringNotEquals": { "aws:RequestedRegion": ["eu-west-1", "eu-central-1"] }
      }
    }
  ]
}
```

This is the one place `NotAction` is safe: in a *deny*, "everything except these global services" errs towards blocking.

**Protect the audit trail.** Attackers who get in try to turn off logging. A deny on `cloudtrail:StopLogging`, `cloudtrail:DeleteTrail` and `cloudtrail:UpdateTrail` (and the equivalent for AWS Config and GuardDuty) keeps [[c15-cloudtrail]] running even for administrators.

**Stop accounts leaving the organization.** Deny `organizations:LeaveOrganization`, so a compromised account cannot escape the SCPs.

**Protect the guardrail roles themselves.** Deny changes to roles whose names start with `platform-`, except when the caller is the platform team's role:

```json title="protect-platform-roles.json"
{
  "Effect": "Deny",
  "Action": ["iam:DeleteRole", "iam:PutRolePolicy", "iam:AttachRolePolicy",
             "iam:UpdateAssumeRolePolicy"],
  "Resource": "arn:aws:iam::*:role/platform-*",
  "Condition": {
    "ArnNotLike": { "aws:PrincipalArn": "arn:aws:iam::*:role/platform-admin" }
  }
}
```

**Data perimeters.** Resource policies can deny any principal outside your organization with `aws:PrincipalOrgID`, so a bucket stays private even if someone later adds a careless allow. More recently, AWS also offers **resource control policies (RCPs)**, the resource-side counterpart of SCPs, for enforcing such perimeters organization-wide.

### Cautions

Denies are blunt. A region deny without the global-service exclusions breaks IAM and billing pages. A deny on `iam:*` without MFA blocks automation that signs with roles that never carry MFA. Test guardrails in a sandbox organizational unit first, and use the IAM policy simulator, which reports which statement caused a deny. When a request is refused, the error message from many services now says whether an SCP, a boundary or an identity policy was responsible, which narrows debugging considerably.

## In real systems

A typical production setup on AWS looks like this. Engineers sign in through IAM Identity Center backed by the company IdP, with security keys as MFA; they get read-only roles in production and broader roles in development accounts. Each service has its own role — `orders-api`, `billing-worker` — with a customer-managed policy scoped to its own tables, buckets, queues and secrets, all defined in Terraform or CloudFormation ([[c14-iac]]) so changes are reviewed like code. CI deploys through an OIDC-trusted role per repository. SCPs at the organization level enforce regions, protect CloudTrail and block leaving the organization. CloudTrail records every API call, and an alarm fires on any root sign-in. IAM Access Analyzer reports anything shared outside the organization.

## Trade-offs and alternatives

IAM's strength is precision: every request can be authorized down to a single object and a condition, and every decision is logged. Its cost is complexity. Policies multiply, several policy types interact, and a denied request can be hard to explain. Teams manage this with conventions (one role per service, policies generated by infrastructure code), Access Analyzer's policy generation, and guardrails at the organization level so individual policies can be simpler.

Alternatives exist only at the edges. Inside AWS, access to AWS APIs is IAM. For human access you choose between IAM users (simple, but long-lived secrets) and federation (more setup, much safer). For application *end users*, IAM is the wrong tool entirely; use your own auth or Cognito. Legacy S3 access control lists still exist, but AWS disables them by default on new buckets in favour of policies.

## Common mistakes

- **Long-lived access keys on servers or in Git.** Use roles through instance profiles, task roles or execution roles; for CI, use OIDC.
- **`AdministratorAccess` on a CI role.** A compromised pipeline then owns the account. Give the deploy role only what deployment needs.
- **Confusing the trust policy with the permissions policy.** "AccessDenied on AssumeRole" is a trust-policy problem; "AccessDenied on s3:GetObject" after assuming is a permissions problem.
- **Bucket ARN versus object ARN.** `s3:ListBucket` needs `arn:aws:s3:::bucket`; object actions need `arn:aws:s3:::bucket/*`.
- **`Bool` instead of `BoolIfExists` for MFA denies**, which lets access-key requests slip through.
- **OIDC trust without a `sub` condition**, which lets any repository on the provider assume the role.
- **Using the root user for daily work**, or leaving root without MFA.

## Interview perspective

**"How does an application on EC2 read from S3 without access keys?"** Create a role with an `ec2.amazonaws.com` trust policy and a scoped S3 policy, attach it through an instance profile, and let the SDK's default credential chain fetch temporary credentials from IMDS (with IMDSv2 required). A strong answer mentions that credentials rotate automatically and that `iam:PassRole` controls who can attach the role.

**"Explain IAM policy evaluation."** Implicit deny by default; any matching explicit deny wins; guardrails (SCPs, boundaries) must allow; then an identity or resource policy must allow. For cross-account, both sides must allow.

**"How would you let GitHub Actions deploy to AWS?"** OIDC provider in IAM, a role trusting it with `aud` and `sub` conditions pinned to repo and branch, a narrowly scoped permissions policy, and no stored secrets. Follow-up: what happens without the `sub` condition — any GitHub repository could assume it.

**"Role versus user?"** A user is a permanent identity with long-lived credentials; a role has no credentials of its own and is assumed for temporary ones. Prefer roles for software and federation for people.

## Practice

1. Write an identity policy that lets a service read and write objects under `uploads/` in bucket `acme-media`, list only that prefix, and nothing else. (Hint: `s3:ListBucket` with an `s3:prefix` condition on the bucket ARN.)
2. A developer's request to `ec2:TerminateInstances` is denied although they have `AdministratorAccess`. List three places the deny could come from and how you would tell which.
3. Extend `PolicyEval.java` so that statements can use `NotAction`, and test that a deny with `NotAction: ["iam:*"]` blocks `s3:GetObject` but not `iam:ListRoles`.
4. Design the trust policy for a role that a separate monitoring account `444455556666` may assume, requiring an external ID. Explain what attack the external ID prevents.

```quiz
Q: A role has an identity policy allowing `s3:*` on `*`, and an SCP on its account denies `s3:DeleteBucket`. What happens when the role calls `s3:DeleteBucket`?
- [ ] It is allowed, because the identity policy is more specific to the role
- [x] It is denied, because an explicit deny in any applicable policy overrides allows
- [ ] It is allowed, because SCPs only affect the root user
- [ ] It depends on which policy was attached most recently
> An explicit deny anywhere in the evaluation ends it. SCPs apply to every principal in member accounts, including root; order of attachment never matters in IAM.
```

```quiz
Q: Why should a deny-without-MFA statement use `BoolIfExists` rather than `Bool`?
- [ ] `Bool` is deprecated in the 2012-10-17 policy language
- [ ] `BoolIfExists` is faster to evaluate
- [x] Requests signed with long-lived access keys have no MFA key at all, and `Bool` would not match them
- [ ] `Bool` only works for console sign-ins
> With `Bool`, a missing `aws:MultiFactorAuthPresent` key does not equal `"false"`, so the deny would not fire for access-key requests. `BoolIfExists` treats a missing key as a match.
```

```quiz
Q: What does an instance profile do?
- [ ] Stores an access key on the instance's disk for the SDK to read
- [ ] Defines which AMI and instance type to use
- [x] Attaches one IAM role to an EC2 instance so code on it receives the role's temporary credentials through the metadata service
- [ ] Grants the instance permission to assume any role in the account
> The profile is a container for exactly one role. EC2 obtains temporary credentials for that role and serves them through IMDS; nothing long-lived is written to disk.
```

## Quick revision {#quick-revision}

- IAM authenticates (SigV4-signed requests) and authorizes (policies) every AWS API call; it is global and free.
- Root: lock away, MFA, no access keys. IAM users: long-lived, avoid for humans and apps. Groups: policy bundles for users, not principals. Roles: assumed for temporary STS credentials (default 1 hour, max 1–12 hours).
- Role = trust policy (who can assume) + permissions policies (what it can do).
- Policy elements: `Version` `2012-10-17`, `Effect`, `Action`, `Resource` (ARNs), `Condition`, optional `NotAction`/`NotResource`, `Principal` in resource policies.
- Evaluation: implicit deny → explicit deny wins → SCPs/boundaries/session policies must allow → identity or resource policy allows. Cross-account needs both sides.
- Least privilege: narrow action, resource and context; use Access Analyzer; `s3:ListBucket` on bucket ARN, object actions on `bucket/*`.
- Instance profile holds one role; EC2 serves its credentials via IMDS; SDK default chain finds them; `iam:PassRole` needed to attach.
- MFA on root and privileged humans; passkeys/security keys resist phishing; deny with `BoolIfExists aws:MultiFactorAuthPresent false`.
- Federation: SAML (`AssumeRoleWithSAML`) for people, IAM Identity Center with permission sets; OIDC (`AssumeRoleWithWebIdentity`) for CI with `aud` and `sub` conditions.
- Guardrails: explicit denies, often in SCPs (not applied to management account); region restriction with `NotAction` for global services; protect CloudTrail; deny leaving the organization.

## Key takeaways {#key-takeaways}

- Every AWS request is signed by a principal and authorized by policies; nothing is allowed unless something allows it.
- Software running on AWS should use roles and temporary credentials, never stored access keys; humans should use federation with MFA.
- A role separates *who may assume it* (trust policy) from *what it can do* (permissions policies).
- Least privilege means narrowing actions, resources and conditions so a leaked credential has a small blast radius.
- An explicit deny always wins, which is why organization guardrails are written as denies.
- OIDC and SAML federation remove long-lived secrets from CI systems and from people's laptops.
