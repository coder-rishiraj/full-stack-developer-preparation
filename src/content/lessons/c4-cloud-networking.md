---
summary: Cloud networking rebuilds the networking you already know, addresses, subnets, routers, NAT, firewalls and DNS, as software you configure through an API. You will learn how VPCs, subnets, gateways, security groups and cloud DNS fit together, and how containers, Kubernetes and service meshes add their own networking layers on top.
difficulty: intermediate
minutes: 70
objectives:
  - Design a VPC with public and private subnets across availability zones and plan its CIDR ranges
  - Explain how route tables, internet gateways and NAT gateways decide whether a subnet can reach or be reached from the internet
  - Compare security groups and network ACLs and write rules for a three-tier application
  - Trace a request from outside a Kubernetes cluster through Ingress, Service and kube-proxy to a pod
  - Explain how container bridge and overlay networks work and what a service mesh sidecar adds
---

## Introduction

In a data centre, building a network means buying switches, routers and firewalls, cabling them, and configuring each box. In the cloud, the same building blocks exist, but as resources you create with an API call or a Terraform file: a virtual network appears in seconds, a "router" is a route table you edit, a firewall is a list of rules attached to a server. The concepts from [[c4-ip-addressing]], [[c4-routing-nat]] and [[c4-network-security]] all still apply. What changes is that you are now responsible for designing the network yourself, and mistakes, such as a database in a public subnet or a security group open to `0.0.0.0/0`, are one line of configuration away.

On top of the cloud network, most backend services now run in containers, often orchestrated by Kubernetes. Containers and Kubernetes bring two more layers of virtual networking: each container gets its own network namespace and address, and Kubernetes gives every pod an IP and provides stable virtual addresses for groups of pods. A service mesh can add one more layer still, a proxy beside every service.

This lesson builds those layers from the bottom. Examples use AWS names because they are the most widely recognised; the table near the end maps them to Azure and Google Cloud, which work in very similar ways.

## Before you start

- **IP addresses and CIDR notation** — what `10.0.0.0/16` means and how prefixes divide address space. See [[c4-ip-addressing]].
- **Routing and NAT** — route tables, default routes, and how NAT lets private addresses reach the internet. See [[c4-routing-nat]].
- **DNS** — names, records and resolvers. See [[c4-dns]].
- **Firewalls and segmentation** — stateful filtering, default deny and the DMZ idea. See [[c4-firewalls]] and [[c4-network-segmentation]].
- **Load balancers** — what layer 4 and layer 7 balancing mean. See [[c4-load-balancers]].
- **Containers** — what an image and a container are. See [[c14-docker-images]].

## The intuition

Picture renting a floor in a large office tower. The tower (the cloud region) has its own infrastructure, but your floor is walled off: nobody else's corridors connect to yours. That floor is your **Virtual Private Cloud (VPC)**. You divide it into rooms (**subnets**). Some rooms have a door to the street (**public subnets** with a route to an **internet gateway**); others have no street door, and people inside can only send mail out through a mailroom that hides their room number (**private subnets** using a **NAT gateway**). Each desk has its own guard who checks who may approach it (**security groups**), and each room has a guard at the door checking a list (**network ACLs**). The building directory (**cloud DNS**) lets people find offices by name.

Containers are like hot desks inside a room: many temporary workers sharing one desk's phone line, each with an internal extension (container ports and bridges). Kubernetes is a reception desk that gives each team one stable phone number and forwards calls to whichever team member is available (Services). The analogy stops working at physical walls: in the cloud, isolation is enforced by the provider's virtualisation software, not by walls, and "rooms" in different buildings (availability zones) can still be part of one network.

## VPCs & Public/Private Subnets {#c4-vpc-subnets}

A **Virtual Private Cloud (VPC)** is a logically isolated virtual network inside a cloud provider's region, with an IP address range you choose. Resources you launch into it, virtual machines, databases, load balancers, containers, get private IP addresses from that range and can talk to each other, while traffic from other customers' VPCs cannot reach them unless you set up a connection. Azure calls the same thing a Virtual Network (VNet); Google Cloud calls it a VPC network.

### Choosing the address range

You give the VPC a **Classless Inter-Domain Routing (CIDR)** block, normally from the private ranges defined in RFC 1918: `10.0.0.0/8`, `172.16.0.0/12` or `192.168.0.0/16`. In AWS a VPC's primary IPv4 block can be between `/16` (65,536 addresses) and `/28` (16 addresses). A common choice is something like `10.20.0.0/16`.

Pick ranges deliberately. If you later connect this VPC to another VPC, to your office over a VPN, or to a partner, the ranges must not overlap, because a router cannot send `10.0.1.5` to two different places. Companies that give every team `10.0.0.0/16` by default discover this when they try to connect them. Keep a simple register of which range belongs to which environment.

### Subnets and availability zones

A **subnet** is a slice of the VPC's range placed in one **Availability Zone (AZ)**, a physically separate data centre (or group of them) within the region. A subnet cannot span AZs. To survive an AZ failure, you create matching subnets in at least two AZs and spread instances across them.

Not every address in a subnet is usable. AWS reserves five per subnet: the network address, the next three (VPC router, DNS, future use) and the broadcast address. A `/24` therefore gives 251 usable addresses, not 256. Kubernetes clusters that give every pod a VPC address can exhaust small subnets quickly, so size generously.

Here is a small program that carves a `/16` into `/20` subnets and reports usable addresses, which is how you might plan the layout.

```java title="SubnetPlanner.java"
public class SubnetPlanner {

    static long toLong(String ip) {
        String[] p = ip.split("\\.");
        long v = 0;
        for (String part : p) v = (v << 8) | Integer.parseInt(part);
        return v;
    }

    static String toIp(long v) {
        return ((v >> 24) & 255) + "." + ((v >> 16) & 255) + "."
                + ((v >> 8) & 255) + "." + (v & 255);
    }

    public static void main(String[] args) {
        String vpcBase = "10.20.0.0";
        int vpcPrefix = 16;
        int subnetPrefix = 20;
        String[] names = {"public-a", "public-b", "private-a", "private-b", "data-a", "data-b"};

        long base = toLong(vpcBase);
        long size = 1L << (32 - subnetPrefix);          // addresses per subnet
        long available = 1L << (subnetPrefix - vpcPrefix); // how many fit in the VPC
        System.out.println("VPC " + vpcBase + "/" + vpcPrefix + " holds "
                + available + " subnets of /" + subnetPrefix);

        for (int i = 0; i < names.length; i++) {
            long start = base + i * size;
            long end = start + size - 1;
            // AWS reserves the first four and the last address in every subnet.
            System.out.printf("%-10s %s/%d  %s - %s  usable=%d%n",
                    names[i], toIp(start), subnetPrefix, toIp(start), toIp(end), size - 5);
        }
    }
}
```

```output
VPC 10.20.0.0/16 holds 16 subnets of /20
public-a   10.20.0.0/20  10.20.0.0 - 10.20.15.255  usable=4091
public-b   10.20.16.0/20  10.20.16.0 - 10.20.31.255  usable=4091
private-a  10.20.32.0/20  10.20.32.0 - 10.20.47.255  usable=4091
private-b  10.20.48.0/20  10.20.48.0 - 10.20.63.255  usable=4091
data-a     10.20.64.0/20  10.20.64.0 - 10.20.79.255  usable=4091
data-b     10.20.80.0/20  10.20.80.0 - 10.20.95.255  usable=4091
```

The program converts the dotted address to a 32-bit number, so a subnet is just a start number plus a block size of 2^(32 − prefix). A `/20` holds 4,096 addresses, and 16 of them fit in a `/16`. Using six of the sixteen leaves room to add more tiers or AZs later without renumbering, which is far harder than planning ahead.

### What makes a subnet public or private

There is no "public" checkbox on a subnet in AWS. A subnet is **public** if its **route table** has a route sending internet-bound traffic (`0.0.0.0/0`) to an **internet gateway**. A subnet is **private** if it has no such route. Every route table also has an implicit **local** route for the VPC's own range, which is why all subnets in a VPC can reach each other by default, subject to firewall rules.

| Route table | Destination | Target | Meaning |
|---|---|---|---|
| public-rt | `10.20.0.0/16` | local | Reach anything in the VPC |
| public-rt | `0.0.0.0/0` | internet gateway | Everything else goes to the internet |
| private-rt | `10.20.0.0/16` | local | Reach anything in the VPC |
| private-rt | `0.0.0.0/0` | NAT gateway in public-a | Outbound internet via NAT |

A resource in a public subnet also needs a **public IP address** (or an Elastic IP) to be reachable from the internet; without one, the route exists but nothing outside can address it.

The standard layout puts only internet-facing load balancers (and perhaps a NAT gateway or bastion) in public subnets, application servers in private subnets, and databases in a further private "data" tier with even narrower rules. This is the DMZ pattern from [[c4-network-segmentation]] expressed in cloud resources.

```mermaid title="A two-AZ VPC with public and private subnets"
flowchart TB
  I((Internet)) <--> IGW[Internet gateway]
  subgraph VPC["VPC 10.20.0.0/16"]
    subgraph AZa["AZ a"]
      PA["public-a: load balancer, NAT gateway"]
      AA["private-a: app servers"]
      DA[("data-a: database primary")]
    end
    subgraph AZb["AZ b"]
      PB["public-b: load balancer"]
      AB["private-b: app servers"]
      DB2[("data-b: database standby")]
    end
  end
  IGW <--> PA
  IGW <--> PB
  PA --> AA
  PB --> AB
  AA --> DA
  AB --> DB2
```

### Connecting VPCs to other networks

VPCs are isolated by default, so connecting them is explicit. **VPC peering** links two VPCs directly; it is not transitive (if A peers with B and B with C, A cannot reach C through B). A **transit gateway** is a regional hub that many VPCs and VPNs attach to, avoiding a mesh of peerings. **Site-to-site VPN** and dedicated links (AWS Direct Connect, Azure ExpressRoute, Google Cloud Interconnect) connect to on-premises networks ([[c4-vpn-tunnels]]). **Private endpoints** (AWS PrivateLink and gateway endpoints) let private subnets reach provider services such as object storage without going over the internet.

## Internet Gateway vs NAT Gateway {#c4-internet-nat-gateway}

An **internet gateway** and a **NAT gateway** both connect a VPC to the internet, but they allow traffic in different directions. An internet gateway allows two-way traffic for resources that have public IP addresses: they can start connections out, and the internet can start connections in (if firewalls allow). A NAT gateway allows *outbound-only* connections for resources with only private addresses: they can reach the internet, for example to download packages or call a payment API, but nothing on the internet can start a connection to them.

### Internet gateway

An internet gateway is a horizontally scaled, redundant component the provider runs for you; you attach one to a VPC and point a route at it. It performs a one-to-one translation between an instance's private address and its public address. An instance at `10.20.1.15` with public IP `198.51.100.20` sends packets from its private address; the internet gateway rewrites the source to `198.51.100.20` on the way out and the destination back on the way in. The instance's operating system never sees its public IP on any interface, which surprises people the first time they run `ip addr`. There is no hourly charge for the gateway itself in AWS; you pay for data transfer.

### NAT gateway

A **NAT gateway** lives in a public subnet and has an Elastic IP. Private subnets route `0.0.0.0/0` to it. When an app server at `10.20.33.7` opens a connection to `api.stripe.com`, the packet goes to the NAT gateway, which rewrites the source to its own public address and a port it chooses, records the mapping, and forwards the packet through the internet gateway. Replies come back to that address and port, the NAT gateway looks up the mapping and forwards them to `10.20.33.7`. A packet arriving from the internet that matches no mapping is dropped, which is why nothing can initiate a connection inward. This is many-to-one NAT, also called Port Address Translation (PAT), as described in [[c4-routing-nat]].

```mermaid title="Outbound call from a private subnet"
sequenceDiagram
  participant App as App 10.20.33.7 (private)
  participant NAT as NAT gateway (public subnet)
  participant IGW as Internet gateway
  participant API as api.example.com
  App->>NAT: src 10.20.33.7:51000
  NAT->>IGW: src NAT public IP:1024 (mapping stored)
  IGW->>API: request
  API-->>IGW: reply to NAT public IP:1024
  IGW-->>NAT: reply
  NAT-->>App: reply to 10.20.33.7:51000
```

### Design points

A NAT gateway exists in one AZ. If you run a single NAT gateway in AZ a and AZ a fails, private subnets in AZ b lose internet access too; and traffic from AZ b to the AZ a gateway incurs cross-AZ data charges. The resilient pattern is one NAT gateway per AZ, with each AZ's private route table pointing to its local gateway.

NAT gateways are charged per hour and per gigabyte processed, and for chatty workloads, such as pulling large container images or sending logs to a provider service, the per-gigabyte cost can be surprising. Private endpoints for provider services remove that traffic from the NAT path.

The NAT gateway's public IP is also useful: all outbound traffic from private subnets appears to come from a small set of fixed addresses, which you can give to partners who allow-list your IPs.

| | Internet gateway | NAT gateway |
|---|---|---|
| Direction | Inbound and outbound | Outbound only (replies allowed back) |
| Used by | Resources with public IPs in public subnets | Resources with only private IPs |
| Translation | One-to-one private ↔ public | Many-to-one with port mapping |
| Placement | Attached to the VPC | In a public subnet, one AZ |
| Cost (AWS) | Data transfer only | Hourly plus per GB processed |

For IPv6, addresses are globally unique and there is no NAT; AWS offers an **egress-only internet gateway** that gives the same "outbound only" behaviour for IPv6.

## Security Groups vs Network ACLs {#c4-security-groups-nacl}

Cloud networks provide two built-in firewall layers. A **security group** is a stateful firewall attached to an individual network interface (and so to an instance, database or load balancer). A **network ACL (NACL)** is a stateless firewall attached to a subnet, evaluated for traffic entering or leaving that subnet. They overlap in purpose, and in practice most filtering is done with security groups, while NACLs serve as a coarse backstop.

### Security groups

Security groups contain only **allow** rules; anything not allowed is denied. Because they are **stateful**, if an inbound request is allowed, its response is allowed out automatically, and vice versa for outbound connections ([[c4-firewalls]] explains connection tracking). All rules in a group are evaluated together; order does not matter. By default a new AWS security group allows all outbound traffic and no inbound traffic.

Their most useful feature is that a rule's source can be **another security group** rather than an IP range. "Allow port 5432 from members of `sg-app`" means any instance carrying `sg-app` can connect to the database, whatever IP it currently has. As autoscaling replaces instances and IPs change, the rule stays correct. This is microsegmentation by workload identity.

Rules for a three-tier application:

| Security group | Inbound rule | Source |
|---|---|---|
| `sg-alb` (load balancer) | TCP 443 | `0.0.0.0/0` |
| `sg-app` (app servers) | TCP 8080 | `sg-alb` |
| `sg-db` (PostgreSQL) | TCP 5432 | `sg-app` |

Nothing can reach the app servers except the load balancer, and nothing can reach the database except the app servers. If the load balancer were somehow compromised, it still could not connect to port 5432.

### Network ACLs

NACLs have numbered rules with **allow and deny** actions, evaluated in order from the lowest number; the first match wins, and a final `*` rule denies everything else. The default NACL of a VPC allows all traffic in both directions; custom NACLs start by denying everything.

Because NACLs are **stateless**, return traffic is not automatic. If a subnet's servers accept HTTPS on 443, the NACL needs an inbound rule for 443 *and* an outbound rule allowing replies to the clients' ephemeral ports (commonly `1024-65535` to cover all client operating systems). Forgetting the outbound ephemeral rule is the classic NACL mistake: connections time out even though the security group looks correct.

NACLs earn their place for things security groups cannot do: an explicit **deny**, for example blocking a known abusive address range for a whole subnet, and a subnet-wide guard rail that holds even if someone attaches an over-permissive security group to an instance.

| | Security group | Network ACL |
|---|---|---|
| Attached to | Network interface (instance level) | Subnet |
| State | Stateful | Stateless |
| Rule actions | Allow only | Allow and deny |
| Evaluation | All rules together | In number order, first match |
| Sources | IP ranges or other security groups | IP ranges only |
| Typical use | Main per-workload firewall | Coarse subnet guard rail, explicit blocks |

A packet entering an instance passes the subnet's NACL first, then the instance's security group; both must allow it.

Other clouds differ in detail. Azure Network Security Groups are stateful, have priorities and both allow and deny rules, and attach to subnets or interfaces. Google Cloud VPC firewall rules are stateful, apply to the whole VPC network and target instances by network tag or service account.

> [!WARNING] `0.0.0.0/0` on anything other than the public entry point
> Exposing SSH (22), RDP (3389), databases or admin ports to the whole internet is one of the most common causes of cloud breaches. Reach instances through a bastion, a managed session service (such as AWS Systems Manager Session Manager) or a VPN, and reference security groups instead of wide IP ranges.

## Cloud DNS & Service Discovery {#c4-cloud-dns-discovery}

**Cloud DNS** is the provider's managed Domain Name System service: it hosts your zones and records and answers queries for them, both on the public internet and privately inside your VPCs. **Service discovery** is the broader problem of how one service finds the current network address of another when instances come and go constantly. DNS is the most common answer, but not the only one.

### Public and private zones

A **public hosted zone** (AWS Route 53, Azure DNS, Google Cloud DNS) answers queries from anywhere for a domain you own, such as `api.example.com`. A **private hosted zone** is associated with one or more VPCs and answers only queries that come from inside them, so you can give internal services names like `orders.internal.example.com` without publishing them. Each VPC has a provider resolver (in AWS it sits at the VPC base address plus two, for example `10.20.0.2`, and also at `169.254.169.253`) that instances use by default; it resolves private zones, provider-generated instance names and public names.

Managed DNS adds features beyond plain records. **Alias records** point a name, even the zone apex `example.com`, directly at a load balancer or CDN whose IPs change over time. **Routing policies** return different answers by weight (for gradual migrations), by latency or geography, or only if a **health check** passes (for failover between regions).

Hybrid setups often need DNS in both directions: on-premises servers resolving cloud private names, and cloud services resolving corporate names. Resolver endpoints and forwarding rules handle this.

### Why DNS alone is awkward for discovery

DNS was designed for records that change rarely. Clients and resolvers cache answers for the record's time-to-live (TTL), and some runtimes cache longer than the TTL. Older JVMs were notorious here: with a security manager installed, positive lookups were cached forever; in modern Java the default is 30 seconds when no security manager is present, controlled by the `networkaddress.cache.ttl` security property. If a service instance disappears and DNS still points at it, clients fail until caches expire. DNS also returns addresses only, not health or load.

### Discovery patterns

**Load balancer in front, DNS to the load balancer.** Services call a stable name that points to a load balancer, which tracks healthy instances. Simple and common; costs an extra hop.

**Service registry.** Instances register themselves (or are registered by the platform) in a registry such as Consul, Eureka or AWS Cloud Map, and send heartbeats. Clients query the registry, through DNS or an API, and choose an instance (**client-side discovery**), or a router queries it for them (**server-side discovery**).

**Platform-provided discovery.** Kubernetes gives every Service a DNS name such as `orders.shop.svc.cluster.local` that resolves to a stable virtual IP, behind which the platform tracks healthy pods. Applications inside the cluster usually need nothing else. This is covered in the Kubernetes section below.

A service mesh builds on whichever registry the platform provides, giving each sidecar a live list of endpoints so load balancing happens per request rather than per DNS lookup.

## Container Ports, Bridges & Overlay Networks {#c4-container-networking}

**Container networking** is how a container gets network access: its own IP address and ports, a path to other containers on the same host, a path to containers on other hosts, and a way for outside clients to reach it. Containers are isolated processes on a shared Linux kernel ([[c14-docker-images]]), and the isolation that matters for networking is the **network namespace**: a separate copy of the kernel's network stack with its own interfaces, IP addresses, routing table and port numbers. Two containers can both listen on port 8080 because each has its own namespace.

### The default bridge

With Docker's default **bridge** network, each container's namespace gets one end of a **veth pair**, a virtual cable whose other end sits on the host and is attached to a virtual switch, the Linux bridge `docker0`. Containers receive addresses from a private range (by default `172.17.0.0/16`), can reach each other through the bridge, and reach the outside world through NAT rules the Docker engine programs on the host, so outbound traffic leaves with the host's address.

```mermaid title="Docker bridge networking on one host"
flowchart LR
  subgraph Host
    C1["container A 172.17.0.2"] --- V1[veth] --- BR[["docker0 bridge 172.17.0.1"]]
    C2["container B 172.17.0.3"] --- V2[veth] --- BR
    BR --- NATR["NAT and port-forward rules"] --- ETH["host eth0"]
  end
  ETH <--> NET((Network))
```

### Publishing ports

A container's ports are invisible from outside the host until you **publish** them. `docker run -p 8080:80 nginx` tells Docker to forward the host's port 8080 to port 80 inside the container (via NAT rules and, in some cases, a userland proxy). The `EXPOSE` instruction in a Dockerfile is documentation only; it does not publish anything ([[c14-dockerfile]]).

By default `-p 8080:80` binds on all host interfaces, so the container is reachable from any network the host is on. Use `-p 127.0.0.1:8080:80` to limit it to the host itself. On Linux, Docker inserts its own `iptables` rules for published ports, and these are evaluated before rules managed by host firewall front-ends such as `ufw`, so a published port can be reachable even when `ufw` appears to block it. Docker's documentation describes this and the `DOCKER-USER` chain for adding your own filters.

### User-defined networks and other drivers

On a **user-defined bridge** network (`docker network create app-net`), containers can resolve each other by container name through Docker's embedded DNS server, which the default bridge does not provide. Docker Compose creates one such network per project, which is why a web container can connect to `db:5432`.

Other drivers exist for other needs. **host** networking skips the namespace and shares the host's stack, giving the best performance but no port isolation. **none** gives a container only a loopback interface. **macvlan** gives a container its own MAC address on the physical network.

### Overlay networks

A bridge connects containers on one host. To connect containers on many hosts as if they shared one network, platforms use an **overlay network**: each container gets an address from a cluster-wide range, and when a packet must go to a container on another host, the sending host wraps it inside a UDP packet addressed to the other host. The most common encapsulation is **VXLAN** (UDP port 4789), the same tunnelling idea as in [[c4-vpn-tunnels]] but usually without encryption. The receiving host unwraps it and delivers it to the container.

The physical network only sees host-to-host UDP traffic, so it needs no knowledge of container addresses. The cost is encapsulation overhead (about 50 bytes per packet for VXLAN, so the inner MTU must be smaller) and some CPU. Docker Swarm's overlay driver and Kubernetes network plugins such as Flannel (VXLAN mode) and Calico (VXLAN or IP-in-IP modes) work this way. The alternative is to avoid encapsulation by making container addresses routable on the underlying network, either through routing protocols (Calico with BGP) or by giving pods real VPC addresses, which AWS's VPC CNI plugin does on EKS.

## Kubernetes Pod, Service & Ingress Networking {#c4-kubernetes-networking}

**Kubernetes networking** is the set of rules and components that let pods talk to each other, give groups of pods stable addresses, and let traffic from outside the cluster reach them. Kubernetes defines the rules; plugins and node components implement them ([[c14-kubernetes]] introduces pods, deployments and services).

### The pod network model

Kubernetes requires a flat network for pods:

- Every **pod** gets its own IP address. All containers in a pod share that address and network namespace, so they reach each other on `localhost`.
- Every pod can reach every other pod's IP directly, on any node, **without NAT**.
- Agents on a node can reach all pods on that node.

Kubernetes does not implement this itself. A **Container Network Interface (CNI)** plugin, such as Calico, Cilium, Flannel or a cloud provider's plugin, sets up each pod's namespace and makes pod IPs routable across nodes, using an overlay or native routing as described in the previous section. Pod-to-pod reachability is open by default; restricting it requires **NetworkPolicy** objects, which only take effect if the CNI plugin enforces them.

### Services: stable addresses for changing pods

Pods are disposable. A deployment replaces them on every rollout, and each new pod gets a new IP. A **Service** solves this: it selects pods by label and gets a stable **ClusterIP**, a virtual IP from the cluster's service range, plus a DNS name `<service>.<namespace>.svc.cluster.local` served by the cluster DNS (CoreDNS). The control plane keeps an up-to-date list of ready pod endpoints in **EndpointSlice** objects.

The ClusterIP is not assigned to any interface. On each node, **kube-proxy** (or an eBPF-based replacement such as Cilium) programs rules, using iptables, IPVS or nftables, that catch packets addressed to `ClusterIP:port` and rewrite the destination to one ready pod's `IP:targetPort`. The choice of pod is effectively random per connection in iptables mode. Because the balancing is per connection, a client that keeps one long-lived HTTP/2 or gRPC connection open sends all its requests to one pod, a frequent cause of uneven load ([[c4-grpc]]).

```yaml title="orders-service.yaml"
apiVersion: v1
kind: Service
metadata:
  name: orders
  namespace: shop
spec:
  type: ClusterIP
  selector:
    app: orders          # any ready pod with this label becomes an endpoint
  ports:
    - port: 80           # clients connect to orders.shop.svc.cluster.local:80
      targetPort: 8080   # the container's actual port
```

### Service types

| Type | Reachable from | How |
|---|---|---|
| `ClusterIP` (default) | Inside the cluster | Virtual IP handled by kube-proxy |
| `NodePort` | Outside, via any node's IP | Opens a port (default range 30000–32767) on every node |
| `LoadBalancer` | Outside, via a cloud load balancer | Cloud controller provisions an external load balancer that targets the nodes or pods |
| `ExternalName` | Inside | DNS CNAME to an external name, no proxying |

A **headless** Service (`clusterIP: None`) has no virtual IP; DNS returns the pod IPs directly, which stateful systems such as databases use to address individual members.

### Ingress and Gateway API

Creating one cloud load balancer per Service is expensive and gives no HTTP-level routing. An **Ingress** is a resource describing HTTP routing rules, hostnames, paths and TLS certificates, that an **Ingress controller** (such as ingress-nginx, Traefik or a cloud provider's controller) implements, typically behind a single `LoadBalancer` Service. The controller terminates TLS and routes `shop.example.com/api/orders` to the `orders` Service. The newer **Gateway API** (GA in 2023) is the successor design, with separate resources for infrastructure owners (`Gateway`) and application teams (`HTTPRoute`) and richer routing such as traffic splitting and header matching.

```mermaid title="An external request reaching a pod"
sequenceDiagram
  participant U as User
  participant LB as Cloud load balancer
  participant IC as Ingress controller pod
  participant KP as kube-proxy rules on node
  participant P as orders pod 10.244.2.17:8080
  U->>LB: HTTPS shop.example.com/api/orders
  LB->>IC: forward to controller
  Note over IC: TLS terminated, path matches orders Service
  IC->>KP: connect to orders ClusterIP:80
  KP->>P: DNAT to ready endpoint
  P-->>U: response back along the path
```

Many controllers send traffic directly to pod endpoints rather than through the ClusterIP, skipping a hop; the logical path is the same.

## Service Mesh & Sidecar Proxies {#c4-service-mesh}

A **service mesh** is an infrastructure layer that handles service-to-service communication, encryption, identity, retries, timeouts, traffic routing and telemetry, outside the application code, usually by placing a proxy next to every service instance. Instead of every team implementing mutual TLS, retries and metrics in every language, the mesh does it uniformly in the proxies.

### Sidecars, data plane and control plane

In the classic design, each pod gets an extra container, a **sidecar proxy** (Envoy for Istio, the Rust-based linkerd2-proxy for Linkerd). Traffic redirection rules in the pod's network namespace send all inbound and outbound traffic through that proxy, so the application still connects to `http://orders` and never knows the proxy is there. The proxies together form the **data plane**. The **control plane** (for example Istio's `istiod`) configures them: it watches the Kubernetes API for services and endpoints, distributes routing rules, and acts as a certificate authority that issues each workload a short-lived certificate identifying it.

```mermaid title="Sidecars handle mTLS between services"
flowchart LR
  subgraph PodA["checkout pod"]
    A[checkout app] -->|plain localhost| PA[sidecar proxy]
  end
  subgraph PodB["orders pod"]
    PB[sidecar proxy] -->|plain localhost| B[orders app]
  end
  PA -->|"mTLS, identity checked"| PB
  CP[Control plane] -.->|"config, certificates"| PA
  CP -.->|"config, certificates"| PB
```

### What the mesh provides

**Mutual TLS and identity.** Sidecars encrypt traffic between pods and verify each other's certificates, so every call carries a cryptographic workload identity (in Istio, a SPIFFE identity derived from the Kubernetes service account). Authorization policies can then say "only `checkout` may call `orders` `POST /orders`". This is the zero-trust model from [[c4-network-segmentation]] applied inside the cluster.

**Traffic management.** Per-request load balancing (which fixes the long-lived-connection imbalance that kube-proxy has), retries with budgets, timeouts, circuit breaking, and traffic splitting for canary releases, for example sending 5% of requests to version 2.

**Observability.** Every proxy emits request metrics (rate, errors, latency) and can propagate tracing headers, giving a service-level view without instrumenting each application, although applications must still forward trace headers for traces to link up.

### Costs and alternatives

A mesh adds a hop through two proxies on every call, adding latency (often around a millisecond or less per hop, depending on configuration and load), memory and CPU for every sidecar, and a significant new system to operate and upgrade. Debugging becomes harder when a request fails in a proxy rather than the application. Misconfigured retries in both the application and the mesh can multiply load during an outage.

Alternatives exist along a spectrum. Libraries (Resilience4j and Spring Cloud in Java, or gRPC's built-in features) provide retries and load balancing in-process for single-language estates. **Sidecar-less** meshes reduce the cost: Istio's ambient mode uses a per-node proxy for mTLS and optional per-namespace proxies for HTTP features, and Cilium implements parts of the mesh in the kernel with eBPF. A mesh is worth it when you have many services, several languages, and a real requirement for mTLS everywhere and consistent traffic control; for a handful of services it is often more machinery than benefit.

## In real systems

**Infrastructure as code.** VPCs, subnets, route tables and security groups are almost always defined in Terraform, CloudFormation or Pulumi, reviewed like application code. This makes network changes auditable and repeatable across environments.

**Typical production layout.** A VPC per environment with non-overlapping ranges; public subnets with load balancers and NAT gateways in each AZ; private subnets running a managed Kubernetes cluster (EKS, AKS, GKE); a private data tier for managed databases; private endpoints for object storage and container registries; a transit gateway connecting VPCs and the corporate network.

**Provider mapping.**

| Concept | AWS | Azure | Google Cloud |
|---|---|---|---|
| Virtual network | VPC (regional) | VNet (regional) | VPC network (global, regional subnets) |
| Instance firewall | Security group | Network Security Group | VPC firewall rules |
| Subnet firewall | Network ACL | NSG on subnet | (firewall rules cover both) |
| Outbound NAT | NAT gateway | NAT Gateway | Cloud NAT |
| Managed DNS | Route 53 | Azure DNS | Cloud DNS |
| Managed Kubernetes | EKS | AKS | GKE |

**Debugging connectivity.** When a connection times out in the cloud, check in order: DNS resolution, the route table of the source subnet, NACLs in both directions (including ephemeral ports), security groups on both ends, and whether the process is listening on the right interface. VPC flow logs record accepted and rejected flows and show which layer dropped the traffic ([[c4-network-troubleshooting]]).

## Common mistakes

- **Overlapping CIDR ranges** between VPCs or with the office network, discovered only when peering or VPN fails. Plan ranges centrally.
- **Databases in public subnets** or with public IPs "for convenience". Keep them private and reach them through a bastion or session manager.
- **A single NAT gateway** for all AZs, which becomes a single point of failure and a cross-AZ cost.
- **Forgetting NACL outbound ephemeral ports**, causing timeouts that look like security group problems.
- **Publishing container ports on `0.0.0.0`** and assuming the host firewall protects them.
- **Assuming Kubernetes pods are isolated**. Without NetworkPolicies, any pod can reach any other.
- **Long-lived gRPC connections through a ClusterIP**, sending all load to one pod. Use client-side balancing, a headless Service, or a mesh.

## Interview perspective

**"What makes a subnet public?"** A route to an internet gateway in its route table (plus public IPs on resources). Explain the local route and the private subnet's default route to a NAT gateway.

**"Internet gateway vs NAT gateway?"** Two-way one-to-one translation versus outbound-only many-to-one; NAT gateway lives in a public subnet in one AZ; deploy one per AZ.

**"Security groups vs NACLs?"** Stateful, instance-level, allow-only, can reference other groups; versus stateless, subnet-level, ordered, allow and deny. Follow-up: why does traffic time out with a correct security group? The NACL's ephemeral port rule.

**"How does a request reach a pod?"** Load balancer → Ingress controller → Service ClusterIP → kube-proxy DNAT → pod IP via the CNI network. Mention DNS names and EndpointSlices.

**"When would you adopt a service mesh?"** Many services, multiple languages, mandatory mTLS and fine-grained traffic control; weigh against latency, resource use and operational complexity.

## Practice

1. Plan a VPC for three environments (dev, staging, prod), each with public, private and data subnets in three AZs. Assign non-overlapping CIDRs and check them with the `SubnetPlanner` program, changing it to print `/22` subnets.
2. Write security group rules for a setup where a bastion in a public subnet may SSH to app servers, and app servers may reach Redis on 6379 and PostgreSQL on 5432.
3. A NACL on the private subnet allows inbound 8080 from the public subnet and outbound 5432 to the data subnet. Users report timeouts. List the missing rules.
4. Write a Kubernetes Service and an Ingress rule that route `api.example.com/orders` to pods labelled `app: orders` listening on 8080.
5. Explain in a paragraph why a gRPC client talking to a ClusterIP Service might load only one of five pods, and two ways to fix it.

```quiz
Q: An instance in a subnet has a public IP, but nobody on the internet can reach it, and its security group allows port 443 from anywhere. What is the most likely cause?
- [ ] The VPC CIDR is too small
- [x] The subnet's route table has no `0.0.0.0/0` route to an internet gateway
- [ ] Security groups block inbound traffic by default even when a rule allows it
- [ ] Public IPs only work with NAT gateways
> A subnet is public only if its route table sends internet traffic to an internet gateway. Without that route, replies have no way out, and the subnet is effectively private despite the public IP. A NAT gateway would only allow outbound connections, never inbound.
```

```quiz
Q: Why can a security group rule use "source = `sg-app`" while a network ACL cannot?
- [ ] NACLs are newer and have not added the feature yet
- [ ] NACLs only filter UDP
- [x] Security groups attach to network interfaces, so the provider knows which interfaces carry `sg-app`; NACLs filter by IP range at the subnet boundary
- [ ] Because security groups are stateless
> Membership of a security group is a property of each interface, which lets rules follow workloads as their IPs change. NACLs are evaluated on packets crossing a subnet boundary using address ranges only. Security groups are stateful, not stateless, so the last option is wrong on the facts.
```

```quiz
Q: What does kube-proxy (in iptables mode) do with a packet sent to a Service's ClusterIP?
- [ ] Forwards it to the Kubernetes API server
- [ ] Sends it to the cloud load balancer
- [x] Rewrites the destination to the IP and port of one ready pod selected for that connection
- [ ] Delivers it to every pod behind the Service
> The ClusterIP is virtual: no interface owns it. Node rules catch packets to it and apply destination NAT to one ready endpoint, chosen per connection. That per-connection choice is why long-lived connections can concentrate load on one pod.
```

```quiz
Q: Which is the main benefit of an overlay network for containers across hosts?
- [x] The physical network does not need to know container addresses, because packets travel encapsulated between hosts
- [ ] It encrypts all container traffic automatically
- [ ] It removes the need for any IP addresses on containers
- [ ] It is faster than native routing because packets are smaller
> VXLAN-style overlays wrap container packets in host-to-host UDP, so any network that connects the hosts can carry them. Encryption is not part of VXLAN, and encapsulation makes packets larger and adds overhead, so native routing is usually somewhat faster.
```

## Quick revision {#quick-revision}

- **VPC**: isolated virtual network in a region with a CIDR you choose (AWS `/16`–`/28`, RFC 1918 ranges). Avoid overlaps with anything you may connect.
- **Subnet**: slice of the VPC in one AZ; AWS reserves 5 addresses each. Public = route `0.0.0.0/0` → internet gateway; private = no such route (often → NAT gateway). Local route connects all subnets.
- **Internet gateway**: two-way, one-to-one public ↔ private translation. **NAT gateway**: outbound-only, many-to-one, in a public subnet, one per AZ, charged per hour and GB. IPv6 uses an egress-only gateway.
- **Security group**: stateful, per interface, allow-only, sources can be other groups. **NACL**: stateless, per subnet, numbered allow/deny, needs ephemeral-port return rules.
- **Cloud DNS**: public and private zones, VPC resolver, alias records, weighted/latency/failover routing with health checks. DNS caching (TTL, JVM `networkaddress.cache.ttl`) limits it for discovery; registries and platforms fill the gap.
- **Containers**: network namespace per container; veth pair to a bridge (`docker0`); NAT outbound; `-p host:container` publishes; `EXPOSE` is documentation; user-defined networks give name-based DNS; overlay networks use VXLAN (UDP 4789) across hosts.
- **Kubernetes**: every pod has an IP, pod-to-pod without NAT via a CNI plugin; Services give a stable ClusterIP and DNS name; kube-proxy DNATs to a ready endpoint per connection; NodePort, LoadBalancer, headless; Ingress/Gateway API for HTTP routing; NetworkPolicy for isolation.
- **Service mesh**: sidecar proxies (data plane) configured by a control plane; mTLS with workload identity, retries, timeouts, traffic splitting, telemetry; costs latency, resources and operational complexity; ambient/eBPF variants reduce sidecar cost.

## Key takeaways {#key-takeaways}

- Cloud networking is classic networking expressed as API resources: CIDR planning, route tables, NAT and firewalls still decide everything.
- Whether a subnet is public is decided by its route table, not by a label; keep only entry points public.
- Use security groups that reference each other as the main firewall, and NACLs as a coarse, stateless backstop.
- DNS is the default discovery mechanism, but caching means platforms and registries are needed for fast-changing instances.
- Containers get their own network namespaces; bridges connect them on one host and overlays across hosts.
- Kubernetes gives pods routable IPs and Services stable virtual addresses implemented by per-node rules, with Ingress or Gateway API at the edge.
- A service mesh moves mTLS and traffic control into proxies; adopt it when the scale of services justifies the extra moving parts.
