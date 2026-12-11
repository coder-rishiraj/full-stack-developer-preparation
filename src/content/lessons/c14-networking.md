---
summary: Docker networking decides which containers can talk to each other, how they find each other by name, and how traffic from outside reaches them. You will learn how bridge networks are built from Linux primitives, why user-defined bridges beat the default one, when host, overlay or macvlan networking fits, how port publishing really works, and how Docker's embedded DNS resolves service names.
difficulty: intermediate
minutes: 50
objectives:
  - Explain how a container joins a bridge network through a network namespace, a veth pair and a Linux bridge
  - Compare the default bridge with user-defined bridges and choose the right one
  - Choose between bridge, host, overlay, macvlan and none drivers for a given requirement
  - Publish ports safely and explain why EXPOSE does not publish anything
  - Debug name resolution and connectivity between containers using Docker's embedded DNS
---

## Introduction

Every container gets its own view of the network: its own interfaces, IP addresses, routing table and port space. That isolation is why two containers can both listen on port 8080 without conflict. It also creates three questions that every backend engineer meets on their first day with Docker. How does the API container reach the database container? How does my browser on the host reach the API? And why does `localhost` inside a container not mean what I expect?

**Docker networking** answers those questions. Docker creates virtual networks from ordinary Linux kernel features, attaches containers to them, runs a small DNS server so containers can find each other by name, and writes firewall rules so chosen ports on the host forward into containers. A handful of **network drivers** — bridge, host, overlay, macvlan, none — cover different situations, from a laptop to a multi-host cluster.

Understanding this layer turns networking errors from mysteries into routine fixes: "connection refused" from the wrong address, "unknown host" from the wrong network, a database accidentally exposed to the internet from a careless port mapping. It is also the foundation for [[c14-compose]], which builds its service discovery on exactly these mechanisms, and for Kubernetes networking later.

## Before you start

- **Containers** — that a container is an isolated Linux process. See [[c14-containers]] and [[c14-docker-architecture]].
- **Basic IP networking** — IP addresses, ports, subnets like `172.17.0.0/16`, and what DNS does.
- **Running containers** — `docker run` and its common flags. See [[c14-docker-commands]].

## The intuition

Picture an office building. Each container is an office with its own internal phone extension system: inside the office, "extension 8080" means this office's phone. A **bridge network** is a floor's private switchboard: offices plugged into it can call each other directly, and a receptionist (Docker's DNS) knows each office's name. The building's main line is the host's network. **Publishing a port** is telling the front desk, "calls to the main number on extension 8080, put them through to office API".

Where the picture breaks down: in a real building one office can be on several floors at once only by having several phones — and that is exactly how Docker works. A container joined to two networks gets one interface on each.

## How container networking works internally

Docker builds container networking from three Linux kernel features.

A **network namespace** gives the container its own isolated network stack: interfaces, routes, firewall rules and port numbers. A process inside sees only the interfaces in its namespace. This is why `localhost` inside a container means the container itself, not the host.

A **veth pair** is a virtual cable with two ends. Docker puts one end inside the container's namespace, where it appears as `eth0`, and leaves the other end on the host.

A **Linux bridge** is a virtual network switch on the host. Docker plugs the host end of each veth pair into the bridge. Containers on the same bridge can reach each other at layer 2, like machines plugged into one physical switch. The bridge also has an IP address that acts as the containers' default gateway.

For traffic to and from the outside world, Docker programs the host firewall (iptables or nftables on Linux). Outbound traffic from containers is **masqueraded** — rewritten to look as if it came from the host's IP — so containers can reach the internet. Inbound traffic to a published port is **destination-NATed** (its destination address is rewritten) to the container's IP and port.

```mermaid title="Two containers on one bridge network"
flowchart LR
  subgraph host["Docker host"]
    subgraph ns1["api container namespace"]
      e1["eth0 172.18.0.2"]
    end
    subgraph ns2["db container namespace"]
      e2["eth0 172.18.0.3"]
    end
    br["Linux bridge br-xxxx 172.18.0.1"]
    nat["iptables NAT rules"]
    nic["host NIC"]
  end
  e1 --- br
  e2 --- br
  br --- nat --- nic
```

## Bridge Network (Default & User-Defined) {#c14-bridge-network}

A **bridge network** is Docker's default network type on a single host: a private virtual switch that connects containers to each other and, through NAT, to the outside. There are two flavours, and the difference between them causes one of the most common beginner problems.

### The default bridge

When Docker is installed it creates a network called `bridge`, backed by a Linux bridge interface named `docker0`. Any container started without `--network` joins it. On a fresh installation its settings look like this:

```bash
docker network inspect bridge --format '{{json .IPAM.Config}}'
```

```output
[{"Subnet":"172.17.0.0/16","Gateway":"172.17.0.1"}]
```

Containers on the default bridge get addresses like `172.17.0.2` and can reach each other **by IP address**. They cannot reach each other **by name**. If you start `docker run -d --name db postgres:16-alpine` and then `docker run --rm alpine ping db`, the ping fails with a "bad address" error, because the default bridge does not provide name resolution between containers. The old workaround, `--link`, is a deprecated legacy feature. IP addresses are no substitute: they are assigned at start and change whenever a container is recreated.

The default bridge also puts every container started without `--network` on one shared network, so unrelated projects on the same machine can reach each other.

### User-defined bridges

A **user-defined bridge** is one you create yourself:

```bash
docker network create shop-net
docker run -d --name db --network shop-net -e POSTGRES_PASSWORD=dev postgres:16-alpine
docker run -d --name api --network shop-net -p 8080:8080 \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://db:5432/postgres checkout-api:dev
```

Docker creates a new Linux bridge (named `br-` followed by part of the network ID) and a new subnet, typically from the `172.18.0.0/16` range onwards. Containers on it gain four things the default bridge lacks:

1. **Automatic DNS by container name** (and network alias). `db` resolves to the database's current IP, so the JDBC URL can say `db:5432`. How this works is covered in the [[c14-container-dns|service DNS section]] below.
2. **Isolation.** Only containers attached to `shop-net` can reach each other on it. Another project on its own network cannot reach your database, which is the behaviour you want on a shared machine.
3. **Live connect and disconnect.** `docker network connect shop-net some-container` attaches a running container to a second network without restarting it.
4. **Per-network configuration**, such as the subnet, Maximum Transmission Unit (MTU) or `--internal` (no outbound access at all).

Docker Compose creates a user-defined bridge for every project, which is why service names work in Compose without any setup. The practical rule is simple: **never rely on the default bridge for multi-container applications**. Create a network, or let Compose create one.

A container can be attached to several networks. A typical layout uses a `frontend` network for a reverse proxy and the API, and a `backend` network for the API and the database. The API has an interface on each; the proxy and the database share no network and cannot reach each other at all. This mirrors subnet segmentation in production.

## Host, Overlay & Macvlan Modes {#c14-host-overlay-macvlan}

Bridge is the default, but Docker ships other **network drivers** for situations where a private NAT-ed network is the wrong shape. Each answers a different question: "Do I want isolation at all?", "Do containers span several hosts?", "Must a container look like a physical machine on the LAN?"

### Host

With `--network host`, the container does **not** get its own network namespace. It shares the host's: same interfaces, same IP addresses, same port space. A server in the container listening on 8080 is listening on the host's port 8080 directly. There is no NAT and no veth hop, which removes a small amount of latency and CPU per packet, and `-p` flags are ignored because there is nothing to map.

The cost is the isolation itself. Two containers that both want port 8080 now conflict, as two host processes would. The container can see every host interface and connect to services bound only to the host's `localhost`. Host networking fits latency-sensitive network appliances, monitoring agents that need to see host traffic, and some performance tests. Note that this is a Linux feature: on Docker Desktop for macOS and Windows, containers run inside a virtual machine, so "the host" is that virtual machine; recent Docker Desktop versions offer host networking only as an opt-in setting with limitations.

### Overlay

A bridge spans a single host. An **overlay network** spans many Docker hosts, so a container on machine A can reach a container on machine B by name as if they shared a switch. Docker implements it by encapsulating container traffic in VXLAN (Virtual Extensible LAN) packets that travel over the hosts' real network. Overlay networks are used by Docker Swarm ([[c14-docker-swarm]]) and require Swarm mode to be initialised, which provides the shared state about which container lives where. Traffic between nodes can optionally be encrypted.

In practice most teams that need multi-host container networking run Kubernetes, which does not use Docker's overlay driver: a Container Network Interface (CNI) plugin such as Calico or Cilium provides pod networking instead. The idea is the same — a flat network across nodes — but the implementation belongs to the orchestrator.

### Macvlan (and ipvlan)

**Macvlan** gives each container its own Media Access Control (MAC) address and an IP address on the **physical** network, so to the rest of the LAN it looks like a separate machine plugged into the switch. There is no NAT and no port publishing: other machines reach the container's IP directly. This suits legacy applications that expect to own an IP on the LAN, or network appliances that must receive broadcast traffic.

Macvlan comes with sharp edges. Many networks (and most cloud providers) refuse multiple MAC addresses on one switch port, so the network may silently drop the traffic. By design, the host cannot talk directly to its own macvlan containers without extra configuration. **Ipvlan** is a related driver that shares the host's MAC address while giving containers their own IPs, which avoids the MAC-address restriction.

### None

`--network none` gives a container only a loopback interface. It is for batch jobs that must not touch the network at all — for example processing untrusted files.

| Driver | Scope | Isolation | Reach from outside | Typical use |
|---|---|---|---|---|
| bridge (user-defined) | One host | Per network | Published ports | Default for apps and Compose |
| host | One host | None (shares host stack) | Directly on host ports | Performance, host monitoring agents |
| overlay | Many hosts (Swarm) | Per network | Via Swarm routing | Multi-host Swarm services |
| macvlan / ipvlan | One host, on the LAN | Separate LAN identity | Container's own LAN IP | Legacy apps, network appliances |
| none | One container | Total | None | Offline batch jobs |

## Port Publishing & EXPOSE {#c14-port-publishing}

**Port publishing** makes a port inside a container reachable from outside Docker by mapping a host port to it. Without publishing, a container on a bridge network is reachable only from other containers on that network. With `-p 8080:8080`, Docker forwards traffic arriving at host port 8080 to port 8080 inside the container.

The syntax is `-p [HOST_IP:]HOST_PORT:CONTAINER_PORT[/PROTOCOL]`, host side first:

| Flag | Meaning |
|---|---|
| `-p 8080:8080` | Host port 8080 on **all** host interfaces → container 8080 |
| `-p 9000:8080` | Host 9000 → container 8080 (the app does not change) |
| `-p 127.0.0.1:5432:5432` | Only the host's loopback interface; other machines cannot connect |
| `-p 8080` | Random free host port → container 8080 (see it with `docker port`) |
| `-p 5353:53/udp` | UDP instead of the default TCP |
| `-P` | Publish every `EXPOSE`d port to random host ports |

Docker implements publishing by adding NAT rules to the host firewall that rewrite traffic for the host port to the container's IP and port. In some configurations it also runs a small helper process, `docker-proxy`, for cases such as connections from the host to its own published ports.

### EXPOSE is documentation

The Dockerfile instruction `EXPOSE 8080` records in the image's metadata that the process listens on 8080. It does **not** publish the port, open a firewall, or make anything reachable from the host. Its only mechanical effects are that `docker run -P` publishes the exposed ports and that tools can read it. Containers on the same network can reach any port the process listens on, exposed or not. Write `EXPOSE` because it tells readers and tooling what the image does; rely on `-p` (or Compose `ports:`) for actual access. See [[c14-dockerfile-syntax]].

### Two traps

**Binding to all interfaces publishes to the world.** `-p 5432:5432` listens on every interface of the host, including a public one on a cloud virtual machine. Worse, on Linux Docker inserts its own firewall rules ahead of many host firewall front-ends, so a `ufw` rule that blocks 5432 may not stop traffic to a published container port. For databases and admin tools on developer machines and servers, publish on `127.0.0.1`, or do not publish at all and let only containers on the network connect. In production, databases should not be published; access goes through the cloud network's security groups and private subnets.

**The app must listen on the container's interface, not its loopback.** Publishing forwards traffic to the container's `eth0` address. If the process inside binds to `127.0.0.1`, it only accepts connections from inside its own namespace, and published traffic gets "connection reset" or "empty reply". Spring Boot binds to all interfaces by default, but development servers for other stacks (Vite, Flask, some Node servers) often default to `127.0.0.1` and need `0.0.0.0`.

> [!NOTE] Reaching the host from a container
> Inside a container, `localhost` is the container. To call a service running on the host, Docker Desktop provides the name `host.docker.internal`. On Linux, add `--add-host=host.docker.internal:host-gateway` (or `extra_hosts` in Compose) to get the same name.

## Service DNS Between Containers {#c14-container-dns}

**Service DNS** is the mechanism that lets one container reach another by name — `db`, `cache`, `orders-api` — instead of by IP address. It exists because container IPs are disposable: every time a container is recreated it may get a new address, and a configuration file full of IPs would break on every deployment. Names stay stable while addresses change underneath them.

### The embedded DNS server

On user-defined networks, Docker runs an **embedded DNS server** for every container, reachable inside the container at `127.0.0.11`. Docker writes that address into the container's `/etc/resolv.conf`. When the API looks up `db`:

1. The JVM's resolver sends the query to `127.0.0.11`.
2. Docker's DNS server checks whether `db` is the name or alias of a container on a network the API shares. If so, it answers with that container's IP on the shared network.
3. If not, it forwards the query to the DNS servers the host uses, so `api.stripe.com` still resolves normally.

Because the answer comes from networks the asking container is attached to, a container cannot resolve names on networks it is not on. Isolation and discovery use the same boundary.

```mermaid title="Name resolution from the api container"
sequenceDiagram
  participant A as api (JVM)
  participant D as Embedded DNS 127.0.0.11
  participant U as Host's upstream DNS
  A->>D: A record for db?
  D-->>A: 172.18.0.3 (container on shared network)
  A->>D: A record for api.stripe.com?
  D->>U: forward query
  U-->>D: public IP
  D-->>A: public IP
```

### Which names resolve

On a user-defined network a container can be reached by its **container name** (`--name db`) and by any **network alias** (`--network-alias postgres`). Compose adds the **service name** as an alias, so in a Compose project both `db` and `shop-db-1` work; always use the service name, which stays the same as replicas come and go.

When several containers share one alias — the replicas of a scaled Compose service, or containers started with the same `--network-alias` — a lookup returns **all** their IPs. Clients that try addresses in order or pick one at random give a rough form of load balancing, often called DNS round robin. It is only rough: clients cache answers, and an answer can include a container that is running but not yet ready. See [[c14-compose-scaling]] for how this plays out with a proxy.

### Java and DNS caching

The JVM caches successful DNS lookups. Without a security manager, the default cache time is 30 seconds (`networkaddress.cache.ttl` in the JDK's `java.security` file), so a long-running service notices a changed IP within that window. Connection pools add their own layer: an open JDBC connection keeps talking to the old IP until it fails and is replaced, which is one reason pools need validation and maximum lifetimes.

### Debugging DNS and connectivity

When a container cannot reach another, check in this order:

1. **Are they on the same network?** `docker network inspect shop-net` lists attached containers. Most "unknown host" errors are a container on the default bridge or on a different Compose project's network.
2. **Does the name resolve?** `docker exec api getent hosts db` (or `nslookup db` where installed) inside the client container. Distroless images have no such tools; attach a throwaway debugging container to the same network, such as `docker run --rm --network shop-net busybox nslookup db`.
3. **Is the target listening on the right interface and port?** Resolution can succeed while the connection is refused because the server bound `127.0.0.1` or is still starting.
4. **Are you using the container port?** Between containers you use the *container* port (`db:5432`), never the host-published port.

## In real systems

On developer machines and CI runners, Docker networking almost always means Compose-created user-defined bridges, with a few ports published on `127.0.0.1`. In production on Kubernetes, the same jobs are done by different parts: the CNI plugin gives every pod an IP on a cluster-wide network, a Kubernetes **Service** provides a stable name and virtual IP that load-balances across ready pods, NetworkPolicies restrict which pods can talk, and Ingress or cloud load balancers handle traffic from outside. On Amazon ECS with the `awsvpc` mode, each task gets its own network interface in the Virtual Private Cloud (VPC), governed by security groups. Knowing the Docker version of each idea — network, DNS name, published port — makes those production equivalents easy to map. See [[c14-kubernetes]] and [[c14-ecs]].

## Trade-offs and alternatives

User-defined bridges cost a NAT hop for published traffic and a userland DNS lookup, both negligible for typical web services, and give isolation plus discovery. Host networking removes those costs but gives up isolation and portability. Overlay networking adds encapsulation overhead and depends on Swarm. Macvlan is the most "real" network identity and the most likely to clash with network policy. For nearly all backend services the default answer is a user-defined bridge locally and the orchestrator's network in production.

## Common mistakes

- **Relying on the default bridge.** Names do not resolve there. Create a network.
- **Using `localhost` to reach another container.** It refers to the caller's own namespace. Use the service or container name.
- **Using the published host port between containers.** Use the container port on the shared network.
- **Believing `EXPOSE` publishes a port.** Only `-p`/`ports:` does.
- **Publishing databases on `0.0.0.0`.** Bind to `127.0.0.1` or do not publish; do not count on a host firewall front-end to block Docker-published ports.
- **App bound to `127.0.0.1` inside the container.** Bind to `0.0.0.0`.
- **"Port is already allocated".** Another container or host process holds that host port; choose another host port.

## Interview perspective

**"How do two containers communicate?"** Put them on the same user-defined network; Docker's embedded DNS resolves container and service names to their IPs; connect on the container port. Mention why the default bridge is not enough.

**"What is the difference between `EXPOSE` and `-p`?"** `EXPOSE` is image metadata; `-p` creates the host-to-container NAT mapping. A follow-up may probe binding to `127.0.0.1` versus all interfaces and the firewall-bypass issue.

**"When would you use host networking?"** For performance-critical or host-observing workloads on Linux, accepting port conflicts and no isolation.

**"Docker network versus Kubernetes Service?"** A Docker network gives connectivity and name resolution to containers on one host (or a Swarm). A Kubernetes Service is a stable virtual endpoint that load-balances across ready pods anywhere in the cluster, and only ready pods receive traffic.

## Practice

1. Start two containers on the default bridge and try to ping one from the other by name. Then repeat on a user-defined network and compare.
2. Attach a debugging container to a Compose project's network and use `nslookup` to resolve a scaled service. Count the addresses returned.
3. Publish PostgreSQL once on `0.0.0.0` and once on `127.0.0.1`, and test from another machine on your network which one is reachable.
4. Run a development server bound to `127.0.0.1` inside a container with `-p`, observe the failure, and fix it by binding to `0.0.0.0`.

```quiz
Q: Two containers started with plain `docker run` (no `--network`) cannot reach each other by name, but they can by IP. Why?
- [ ] The containers need `EXPOSE` in their Dockerfiles
- [x] They are on the default bridge, which does not provide DNS between containers
- [ ] Container names only resolve when ports are published
- [ ] Docker DNS only works with the host network driver
> Containers without `--network` join the default `bridge` network, which has no container name resolution. User-defined networks run the embedded DNS server at `127.0.0.11`. `EXPOSE` and published ports are unrelated to name resolution.
```

```quiz
Q: `docker run -p 5432:5432 postgres:16-alpine` on a cloud virtual machine with a public IP. What is the risk?
- [ ] None, because `EXPOSE` keeps it private
- [ ] The port is reachable only from other containers
- [x] It listens on all host interfaces, potentially the public one, and Docker's rules can bypass host firewall front-ends
- [ ] PostgreSQL refuses connections from published ports
> Without a host IP, publishing binds every interface. Docker inserts its own NAT and filter rules, which tools like ufw may not govern. Publish on `127.0.0.1` or not at all.
```

```quiz
Q: Inside the `api` container, which URL reaches PostgreSQL running in the `db` container on the same user-defined network, published as `-p 5433:5432`?
- [ ] `jdbc:postgresql://localhost:5433/shop`
- [ ] `jdbc:postgresql://localhost:5432/shop`
- [x] `jdbc:postgresql://db:5432/shop`
- [ ] `jdbc:postgresql://db:5433/shop`
> Between containers you use the container name (resolved by embedded DNS) and the port the server listens on inside its container, 5432. `localhost` is the api container itself, and 5433 exists only on the host.
```

## Quick revision {#quick-revision}

- Container networking = network namespace + veth pair + Linux bridge + iptables NAT.
- Default `bridge` (`docker0`, `172.17.0.0/16`): IP only, no name DNS, everything shared.
- User-defined bridge: DNS by name/alias, isolation, live connect, custom subnet; Compose makes one per project.
- `host`: shares host stack, no NAT, `-p` ignored, port conflicts; Linux feature.
- `overlay`: multi-host via VXLAN, Swarm. Kubernetes uses CNI plugins instead.
- `macvlan`/`ipvlan`: own IP on the LAN; host cannot reach macvlan containers by default.
- `none`: loopback only.
- `-p HOST:CONTAINER`, all interfaces by default; `127.0.0.1:` limits; `-P` publishes `EXPOSE`d ports to random ports.
- `EXPOSE` = metadata only.
- Docker-published ports can bypass ufw-style firewalls; do not publish databases publicly.
- App must bind `0.0.0.0` inside the container.
- Embedded DNS `127.0.0.11`; resolves names on shared networks, forwards others upstream.
- Shared alias → all IPs (DNS round robin); JVM caches lookups 30 s by default.
- Between containers: service name + container port. To the host: `host.docker.internal`.

## Key takeaways {#key-takeaways}

- Each container has its own network stack; `localhost` inside it means itself.
- Always put cooperating containers on a user-defined network so they find each other by name.
- Pick the driver by the question it answers: isolation (bridge), none (host), many hosts (overlay), LAN identity (macvlan).
- Publishing is a NAT rule from host to container; `EXPOSE` only documents, and careless publishing exposes services to the network.
- Names, not IPs, are the stable interface between services, both here and in production orchestrators.
- Next, [[c14-volumes]] covers how containers keep data, the other half of running stateful services.
