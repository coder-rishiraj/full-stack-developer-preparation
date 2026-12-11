---
summary: Docker Compose describes a multi-container application — your API, its database, its cache — in one YAML file and starts the whole stack with a single command. You will learn how services, networks and volumes are declared, how to make startup order reliable with health checks, how to run several replicas locally, and why Compose belongs in development and CI rather than production.
difficulty: intermediate
minutes: 50
objectives:
  - Write a compose.yaml that runs a Spring Boot API with PostgreSQL and Redis on a private network with persistent data
  - Explain how service names become hostnames and how environment, ports and volumes are wired
  - Use depends_on with service_healthy and a correct healthcheck to remove startup races
  - Scale a service locally and explain the port and naming constraints that scaling imposes
  - Compare Compose with production orchestrators and decide what each is responsible for
---

## Introduction

A realistic backend service does not run alone. A checkout API needs PostgreSQL, Redis, perhaps Kafka and a mock payment provider. Starting these by hand means a page of `docker run` commands with the right networks, environment variables, port mappings and volumes, typed in the right order, by every developer, every morning. One wrong flag and the API cannot reach the database.

**Docker Compose** replaces that page with a single declarative file, `compose.yaml`, that lists the **services** (containers) of the application and how they connect. `docker compose up` reads the file, creates a private network, creates volumes, builds or pulls images and starts the containers. `docker compose down` removes them again. The file lives in the repository, so a new team member is productive after one command, and CI can start the same stack for integration tests.

Compose is "orchestration lite" for **one machine**. It knows nothing about clusters, node failures or rolling upgrades. That limit is exactly what makes it simple, and it is why the last section of this lesson explains where Compose stops and Kubernetes or ECS take over.

## Before you start

- **Dockerfiles and images** — how the API image is built. See [[c14-dockerfile]] and [[c14-multi-stage]].
- **Docker networking basics** — that containers on a user-defined network reach each other by name. See [[c14-networking]]; this lesson explains just enough of it to stand alone.
- **Volumes** — that container file systems are disposable and data needs a volume. See [[c14-volumes]].
- **Environment-based configuration** in Spring Boot — `SPRING_DATASOURCE_URL` overriding `spring.datasource.url`. See [[c14-env-vars]].

## The intuition

Imagine the stage manager's sheet for a theatre production. It lists every actor (service), which costume each wears (image), which door they enter by (ports), which props they keep between shows (volumes), and who must be on stage before whom (dependencies). The stage manager does not act; they read the sheet and set everything up the same way every night.

Compose is that stage manager, and `compose.yaml` is the sheet. The analogy has one important gap, which is the subject of a whole section below: a stage manager knows to wait until an actor is actually *ready*, not merely in the building. Compose, by default, only knows that a container has *started*. You must tell it how to check readiness.

## Services, Networks & Volumes in YAML {#c14-compose-services}

A Compose file has three main top-level keys. **`services`** declares the containers. **`networks`** declares the virtual networks they attach to. **`volumes`** declares named storage that outlives containers. The modern file name is `compose.yaml` (`docker-compose.yml` is still accepted), and the old top-level `version:` key is obsolete: Compose v2 ignores it and prints a warning.

Here is a complete local stack for a Spring Boot API with PostgreSQL and Redis:

```yaml title="compose.yaml"
name: shop

services:
  api:
    build: .
    image: checkout-api:dev
    ports:
      - "8080:8080"
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://db:5432/shop
      SPRING_DATASOURCE_USERNAME: shop
      SPRING_DATASOURCE_PASSWORD: ${DB_PASSWORD:?set DB_PASSWORD in .env}
      SPRING_DATA_REDIS_HOST: cache
    depends_on:
      db:
        condition: service_healthy
      cache:
        condition: service_started
    networks: [backend]

  db:
    image: postgres:16-alpine
    environment:
      POSTGRES_DB: shop
      POSTGRES_USER: shop
      POSTGRES_PASSWORD: ${DB_PASSWORD:?set DB_PASSWORD in .env}
    ports:
      - "127.0.0.1:5432:5432"
    volumes:
      - db-data:/var/lib/postgresql/data
      - ./db/init:/docker-entrypoint-initdb.d:ro
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U shop -d shop"]
      interval: 5s
      timeout: 3s
      retries: 10
      start_period: 10s
    networks: [backend]

  cache:
    image: redis:7-alpine
    networks: [backend]

volumes:
  db-data:

networks:
  backend:
```

### Services

Each key under `services` is a service name: `api`, `db`, `cache`. A service either **builds** an image (`build: .` runs the Dockerfile in the current directory) or uses an existing **image** (`postgres:16-alpine`). Giving `api` both keys builds the image and tags it `checkout-api:dev`.

**`environment`** sets variables in the container. Spring Boot's relaxed binding maps `SPRING_DATASOURCE_URL` to `spring.datasource.url`, so the API needs no Compose-specific config file. The `${DB_PASSWORD:?...}` syntax is **interpolation**: Compose substitutes the value from your shell or from a `.env` file in the project directory, and the `:?` form stops with that error message if the variable is missing. When `DB_PASSWORD` is unset, `docker compose config` reports:

```output
error while interpolating services.api.environment.SPRING_DATASOURCE_PASSWORD: required variable DB_PASSWORD is missing a value: set DB_PASSWORD in .env
```

Keeping the real value in a git-ignored `.env` (with a committed `.env.example` showing the variable names) keeps passwords out of the repository. `env_file: api.env` loads a whole file of variables into one container, which is the other common pattern.

**`ports`** publishes container ports on the host, in `HOST:CONTAINER` order. `"8080:8080"` lets your browser reach the API at `localhost:8080`. `"127.0.0.1:5432:5432"` publishes PostgreSQL only on the loopback interface, so your IDE's database tool can connect but other machines on the network cannot. Services do *not* need published ports to talk to each other — the API reaches the database on the internal network. Publishing is only for traffic from outside Docker; see [[c14-port-publishing]].

### Networks and service discovery

The `backend` network is a user-defined bridge network that Compose creates as `shop_backend`. Every service attached to it can reach the others **by service name**: the JDBC URL says `db`, and Docker's embedded DNS server resolves `db` to the database container's current IP address. You never hard-code IPs, which is fortunate, because they change every time a container is recreated. How that DNS works is covered in [[c14-container-dns]].

If you declare no networks at all, Compose creates one called `<project>_default` and attaches every service, which is enough for most local stacks. Declaring networks explicitly lets you isolate tiers: a `frontend` network for a reverse proxy and the API, a `backend` network for the API and database. The proxy then cannot reach the database at all, which mirrors production network segmentation.

### Volumes

A container's writable layer disappears when the container is removed. **Named volumes** such as `db-data` are managed by Docker and survive `docker compose down`, so the database keeps its rows between sessions. They are removed only by `docker compose down -v` (or `docker volume rm`), which is how you reset to a clean database.

The second entry, `./db/init:/docker-entrypoint-initdb.d:ro`, is a **bind mount**: a host directory mapped into the container, here read-only (`:ro`). The official PostgreSQL image runs the SQL scripts in that directory the first time it initialises an empty data directory — and only then. If the `db-data` volume already contains a database, changed init scripts are ignored, which surprises people; `down -v` and `up` re-runs them. [[c14-named-vs-bind]] compares the two kinds of mount.

### The project and its lifecycle

The **project name** (`name: shop`, or by default the directory name) prefixes every resource: containers are named `shop-api-1`, `shop-db-1`, the network `shop_backend`, the volume `shop_db-data`. Two checkouts of the same repository in different directories therefore do not collide, and you can run `docker compose -p feature-x up` for an isolated second copy.

The everyday commands are `docker compose up -d` (start in the background, building if needed), `docker compose logs -f api`, `docker compose ps`, `docker compose exec db psql -U shop`, `docker compose up -d --build api` (rebuild after code changes) and `docker compose down`. Compose v2 is the `docker compose` plugin, written in Go; the older Python `docker-compose` command is end-of-life.

Two more features keep one file useful for many situations. **Override files**: Compose automatically merges `compose.override.yaml` on top of `compose.yaml`, so personal tweaks (debug ports, a local profile) stay out of the shared file, and `-f a.yaml -f b.yaml` merges any files you name. **Profiles**: a service with `profiles: [tools]` — say pgAdmin or a fake mail server — starts only when you run `docker compose --profile tools up`.

## depends_on & Healthchecks {#c14-compose-depends-health}

**`depends_on`** declares that one service needs another, so Compose starts the dependency first and stops it last. The catch is what "first" means. With the short form, `depends_on: [db]`, Compose waits only until the `db` *container has started* — the process has been launched. PostgreSQL then spends several seconds initialising before it accepts connections. Meanwhile the API starts, Spring Boot's connection pool tries to connect, gets "connection refused", and the application fails to start. Sometimes it works because the database happened to be fast. That is a **startup race**, and it makes local environments and CI pipelines flaky.

The fix has two parts. First, give the dependency a **`healthcheck`** that tests real readiness. Second, use the long form of `depends_on` with **`condition: service_healthy`**, so Compose waits until the health check passes.

```yaml title="Readiness-aware startup (excerpt)"
services:
  api:
    depends_on:
      db:
        condition: service_healthy
        restart: true
  db:
    image: postgres:16-alpine
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U shop -d shop"]
      interval: 5s
      timeout: 3s
      retries: 10
      start_period: 10s
```

The health check runs inside the `db` container. `pg_isready` ships with the PostgreSQL image and exits 0 only when the server accepts connections. `CMD-SHELL` runs the string through the container's shell; the alternative `["CMD", "pg_isready", "-U", "shop"]` runs the program directly. Docker runs the test every `interval`. A run that takes longer than `timeout` counts as a failure; after `retries` consecutive failures the container is `unhealthy`. Failures during `start_period` do not count. Until the first success the state is `starting`.

The timeline with and without the condition looks like this:

| Time | `depends_on: [db]` | `condition: service_healthy` |
|---|---|---|
| 0 s | `db` container starts | `db` container starts |
| 0.2 s | `api` starts immediately | `api` waits (db: `starting`) |
| 3 s | API tries JDBC, connection refused, exits | waiting |
| 6 s | PostgreSQL ready | `pg_isready` succeeds → `healthy` |
| 6.1 s | — | `api` starts and connects |

(Exact timings depend on the machine; the order is what matters.)

The three conditions are:

| Condition | Waits until |
|---|---|
| `service_started` | The container has started (the short-form behaviour) |
| `service_healthy` | Its `healthcheck` reports healthy |
| `service_completed_successfully` | It has run to completion with exit code 0 |

`service_completed_successfully` is perfect for one-shot jobs: a `migrate` service that runs Flyway against the database and exits, with the API depending on it. `restart: true` (Compose 2.17 and later) makes Compose restart the API when you explicitly restart the database with a Compose command.

Use a check that matches what the dependent needs. For Redis, `["CMD", "redis-cli", "ping"]`. For your own Spring Boot service, a check against `/actuator/health/readiness`, using a tool that exists in the image — many slim images have no `curl`, as noted in [[c14-dockerfile-syntax]].

> [!WARNING] Healthy at startup is not healthy forever
> `depends_on` only orders *startup*. If the database restarts later, Compose does not pause the API. Your application still needs connection-pool retry and sensible timeouts, exactly as it would in production — see [[c12-health-checks]]. Spring Boot's HikariCP will keep retrying connections after startup.

## Scaling Services Locally {#c14-compose-scaling}

**Scaling** in Compose means running several identical containers, called **replicas**, of one service on your machine. You do this to test behaviour that only appears with more than one instance: that sessions are not stored in memory, that a scheduled job does not run twice, that consumers in a Kafka consumer group share partitions, or that a load balancer spreads traffic.

```bash
docker compose up -d --scale api=3
```

You can also set a default in the file with `deploy: { replicas: 3 }`. Compose creates `shop-api-1`, `shop-api-2` and `shop-api-3`, all from the same service definition, all on the same networks.

Two constraints come from the fact that the replicas are identical copies:

**Fixed host ports conflict.** With `ports: ["8080:8080"]`, the second replica tries to bind host port 8080, which the first already holds, and fails with "port is already allocated". Either publish a range — `"8080-8082:8080"` gives each replica one host port from the range — or, better, publish no port on the API and put a reverse proxy in front.

**`container_name` prevents scaling.** A fixed container name must be unique, so a service with `container_name:` cannot have more than one replica. Let Compose generate names.

Inside the network, the service name resolves to **all** replicas. A DNS lookup of `api` returns the IP of every running replica (health status is not considered), so a proxy configured with `http://api:8080` can spread requests across them:

```yaml title="Three API replicas behind nginx"
services:
  api:
    image: checkout-api:dev
    deploy:
      replicas: 3
  proxy:
    image: nginx:1.27-alpine
    ports:
      - "8080:80"
    volumes:
      - ./nginx.conf:/etc/nginx/conf.d/default.conf:ro
    depends_on: [api]
```

How evenly traffic spreads depends on the client. nginx resolves the name when it loads its configuration and then balances across the addresses it got (round robin by default); if replicas are added later, nginx needs a reload or a `resolver` directive to see them. A Java client that caches the first DNS answer may send everything to one replica. That client behaviour is worth seeing locally before it surprises you in production.

Local scaling is a functional test, not a performance test: all replicas share one machine's CPU and memory, so three replicas are not three times faster.

## Why Compose Is Not Production Orchestration {#c14-compose-vs-prod}

**Production orchestration** means keeping an application running across a cluster of machines without human help: placing containers on healthy nodes, replacing them when a node dies, rolling out new versions without downtime, scaling on load, and managing secrets and network policies centrally. Kubernetes and Amazon Elastic Container Service (ECS) are orchestrators. Compose is a tool that starts a set of containers on **one Docker host**, and it deliberately stops there.

The gaps are concrete:

| Concern | Compose (single host) | Kubernetes / ECS |
|---|---|---|
| Machines | One Docker host | A cluster of nodes |
| Host failure | Everything is down | Pods or tasks rescheduled on other nodes |
| Unhealthy container | Marked `unhealthy`; `restart:` policies react to exits, not to health | Liveness failures restart; readiness failures remove from traffic |
| Deploying a new version | `up -d` recreates containers: brief downtime | Rolling updates with surge and readiness gates |
| Autoscaling | Manual `--scale` | Horizontal autoscaling on metrics |
| Load balancing | DNS round robin, or your own proxy | Services, ingress, cloud load balancers |
| Secrets | Files or environment variables | Secret stores, encryption, role-based access |
| Access control and audit | Whoever has the Docker socket is root on the host | Role-based access control (RBAC), audit logs, namespaces |

The single-host limit is the decisive one. However good the file is, one kernel panic or full disk takes down every service at once, and nothing moves them elsewhere. Rolling deployments are the second: production releases happen many times a day and must not drop requests, which needs an orchestrator that starts the new version, waits for readiness, shifts traffic, then stops the old one. See [[c14-k8s-rolling-updates]] and [[c14-docker-vs-kubernetes]].

That does not make Compose a toy. It is the right tool for local development, for integration tests in CI, for demos, and for small internal tools where an hour of downtime is acceptable and a single server is the honest deployment. Docker Swarm can deploy Compose files to a multi-node cluster with `docker stack deploy` ([[c14-docker-swarm]]), and tools such as Kompose translate Compose files into Kubernetes manifests as a starting point, though the result always needs review.

A healthy pattern is to let Compose mirror the production *topology* — the same images, the same service names and environment variable names — while production runs on an orchestrator. Copying the development Compose file to a production server, with its bind mounts, published database port and `.env` password, is the anti-pattern.

## How it works internally

When you run `docker compose up -d`, Compose parses and merges the YAML files, interpolates variables, and computes a project model (the same output `docker compose config` prints). It then talks to the Docker Engine API like any other client: it creates networks and volumes that do not yet exist, builds or pulls images, and creates containers with labels such as `com.docker.compose.project=shop` and `com.docker.compose.service=api`. Those labels are how Compose later finds "its" containers. It starts containers in dependency order, polling health status where a condition requires it.

On a second `up`, Compose compares each service's configuration hash with the label on the running container. Unchanged services are left alone; changed ones are recreated. That is why editing one environment variable restarts only that service.

```mermaid title="docker compose up with a health-gated dependency"
sequenceDiagram
  participant C as docker compose
  participant E as Docker Engine
  participant DB as db container
  participant API as api container
  C->>E: create network shop_backend, volume shop_db-data
  C->>E: create and start db
  loop every 5s
    E->>DB: run pg_isready
  end
  DB-->>E: exit 0, status healthy
  C->>E: create and start api
  API->>DB: JDBC connect to db:5432
```

## In real systems

Most backend teams keep a `compose.yaml` at the repository root for local dependencies and run the API itself from the IDE against them, which keeps debugging easy. Spring Boot 3.1+ can even start the Compose file automatically on application start through its `spring-boot-docker-compose` support. In CI, either a job runs `docker compose up -d --wait` (the `--wait` flag blocks until services are running or healthy) before integration tests, or the tests use Testcontainers to start dependencies programmatically; see [[c13-testcontainers]] for that trade-off.

## Common mistakes

- **`depends_on` without a health check.** The API starts before the database accepts connections. Add `healthcheck` and `condition: service_healthy`.
- **Using `localhost` between services.** Inside the API container, `localhost` is the API container itself. Use the service name, `db`.
- **Committed passwords.** Put real values in a git-ignored `.env`; commit `.env.example`.
- **Port already in use.** A local PostgreSQL already holds 5432. Publish another host port (`"5433:5432"`) or none at all.
- **Stale volume after a schema change.** Init scripts run only on an empty volume; `docker compose down -v` resets it (and deletes the data).
- **Slow bind mounts on macOS or Windows.** Docker Desktop runs containers in a virtual machine, so bind-mounted directories with many files are slower than on Linux. Prefer named volumes for database data and dependency caches.
- **Treating the dev file as a deployment.** See the section above.

## Interview perspective

**"How does the API find the database in Compose?"** Both services join a user-defined network; Docker's embedded DNS resolves the service name `db` to the container's IP. Use `db:5432`, not `localhost`, and no published port is needed for that traffic.

**"What does `depends_on` guarantee?"** Only start order. With `condition: service_healthy` and a real health check it waits for readiness at startup; it never handles later failures, so the application still needs retries.

**"Compose or Kubernetes?"** Compose for one host: development, CI, demos. Kubernetes for clusters: rescheduling, rolling updates, autoscaling, secrets and access control. A good answer names the single point of failure.

**"How would you run integration tests against Postgres in CI?"** `docker compose up -d --wait`, run tests, `docker compose down -v` — or Testcontainers. Discuss isolation between parallel jobs (unique project names) and cleanup.

## Practice

1. Write a `compose.yaml` for your own service with PostgreSQL and a named volume. Insert a row, run `down` and `up`, and confirm the row survives; then `down -v` and confirm it is gone.
2. Remove the health-check condition, add a two-second sleep before PostgreSQL's start (for example a custom command), and observe the startup race. Restore the condition.
3. Scale the API to three replicas behind nginx and log the container hostname in each response to see which replica served it.
4. Add a `migrate` service that runs Flyway and exits, and make the API depend on it with `service_completed_successfully`.

```quiz
Q: The API has `depends_on: [db]` and fails on about one start in three with "connection refused". What is the correct fix?
- [ ] Add `restart: always` to the database
- [ ] Publish the database port so the API can reach it
- [x] Add a `healthcheck` to `db` and use `depends_on` with `condition: service_healthy`
- [ ] Rename the service from `db` to `localhost`
> The short form waits only for the database container to start, not for PostgreSQL to accept connections. A health check plus `service_healthy` makes Compose wait for readiness. Publishing ports affects host access, not container-to-container traffic, and `localhost` inside the API refers to the API container.
```

```quiz
Q: `docker compose up --scale api=3` fails with "port is already allocated". The service has `ports: ["8080:8080"]`. Why?
- [ ] Compose cannot scale services that are built from a Dockerfile
- [x] Every replica tries to bind the same host port 8080, which only one can hold
- [ ] Three replicas exceed the default memory limit
- [ ] The internal network allows only one container per service name
> Replicas share one definition, so all three request host port 8080. Publish a range such as `"8080-8082:8080"` or put a proxy in front and publish nothing on the API. Inside the network, the service name resolves to all replicas.
```

```quiz
Q: Which is the strongest reason Compose is not a production orchestrator?
- [ ] YAML is less expressive than JSON
- [ ] Compose cannot run more than ten services
- [x] It manages containers on a single host, so it cannot reschedule work when that host fails or roll updates across nodes
- [ ] Compose cannot use images from private registries
> Compose's model is one Docker host. Node failure takes everything down, and there are no rolling updates, autoscaling or cluster-wide secrets. The other options are false: Compose handles many services and private registries fine.
```

## Quick revision {#quick-revision}

- `compose.yaml`: `services`, `networks`, `volumes`; `version:` key is obsolete.
- `build:` or `image:` per service; `environment`/`env_file`; `${VAR:?msg}` fails fast if unset.
- `ports: "HOST:CONTAINER"`; `127.0.0.1:` prefix limits to loopback. Not needed between services.
- Service name = DNS hostname on the project network; never use `localhost` across containers.
- Named volume survives `down`; `down -v` deletes it. Bind mount maps a host path.
- Project name prefixes resources: `shop-api-1`, `shop_backend`.
- `depends_on` short form = started only; `condition: service_healthy` + `healthcheck` = ready.
- Conditions: `service_started`, `service_healthy`, `service_completed_successfully`.
- Healthcheck: `test`, `interval`, `timeout`, `retries`, `start_period`; tool must exist in image.
- `--scale api=3` or `deploy.replicas`; fixed host port and `container_name` block scaling.
- Service DNS returns all replica IPs; client caching affects balance.
- Compose = one host: no failover, no rolling updates, no autoscaling. Use for dev, CI, demos.

## Key takeaways {#key-takeaways}

- Compose turns a page of `docker run` commands into one reviewed file and one command.
- Services find each other by name on a Compose network; published ports are only for the host.
- Start order is not readiness: pair `depends_on` with a real health check, and still write retrying clients.
- Scaling locally tests correctness with several instances, not performance.
- Compose is a single-host tool; production needs an orchestrator that survives node loss and rolls out safely.
- How the networks and DNS underneath actually work is the subject of [[c14-networking]].
