---
summary: A Virtual Private Cloud (VPC) is your own isolated network inside AWS. You will learn how to plan its address space, split it into public and private subnets, route traffic through internet and NAT gateways, filter it with security groups and network ACLs, connect to other networks and AWS services privately, and reach private servers safely.
difficulty: intermediate
minutes: 65
objectives:
  - Plan a VPC CIDR block and subnets across Availability Zones, accounting for AWS reserved addresses
  - Explain what makes a subnet public or private by tracing its route table, internet gateway and NAT gateway
  - Design security group rules that reference each other to implement a three-tier architecture
  - Compare stateful security groups with stateless network ACLs and debug a blocked connection
  - Choose between VPC peering, Transit Gateway, gateway endpoints and interface endpoints
  - Describe safe ways to administer private instances, from bastion hosts to Session Manager
---

## Introduction

When you launch a server on AWS, it does not sit on the open internet next to every other customer's servers. It sits inside a **Virtual Private Cloud (VPC)**: a logically isolated network that belongs to your account, with an IP address range you choose, subdivided into subnets, with routing and firewall rules you control. Every EC2 instance, RDS database, load balancer, ECS task and VPC-attached Lambda function has its network interface in some VPC.

The VPC exists because a public cloud is shared infrastructure, and a real application needs network boundaries. Your load balancer must accept connections from the internet; your application servers should accept connections only from the load balancer; your database should accept connections only from the application servers and should have no route to or from the internet at all. Those boundaries are what limit the damage when something is misconfigured or compromised, and auditors and compliance regimes expect them.

This lesson builds a production-style VPC step by step: the address plan, subnets and routing ([[c15-vpc-subnets-routing]]), instance-level firewalls ([[c15-security-groups]]), subnet-level firewalls ([[c15-nacls]]), private connectivity to other VPCs and AWS services ([[c15-vpc-peering-endpoints]]), and how administrators reach private servers ([[c15-bastion-host]]).

## Before you start

- **IP addresses and CIDR notation** — what `10.0.0.0/16` means and how many addresses it holds. See [[c4-cidr]] and [[c4-subnetting]].
- **Private vs public IP addresses** — the RFC 1918 ranges `10.0.0.0/8`, `172.16.0.0/12` and `192.168.0.0/16`. See [[c4-private-public-ip]].
- **NAT, ports and firewalls** — how address translation and stateful filtering work in general. See [[c4-nat-pat]], [[c4-ports-sockets]] and [[c4-firewalls]].
- **Regions and Availability Zones** — subnets live in one AZ. See [[c15-regions-azs-edge]].
- **EC2 basics** — launching an instance. See [[c15-ec2]].

## The intuition

Think of a VPC as an office building you rent inside a huge business park. You decide the internal room numbering (the CIDR block). Each floor is in one wing of the building, and each wing is a separate fire zone (an Availability Zone); a floor is a **subnet**. Signs at each floor's lift lobby say where corridors lead (the **route table**). The building has one main entrance onto the street (the **internet gateway**). Floors whose signs point to the main entrance are public; floors without that sign are private.

Staff on private floors sometimes need to go out, for example to fetch a delivery, but no stranger should walk in. They use a staffed back door that lets people out and lets them back in with their parcel, but refuses anyone who arrives unannounced (the **NAT gateway**). Every office has a door with a guard who remembers who went out and lets them back in (the **security group**), and each floor has a checkpoint at the lift that checks everyone in both directions with no memory (the **network ACL**).

The analogy is useful but imperfect: in a VPC there is no physical path at all unless a route exists, and "walking" between floors inside the building is always allowed by routing; only the firewalls can stop it.

## Planning the address space

A VPC is created with an IPv4 **CIDR block** between `/16` (65,536 addresses) and `/28` (16 addresses). You almost always choose a private RFC 1918 range. You can add secondary CIDR blocks later and optionally an IPv6 block, but you cannot change the primary block, so plan generously.

Two planning rules prevent the most painful future problems. First, **do not overlap** with other networks you may ever connect to: other VPCs, your office network, a partner's network. VPC peering and most routing between networks require non-overlapping ranges, and renumbering a running VPC means rebuilding it. Many companies keep a central IP address plan (or use VPC IP Address Manager) and give each VPC its own `/16` from a larger block. Second, **leave room**: plan subnets for every AZ you might use and every tier, plus spare ranges.

## Subnets, Route Tables & Internet/NAT Gateways {#c15-vpc-subnets-routing}

A **subnet** is a range of IP addresses carved out of the VPC's CIDR block and placed in exactly **one Availability Zone**. Resources such as EC2 instances get their private IP address from the subnet they are launched into. Subnets are how you place resources in specific AZs for high availability, and how you apply different routing to different tiers.

### Sizing subnets and reserved addresses

AWS reserves **five addresses in every subnet**: the network address (first), the VPC router (`+1`), the DNS server (`+2`), one reserved for future use (`+3`), and the last address (the broadcast address, which VPCs do not support but still reserve). So a `/24` gives 251 usable addresses, not 256. The program below computes the range and usable count for a few common sizes.

```java title="SubnetPlan.java"
public class SubnetPlan {
    static long toLong(String ip) {
        long v = 0;
        for (String part : ip.split("\\.")) v = (v << 8) | Integer.parseInt(part);
        return v;
    }

    static String toIp(long v) {
        return ((v >> 24) & 255) + "." + ((v >> 16) & 255) + "." + ((v >> 8) & 255) + "." + (v & 255);
    }

    static void describe(String cidr) {
        String[] p = cidr.split("/");
        int prefix = Integer.parseInt(p[1]);
        long size = 1L << (32 - prefix);
        long base = toLong(p[0]) & ~(size - 1) & 0xFFFFFFFFL;
        // AWS reserves the first four addresses and the last one in every subnet.
        System.out.printf("%-14s %s - %s  total=%d  usable=%d  first host=%s%n",
                cidr, toIp(base), toIp(base + size - 1), size, size - 5, toIp(base + 4));
    }

    public static void main(String[] args) {
        describe("10.0.0.0/16");
        describe("10.0.1.0/24");
        describe("10.0.10.0/24");
        describe("10.0.20.0/26");
        describe("10.0.30.0/28");
    }
}
```

```output
10.0.0.0/16    10.0.0.0 - 10.0.255.255  total=65536  usable=65531  first host=10.0.0.4
10.0.1.0/24    10.0.1.0 - 10.0.1.255  total=256  usable=251  first host=10.0.1.4
10.0.10.0/24   10.0.10.0 - 10.0.10.255  total=256  usable=251  first host=10.0.10.4
10.0.20.0/26   10.0.20.0 - 10.0.20.63  total=64  usable=59  first host=10.0.20.4
10.0.30.0/28   10.0.30.0 - 10.0.30.15  total=16  usable=11  first host=10.0.30.4
```

The prefix length decides the size: a `/n` block has 2^(32−n) addresses, and the base address is the input with its host bits cleared. The first `/16` line shows the whole VPC for comparison (VPCs and subnets can be as large as `/16`, though a subnet spanning the whole VPC leaves no room for others). The smallest subnet, `/28`, has only 11 usable addresses, which runs out quickly: load balancers, NAT gateways, VPC endpoints, Lambda functions and every ECS task or EKS pod with its own interface each consume an address. Container platforms in particular need large private subnets, so `/20` or bigger is common for them.

### Route tables

Every subnet is associated with exactly one **route table**, a list of rules of the form "traffic to destination CIDR goes to target". A route table can serve many subnets. The VPC router picks the **most specific matching route** (longest prefix). Every route table contains a **local route** for the VPC's CIDR that cannot be removed, which is why all subnets in a VPC can reach each other by routing; only firewalls restrict that.

Subnets with no explicit association use the VPC's **main route table**. A good practice is to leave the main table with only the local route, so a newly created subnet is private by default, and associate subnets explicitly with purpose-built tables.

### Internet gateway: what makes a subnet public

An **internet gateway (IGW)** is a horizontally scaled, highly available VPC component that connects the VPC to the internet. You attach one per VPC; it has no bandwidth limit and no hourly charge. For IPv4, it also performs one-to-one translation between an instance's private address and its public IPv4 address.

A subnet is **public** if, and only if, its route table has a route sending internet traffic (`0.0.0.0/0`) to an internet gateway. For an instance in that subnet to actually be reachable, it also needs a **public IPv4 address** (assigned automatically at launch if the subnet's setting is on) or an **Elastic IP address** (a static public IPv4 you allocate and attach), and its security group must allow the traffic. All three conditions must hold. Note that AWS charges for every public IPv4 address, in use or not, since February 2024, which is another reason to put as little as possible in public subnets.

### NAT gateway: outbound-only internet for private subnets

A **private subnet** has no route to the internet gateway. Instances there have only private addresses and cannot be reached from the internet. But they often need to initiate outbound connections: downloading OS updates, pulling container images, calling a payment provider's API. A **NAT gateway** provides that. It sits in a public subnet, has an Elastic IP, and translates outbound connections from private instances to its own public address. Responses come back to the NAT gateway, which forwards them to the instance. Connections initiated from the internet have no mapping and are dropped, which gives **outbound-only** access.

```mermaid title="Three-tier VPC in one AZ (repeat per AZ)"
flowchart TB
  Internet((Internet)) --> IGW["Internet gateway"]
  subgraph VPC["VPC 10.0.0.0/16"]
    subgraph Pub["Public subnet 10.0.1.0/24"]
      ALB["Application Load Balancer"]
      NAT["NAT gateway + Elastic IP"]
    end
    subgraph App["Private app subnet 10.0.10.0/24"]
      EC2["App servers / ECS tasks"]
    end
    subgraph Data["Private data subnet 10.0.20.0/26"]
      RDS[("RDS PostgreSQL")]
    end
  end
  IGW --> ALB
  ALB --> EC2
  EC2 --> RDS
  EC2 -->|"outbound only"| NAT
  NAT --> IGW
```

The route tables for that design:

| Route table | Destination | Target | Used by |
|---|---|---|---|
| public-rt | `10.0.0.0/16` | local | Public subnets |
| public-rt | `0.0.0.0/0` | `igw-...` | |
| app-rt-az-a | `10.0.0.0/16` | local | App subnet in AZ a |
| app-rt-az-a | `0.0.0.0/0` | `nat-...` (NAT in AZ a) | |
| data-rt | `10.0.0.0/16` | local | Data subnets (no internet route at all) |

Follow a packet to see why it works. An application server at `10.0.10.25` calls `api.stripe.com`. Its subnet's route table has no specific route for that address, so `0.0.0.0/0` matches and sends the packet to the NAT gateway in the public subnet. The public subnet's table sends `0.0.0.0/0` to the internet gateway, and the packet leaves with the NAT gateway's Elastic IP as its source. The response returns to that IP, the NAT gateway recognises the connection and forwards the response to `10.0.10.25`. A request arriving from the internet for `10.0.10.25` can never be routed: private addresses are not routable on the internet, and nothing maps a public address to it.

A NAT gateway is a **zonal** resource. If all private subnets in three AZs route through one NAT gateway in AZ a, an outage of AZ a cuts outbound internet for the whole application, and traffic from AZs b and c pays cross-AZ data charges. The production pattern is **one NAT gateway per AZ**, each private subnet routing to the NAT in its own AZ. NAT gateways cost an hourly fee plus a per-GB processing fee, which makes them one of the most surprising lines on many AWS bills; VPC endpoints (below) reduce that traffic. Database subnets often get no NAT route at all.

For IPv6, addresses are globally unique and there is no NAT. Instead, an **egress-only internet gateway** gives outbound-only IPv6 access to private subnets.

### Default VPC

Each Region in a new account has a **default VPC** (`172.31.0.0/16`) with a public subnet in every AZ and automatic public IPs. It exists so that tutorials work instantly. Production workloads should use a purpose-built VPC with private subnets, ideally created with infrastructure as code ([[c14-terraform]]).

## Security Groups {#c15-security-groups}

A **security group (SG)** is a virtual firewall attached to a network interface (an ENI, elastic network interface) of an instance, load balancer, RDS database, ECS task or VPC Lambda. It decides which traffic may reach and leave that resource. Every such resource must have at least one security group, and it can have up to five by default.

### Rules, defaults and statefulness

A security group contains **inbound** and **outbound** rules. Each rule names a protocol, a port range and a source (inbound) or destination (outbound): a CIDR block, a prefix list, or **another security group**. There are only **allow rules**; anything not allowed is denied. A newly created security group has no inbound rules (all inbound denied) and one outbound rule allowing all traffic.

Security groups are **stateful**: when a connection is allowed in one direction, the return traffic for that connection is automatically allowed, regardless of rules in the other direction. If inbound TCP 443 is allowed, the response packets from your server to the client's high-numbered port flow out even if outbound rules are empty. The SG tracks connections; you write rules about who may *initiate* connections.

Rules are evaluated as a set, not in order: if any rule allows the traffic, it is allowed. Changes take effect immediately on existing resources.

### Referencing security groups

The feature that makes security groups powerful is using **a security group as the source**. "Allow TCP 8080 from `sg-alb`" means "from any network interface that has `sg-alb` attached", whatever its IP address. As load balancer nodes, containers and Auto Scaling instances come and go with new IPs, the rule stays correct. A three-tier application looks like this:

| Security group | Inbound rule | Source |
|---|---|---|
| `sg-alb` | TCP 443 | `0.0.0.0/0` (and `::/0` for IPv6) |
| `sg-app` | TCP 8080 | `sg-alb` |
| `sg-db` | TCP 5432 | `sg-app` |

Read it as a chain of trust: the internet can reach only the load balancer, only the load balancer can reach the app, and only the app can reach the database. Nobody, including an attacker who has compromised the load balancer's configuration, can open a connection from the internet directly to PostgreSQL, because no path and no rule allows it. Writing the same rules with CIDR blocks (for example "allow 5432 from `10.0.10.0/24`") is weaker: anything placed in that subnet later, such as a debugging instance, would be allowed too.

```bash title="Creating the database rule with the CLI (not run here)"
aws ec2 authorize-security-group-ingress \
  --group-id sg-0db1111111111111 \
  --protocol tcp --port 5432 \
  --source-group sg-0app222222222222
```

### Outbound rules and least privilege

The default "allow all outbound" is convenient and widely kept, but tightening outbound rules limits what a compromised instance can do, such as exfiltrating data to an arbitrary host. Stricter environments allow outbound only to known destinations: HTTPS to the VPC endpoints' security group, the database port to `sg-db`, and so on.

Common debugging facts: a connection that times out (rather than being refused) usually means a security group, NACL or route is missing; a "connection refused" means the packet arrived and nothing listened on the port. **VPC Reachability Analyzer** traces a path between two resources and names the blocking component, and **VPC Flow Logs** record accepted and rejected flows per interface.

## NACLs vs Security Groups {#c15-nacls}

A **network access control list (NACL)** is a firewall attached to a **subnet**. It filters every packet entering or leaving the subnet, in addition to whatever security groups the resources inside apply. Each subnet is associated with exactly one NACL.

### How NACLs evaluate traffic

NACLs differ from security groups in three ways that matter. They are **stateless**: each packet is evaluated on its own, with no memory of connections, so return traffic needs its own explicit rule. They support both **allow and deny** rules. And rules are **numbered and evaluated in order**, lowest number first; the first matching rule decides, and a final `*` rule denies anything unmatched.

The **default NACL** that comes with a VPC allows all traffic in both directions, so it has no effect until you change it. A **custom NACL** you create denies everything in both directions until you add rules, which is a frequent cause of "everything stopped working".

### The ephemeral-port trap

Statelessness is where NACLs catch people. When a client connects to your web server on port 443, the client uses a random high-numbered source port, an **ephemeral port**, and your server's responses go back to that port. Linux clients use 32768–60999 by default, Windows uses 49152–65535, and AWS services such as NAT gateways and load balancers use 1024–65535. A NACL on the public subnet that allows inbound 443 but allows outbound only 443 will let requests in and silently drop every response. The fix is an outbound rule allowing TCP 1024–65535 to the clients. The same applies in reverse: if instances in the subnet initiate outbound connections, the NACL must allow inbound responses on the ephemeral range.

```text title="A public-subnet NACL for a web tier"
Inbound
  100  TCP  443          0.0.0.0/0      ALLOW   # HTTPS from clients
  110  TCP  1024-65535   0.0.0.0/0      ALLOW   # responses to outbound calls
  120  TCP  443          203.0.113.0/24 DENY    # never reached: 100 matches first
  *    ALL  ALL          0.0.0.0/0      DENY
Outbound
  100  TCP  1024-65535   0.0.0.0/0      ALLOW   # responses to clients
  110  TCP  443          0.0.0.0/0      ALLOW   # outbound HTTPS
  *    ALL  ALL          0.0.0.0/0      DENY
```

Rule 120 illustrates the ordering mistake: it was meant to block a hostile network, but rule 100 already allowed all HTTPS, and the first match wins. Deny rules must have **lower numbers** than the allows they carve exceptions from; teams number in steps of 10 or 100 to leave room for inserting rules later.

### Comparison

| | Security group | Network ACL |
|---|---|---|
| Attached to | Network interface (resource) | Subnet |
| State | Stateful: return traffic allowed automatically | Stateless: return traffic needs rules |
| Rule types | Allow only | Allow and deny |
| Evaluation | All rules; any allow permits | In number order; first match decides |
| Can reference | CIDRs, prefix lists, other security groups | CIDRs only |
| Default | New SG: no inbound, all outbound | Default NACL: allow all; custom NACL: deny all |
| Typical role | Primary, fine-grained control per tier | Coarse subnet guardrails, blocking specific IP ranges |

In practice, security groups do almost all the work because they are stateful and can reference each other. NACLs add a second layer for coarse rules: blocking a known-bad CIDR (which security groups cannot do, having no deny), making a data subnet refuse anything outside the VPC regardless of any SG mistake, or meeting a compliance requirement for subnet-level controls. For an inbound packet to reach an instance, it must pass the route, the subnet's NACL inbound rules, and the SG inbound rules; the response must pass the NACL outbound rules (the SG allows it automatically).

## VPC Peering & Gateway/Interface Endpoints {#c15-vpc-peering-endpoints}

A VPC is isolated by design, but real systems need controlled connections: to other VPCs (another team's service, a shared-services VPC, a different account) and to AWS services such as S3, DynamoDB, ECR and Secrets Manager, whose public endpoints are on the internet. This section covers the main options for connecting **without** going over the public internet.

### VPC peering

A **VPC peering connection** links two VPCs, in the same or different accounts and Regions, so instances can talk using private IP addresses. One side requests, the other accepts, and then **both sides add routes** in their route tables pointing the other VPC's CIDR at the peering connection (`pcx-...`), and security groups must allow the traffic. Traffic stays on the AWS network, and there is no single point of failure or bandwidth bottleneck.

Two limits shape designs. The CIDR blocks **must not overlap**. And peering is **not transitive**: if A peers with B and B peers with C, A cannot reach C through B; you need an A–C peering too. With many VPCs, the number of connections grows as n(n−1)/2 (ten VPCs need 45). At that scale teams use **AWS Transit Gateway**, a regional hub that VPCs and VPN or Direct Connect links attach to, with route tables for controlling which attachments can reach which. Transit Gateway charges per attachment and per GB, so peering stays cheaper for a few high-traffic pairs.

### Gateway endpoints

Without special configuration, a private instance calling S3 goes through the NAT gateway to S3's public endpoint, paying NAT processing fees on every gigabyte. A **gateway VPC endpoint** removes that path. It exists only for **Amazon S3 and DynamoDB**, it is **free**, and it works through routing: you create the endpoint and choose route tables, and AWS adds a route whose destination is the service's **prefix list** (the set of the service's IP ranges in that Region) and whose target is the endpoint. Applications need no change; the same S3 hostnames now route privately.

An **endpoint policy** on the gateway endpoint can restrict which buckets are reachable through it, and a bucket policy condition such as `aws:SourceVpce` can require that a bucket be accessed only through that endpoint. Together, they stop a compromised instance from copying data to an attacker's bucket and stop the bucket being read from outside your network. Gateway endpoints work only for traffic originating in the VPC, not from on-premises networks or peered VPCs.

### Interface endpoints (AWS PrivateLink)

For most other AWS services (ECR, Secrets Manager, SQS, SNS, CloudWatch Logs, STS, KMS and many more) and for S3 when needed from on-premises, you use **interface endpoints**, built on **AWS PrivateLink**. An interface endpoint creates an elastic network interface with a private IP in each subnet you choose, protected by a security group. With **private DNS** enabled, the service's normal hostname (for example `secretsmanager.eu-west-1.amazonaws.com`) resolves inside the VPC to those private IPs, so SDKs work unchanged.

Interface endpoints are billed per endpoint per AZ per hour plus per GB, so a VPC with ten endpoints in three AZs carries a noticeable fixed cost. Whether that beats NAT depends on traffic volume and on whether you can remove the NAT entirely. A fully private ECS cluster with no NAT gateway, for example, needs interface endpoints for ECR (`ecr.api` and `ecr.dkr`), CloudWatch Logs and Secrets Manager, plus the **S3 gateway endpoint** because ECR stores image layers in S3.

PrivateLink also lets you **publish your own service** to other VPCs or accounts: put a Network Load Balancer in front of it and create an endpoint service; consumers create interface endpoints to it. Unlike peering, this exposes one service rather than a whole network, and overlapping CIDRs do not matter.

| Need | Use |
|---|---|
| Private access to S3 or DynamoDB from inside the VPC | Gateway endpoint (free) |
| Private access to other AWS services, or S3 from on-premises | Interface endpoint (PrivateLink) |
| Full network connectivity between two VPCs | VPC peering |
| Connectivity among many VPCs and on-premises networks | Transit Gateway |
| Expose one service to other VPCs or customers | PrivateLink endpoint service |
| Office or data centre to VPC | Site-to-Site VPN or Direct Connect |

## Bastion Hosts & Private Access Patterns {#c15-bastion-host}

Servers in private subnets have no public IP and no inbound path from the internet, which is the point. But engineers sometimes need a shell on one, or need to connect a SQL client to a private database. A **bastion host** (or jump box) is the traditional answer: a small, hardened instance in a public subnet that administrators SSH into, and from which they SSH onward to private instances.

### The classic bastion pattern

The bastion's security group allows SSH (TCP 22) only from the company's office or VPN IP range, never `0.0.0.0/0`. Private instances' security groups allow SSH only from the bastion's security group. Administrators connect with SSH agent forwarding or, better, `ProxyJump`, so private keys never sit on the bastion:

```bash title="SSH through a bastion with ProxyJump (not run here)"
ssh -J ec2-user@bastion.example.com ec2-user@10.0.10.25
# Port-forward to a private RDS instance, then point a SQL client at localhost:5432
ssh -J ec2-user@bastion.example.com -N \
  -L 5432:mydb.abc123.eu-west-1.rds.amazonaws.com:5432 ec2-user@10.0.10.25
```

The bastion works, but it has costs. It is an internet-facing server that must be patched and monitored, SSH keys must be distributed and rotated, port 22 is open to some range of the internet, and it is hard to audit exactly what each person did.

### AWS Systems Manager Session Manager

The modern default is **Session Manager**, part of AWS Systems Manager. The SSM Agent (preinstalled on Amazon Linux and many other AMIs) on each instance makes an **outbound** HTTPS connection to the Systems Manager service. An administrator runs `aws ssm start-session --target i-0abc...` or uses the console, and the service relays an interactive shell over that connection.

This removes every weak point of the bastion: **no inbound ports** are open on any instance, no bastion exists, no SSH keys are needed, access is controlled with IAM policies (which users can start sessions on which instances, by tag), and every session can be logged to CloudWatch Logs or S3 and recorded in CloudTrail. Session Manager also supports **port forwarding**, including to a remote host, so you can reach a private RDS database through any managed instance. The requirements are an instance profile with the `AmazonSSMManagedInstanceCore` managed policy ([[c15-iam-instance-profiles]]) and outbound reachability to the SSM endpoints, either through a NAT gateway or through interface endpoints for `ssm`, `ssmmessages` and `ec2messages`.

### Other options

- **EC2 Instance Connect Endpoint** creates a private endpoint in a subnet through which you can SSH or RDP to private instances using IAM authorisation, with no public IP and no bastion. It suits teams that want real SSH sessions without a jump host.
- **Client VPN or Site-to-Site VPN** puts administrators' machines on a network route into the VPC. It is broader access than a single session, so combine it with tight security groups.
- **No interactive access at all** is the strongest pattern for immutable infrastructure: instances are built from images, configured at boot, and replaced rather than repaired; logs and metrics are shipped out, so nobody needs a shell in production.

## How it works internally

A VPC is a software-defined network built on AWS's own physical network. Your instance's network interface is a virtual interface; on Nitro instances, the Nitro card handles encapsulation, routing decisions and security group enforcement for every packet before it leaves the host. That is why security groups add no measurable latency and why rules apply instantly: they are enforced on the host, not by a central appliance.

There is no real "router box" in a subnet. The "VPC router" at the subnet's `+1` address is a logical function implemented in that same virtualisation layer, using the route tables you configured. The DNS resolver at `+2` (also reachable at `169.254.169.253`) answers queries for private hostnames and endpoint names. Internet gateways, NAT gateways and endpoints are managed, horizontally scaled services that appear in your VPC as targets in route tables or as network interfaces. Connection tracking for security groups happens per interface, which is why security groups are stateful while NACLs, evaluated at the subnet boundary, are not.

## In real systems

- **Standard layout**: a `/16` per environment, three AZs, three subnet tiers per AZ (public for load balancers and NAT, private for applications, isolated for data), one NAT gateway per AZ, gateway endpoints for S3 and DynamoDB, all defined in Terraform.
- **Multi-account organisations**: a networking account owns Transit Gateway and shared VPCs; workload accounts attach to it; centralised egress VPCs inspect outbound traffic with AWS Network Firewall.
- **Observability**: VPC Flow Logs to S3 or CloudWatch Logs for security investigations; Reachability Analyzer for "why can't A reach B".
- **Kubernetes on EKS**: pods get VPC IP addresses from the subnet, so subnet sizing and IP exhaustion are real operational concerns ([[c15-eks]]).

## Trade-offs and alternatives

A carefully segmented VPC gives strong isolation, auditable network boundaries and hybrid connectivity. The costs are design effort, a few expensive building blocks (NAT gateways, interface endpoints, Transit Gateway data processing, public IPv4 charges), and planning mistakes (overlapping or too-small CIDRs) that are hard to undo. For very small projects, the default VPC or serverless services that do not need VPC attachment (Lambda without VPC access, DynamoDB, S3) avoid most of this, at the cost of weaker network-level isolation.

Within the VPC, the main design choices are: one NAT per AZ (resilient) or one shared NAT (cheaper but a single point of failure); NAT gateways or interface endpoints for AWS API traffic; peering or Transit Gateway for connecting VPCs; bastions or Session Manager for administration.

## Common mistakes

- **Database in a public subnet with a public IP.** One permissive security group rule exposes it to the internet. Fix: isolated data subnets with no internet route, and `sg-db` allowing only `sg-app`.
- **Opening SSH or the database port to `0.0.0.0/0` "temporarily".** Scanners find it within minutes. Fix: Session Manager, or a narrow CIDR or SG source.
- **Single NAT gateway for all AZs.** An AZ failure breaks outbound traffic everywhere. Fix: one NAT per AZ with per-AZ route tables.
- **Custom NACL without ephemeral-port rules.** Requests arrive but responses are dropped and connections time out. Fix: allow 1024–65535 for return traffic.
- **Thinking a private subnet means no internet access.** With a NAT route, instances can reach the internet outbound; private only means not reachable inbound.
- **Overlapping CIDRs** between VPCs or with the office network, discovered when peering is needed. Fix: a central IP plan from day one.
- **Pulling images and S3 data through NAT.** Large NAT bills. Fix: S3 gateway endpoint (free) and interface endpoints where traffic justifies them.
- **Tiny subnets for containers or Lambda.** IP exhaustion stops scaling. Fix: size application subnets generously.

## Interview perspective

**"Design the network for a three-tier web application."** Draw a VPC across two or three AZs with public, private and data subnets per AZ; ALB and NAT gateways in public subnets; app servers in private; RDS Multi-AZ in data subnets; security groups chained ALB → app → DB; NAT per AZ; S3 gateway endpoint; Flow Logs. Explain why each piece exists.

**"What makes a subnet public?"** A route `0.0.0.0/0` to an internet gateway in its route table. Instances additionally need a public or Elastic IP and permissive security group rules to be reachable.

**"Security groups vs NACLs?"** Stateful vs stateless, interface vs subnet, allow-only vs allow and deny, all rules vs ordered first match, and SG references. Strong candidates bring up the ephemeral-port issue unprompted.

**"How does a private instance pull a Docker image?"** Through a NAT gateway, or with no internet at all through ECR interface endpoints plus the S3 gateway endpoint.

Follow-ups to prepare: why peering is not transitive and what Transit Gateway adds; how to stop data exfiltration from a private subnet (endpoint policies, `aws:SourceVpce`, restricted outbound rules); why Session Manager is preferable to a bastion.

## Practice

1. Plan a VPC `10.20.0.0/16` for three AZs with public `/24`, application `/20` and data `/24` subnets. List each CIDR and its usable address count; extend `SubnetPlan.java` to print your plan.
2. Build the three-tier VPC in a sandbox (console or Terraform). Launch an instance in the private subnet and verify with Session Manager that it can reach the internet through NAT but cannot be reached from it.
3. Add a custom NACL to the public subnet that allows only inbound 443, and observe the load balancer health checks and client requests fail. Fix it with the minimum rules.
4. Remove the NAT route from the private subnet, add an S3 gateway endpoint, and confirm `aws s3 ls` still works while `curl https://example.com` does not.
5. Write the security group rules (with SG references) for: ALB on 443, app on 8080, PostgreSQL on 5432, Redis on 6379 used only by the app.

```quiz
Q: An instance in a subnet has a public IPv4 address, and its security group allows inbound TCP 443 from anywhere, but it cannot be reached from the internet. What is the most likely cause?
- [ ] Security groups block return traffic unless an outbound rule allows it
- [x] The subnet's route table has no `0.0.0.0/0` route to an internet gateway
- [ ] Public IPv4 addresses only work with Elastic IPs
- [ ] The VPC's local route overrides internet traffic
> A subnet is public only if its route table sends internet traffic to an internet gateway; without that route, responses cannot leave the VPC. Security groups are stateful, so return traffic needs no outbound rule, and auto-assigned public IPs work just like Elastic IPs for this purpose.
```

```quiz
Q: A custom NACL on a public subnet allows inbound TCP 443 from 0.0.0.0/0 and outbound TCP 443 to 0.0.0.0/0. Clients' HTTPS connections time out. Why?
- [ ] NACLs cannot allow port 443
- [ ] The security group must also allow outbound 443
- [x] Responses go to the clients' ephemeral ports, which the stateless NACL's outbound rules do not allow
- [ ] NACL rules take several hours to apply
> NACLs evaluate each packet independently. The server's responses are sent to the client's random high port (for example 49152–65535), so an outbound rule for 1024–65535 is needed. Security groups would allow the response automatically because they are stateful.
```

```quiz
Q: Private instances download large datasets from S3 in the same Region, and the NAT gateway bill is high. What is the cheapest effective fix?
- [ ] Move the instances to a public subnet
- [ ] Create an interface endpoint for every AWS service
- [x] Add an S3 gateway endpoint to the private subnets' route tables
- [ ] Peer the VPC with S3's VPC
> Gateway endpoints for S3 and DynamoDB are free and route traffic to the service's prefix list directly, bypassing the NAT gateway and its per-GB charge. Moving instances to public subnets weakens security, interface endpoints cost per hour and per GB, and S3 is not a VPC you can peer with.
```

## Quick revision {#quick-revision}

- VPC: isolated network per Region; primary CIDR `/16` to `/28`, private RFC 1918 range, cannot be changed; avoid overlaps with any network you may connect.
- Subnet: one AZ; AWS reserves 5 addresses (first 4 + last), so `/24` = 251 usable; size container subnets generously.
- Route table: one per subnet; local route always present; longest-prefix match; keep the main table private.
- Public subnet = `0.0.0.0/0` → internet gateway; instance also needs a public/Elastic IP and SG allow. Public IPv4 is charged.
- NAT gateway: in a public subnet with an Elastic IP; outbound-only for private subnets; zonal, so one per AZ; hourly + per-GB cost. IPv6 uses an egress-only internet gateway.
- Security groups: on interfaces, stateful, allow-only, all rules evaluated, can reference other SGs; default no inbound, all outbound.
- NACLs: on subnets, stateless, allow and deny, numbered first match, CIDRs only; default NACL allows all, custom denies all; allow ephemeral ports 1024–65535 for return traffic.
- Peering: private routing between two VPCs, no overlapping CIDRs, not transitive, routes on both sides. Transit Gateway for hub-and-spoke at scale.
- Gateway endpoints: S3 and DynamoDB only, free, route-table based. Interface endpoints: PrivateLink ENIs with private DNS, hourly + per-GB. PrivateLink endpoint services expose one service.
- Admin access: bastion (SSH 22 from narrow range, ProxyJump) vs Session Manager (no inbound ports, IAM, logged) vs EC2 Instance Connect Endpoint.

## Key takeaways {#key-takeaways}

- A VPC is your private, software-defined network; plan its CIDR and subnets carefully because they are hard to change.
- Whether a subnet is public or private is decided entirely by its route table: an internet gateway route makes it public.
- NAT gateways give private subnets outbound-only internet access; run one per AZ for resilience.
- Security groups are the main firewall: stateful, attached to resources, and best written as references between tiers.
- NACLs are a stateless, ordered subnet-level backstop; remember the ephemeral ports.
- Endpoints keep AWS service traffic private and off the NAT bill; peering and Transit Gateway connect networks.
- Prefer Session Manager over bastion hosts so private instances need no inbound access at all.
