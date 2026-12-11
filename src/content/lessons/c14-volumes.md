---
summary: A container's own filesystem disappears when the container is removed, so anything worth keeping — database files, uploads, caches — has to live in storage that outlives it. You will learn how Docker volumes, bind mounts and tmpfs mounts work, how the storage driver layers a container's filesystem, how to share data between containers, and how to back up, restore and clean up volumes safely.
difficulty: intermediate
minutes: 55
objectives:
  - Explain why data written inside a container is lost when the container is removed, using the image-layer and writable-layer model
  - Choose between a named volume, a bind mount and a tmpfs mount for a given workload and justify the choice
  - Share data between containers safely, including read-only mounts and the single-writer rule for databases
  - Describe how the overlay2 storage driver and copy-on-write work, and why volumes bypass them
  - Back up, restore, inspect and prune volumes without losing data by accident
---

## Introduction

Start a PostgreSQL container, create a table, insert a few rows, then remove the container and start a fresh one from the same image. The table is gone. Nothing crashed and nothing was misconfigured in the usual sense: the data was written into the container's own filesystem, and that filesystem belongs to the container. Remove the container and its files go with it.

That behaviour is deliberate. Containers are meant to be **ephemeral** — cheap to create, destroy and replace. You upgrade an application by starting a container from a new image and throwing the old one away, not by patching the old one in place. This works well for stateless code, but almost every real system also has **state**: database files, user uploads, search indexes, a local Maven cache. State has to survive the container that produced it.

Docker's answer is the **mount**: a piece of storage that lives outside the container's filesystem and is attached at a path inside it. Docker offers three kinds — **volumes**, **bind mounts** and **tmpfs mounts** — and choosing between them is a daily decision for anyone running containers locally, in CI or in production. This lesson explains each kind, how the container's own filesystem is built underneath them, how to share data between containers, and how to manage a volume's whole lifecycle from creation to backup to deletion.

## Before you start

- [[c14-containers]] — what a container is: an isolated process started from an image.
- [[c14-docker-images]] and [[c14-image-layers-cache]] — images are stacks of read-only layers; this lesson builds on that model.
- [[c14-docker-commands]] — you should be comfortable with `docker run`, `docker ps` and `docker rm`.
- [[c14-compose]] is helpful but not required; Compose examples are explained as they appear.

## The intuition

Think of a container as a hotel room. The room comes furnished from a standard template (the image). During your stay you can rearrange things and leave notes on the desk (the container's writable layer). When you check out, housekeeping resets the room to the template; your notes are thrown away.

If you want something to survive checkout, you bring your own suitcase and keep it with you. A **volume** is a suitcase the hotel stores for you in its luggage room: you ask for it by name, and any future room can be given the same suitcase. A **bind mount** is different: you tell the hotel "connect this room's wardrobe directly to my own wardrobe at home", so anything placed in it is really placed in your house. A **tmpfs mount** is a whiteboard on the wall: fast to write on, never saved anywhere, wiped when you leave.

The analogy stops working in one place: a hotel room is not shared, but the same volume can be attached to several containers at once. Whether that is safe depends on the software using it, as you will see in the section on sharing.

## The container filesystem and why it forgets

An image is a stack of **read-only layers**, one per filesystem-changing instruction in the Dockerfile. When you start a container, Docker adds one thin **writable layer** (also called the container layer) on top. The container sees a single merged filesystem: reads fall through the layers until a file is found, and every write goes to the writable layer.

```mermaid title="What a running container sees"
flowchart TB
  W["Writable container layer (deleted with the container)"]
  L3["Image layer: COPY app.jar"]
  L2["Image layer: JDK install"]
  L1["Image layer: base OS"]
  V["Volume mounted at /var/lib/postgresql/data (outside the stack)"]
  W --> L3 --> L2 --> L1
  V -.->|"mounted over a path"| W
```

Three consequences follow from this picture:

1. `docker stop` and `docker start` keep the writable layer; the data is still there after a restart. Only `docker rm` (or `docker run --rm` exiting) deletes it.
2. Upgrading means a new container, so data in the writable layer never reaches the upgraded version.
3. The writable layer is managed by the **storage driver**, which is optimised for image layering, not for heavy write traffic. Databases writing gigabytes into it are slower than they would be on a plain directory.

A mount solves all three. It is attached at a path inside the container, and everything under that path bypasses the layer stack entirely. The data lives elsewhere and stays there when the container is removed.

## The three mount types

| Type | Where the data lives | Managed by | Survives `docker rm` | Typical use |
|---|---|---|---|---|
| Named volume | Docker's storage area (`/var/lib/docker/volumes/<name>/_data` on Linux) | Docker | Yes | Database data, anything that must persist |
| Anonymous volume | Same area, random 64-hex-character name | Docker | Yes, unless removed with `docker rm -v` or `--rm` | Created by `VOLUME` in a Dockerfile |
| Bind mount | Any path you choose on the host | You | Yes (it is your directory) | Source code for live reload, config files |
| tmpfs mount | Host memory | Kernel | No — gone when the container stops | Scratch files, sensitive temporary data |

Each can be written with the short `-v` syntax or the explicit `--mount` syntax:

```bash title="The same mounts in both syntaxes"
# Named volume
docker run -v pgdata:/var/lib/postgresql/data postgres:16
docker run --mount type=volume,source=pgdata,target=/var/lib/postgresql/data postgres:16

# Bind mount (absolute host path required)
docker run -v "$(pwd)/config:/app/config:ro" my-app
docker run --mount type=bind,source="$(pwd)/config",target=/app/config,readonly my-app

# tmpfs (Linux hosts and Linux containers only)
docker run --tmpfs /app/tmp my-app
docker run --mount type=tmpfs,target=/app/tmp,tmpfs-size=64m my-app
```

With `-v`, Docker decides the type from the first field: something that looks like a path (starts with `/` or `./`) is a bind mount, anything else is a volume name. The syntaxes also differ when the source is missing: `-v` with a host path that does not exist **silently creates an empty directory** there (owned by root), while `--mount type=bind` fails with an error. That difference is the reason Docker's documentation recommends `--mount` for anything non-trivial — a typo in a path should be an error, not an empty directory.

### tmpfs mounts

A **tmpfs mount** is a filesystem in RAM. Nothing written there touches disk, and it vanishes when the container stops. It is useful for high-churn scratch files and for data you would rather never persist, such as decrypted material that only needs to exist while the process runs. It counts against the container's memory, so give it a size limit. It exists only for Linux containers; it cannot be shared between containers.

## Named Volumes vs Bind Mounts {#c14-named-vs-bind}

The two persistent mount types look alike on the command line — `-v something:/path` — but they come from different ideas. A **named volume** is storage Docker creates and owns; you refer to it by a name, and Docker decides where on the host it lives. A **bind mount** maps a specific host directory or file, which you own and choose, into the container. Picking the wrong one is behind many "works on my machine" and "permission denied" problems.

### Named volumes

```bash title="Postgres data that survives the container"
docker volume create pgdata
docker run -d --name db \
  -e POSTGRES_PASSWORD=devonly \
  -v pgdata:/var/lib/postgresql/data \
  postgres:16

docker rm -f db                      # container gone
docker run -d --name db2 \
  -e POSTGRES_PASSWORD=devonly \
  -v pgdata:/var/lib/postgresql/data \
  postgres:16                        # same tables, same rows
```

`docker volume create` is optional: `docker run -v pgdata:...` creates the volume if it does not exist. The second container starts against a data directory that is already initialised, so Postgres skips its first-run setup (including `POSTGRES_PASSWORD`, which only matters on first initialisation — a frequent surprise when someone changes the password variable and nothing happens).

Named volumes have properties bind mounts lack:

- **Pre-population.** When an *empty* volume is mounted over a directory that has content in the image, Docker copies that content into the volume first. Mount an empty volume at `/usr/share/nginx/html` and it starts with nginx's default page. (Disable with the `volume-nocopy` option of `--mount`.) Bind mounts never do this.
- **Portability.** The command does not mention any host path, so it works unchanged on Linux, macOS and Windows, and in CI.
- **Docker-managed ownership.** Because Docker created the directory and pre-populated it from the image, files usually already have the ownership the image expects.
- **Performance on Docker Desktop.** On macOS and Windows, containers run inside a Linux virtual machine. A named volume lives inside that VM's filesystem, so it runs at native speed. A bind mount has to cross the file-sharing layer between your OS and the VM, which is noticeably slower for workloads touching many small files (such as `node_modules` or a database).
- **Volume drivers.** A volume can be backed by a plugin (NFS, cloud block storage) instead of local disk, without the container knowing.

### Bind mounts

```bash title="Live-editing source code"
docker run --rm -it \
  --mount type=bind,source="$(pwd)/src",target=/app/src \
  -p 8080:8080 my-dev-image
```

Edit a file in your editor and the change is visible inside the container immediately, because it is the same file. That is the main reason to use a bind mount: **the host needs to see or edit the data directly** — source code during development, a config file you maintain by hand, a directory where the container writes reports you want to open.

Bind mounts come with sharp edges:

- **They hide what was there.** Mounting over `/app` replaces the image's `/app` with your host directory for the life of the container. If the host directory is empty (or was just auto-created by a typo in `-v`), the application disappears and the container fails with "file not found".
- **Ownership is numeric.** Linux checks permissions by user ID (UID) and group ID (GID), not names. If the container runs as UID 1000 and the host directory belongs to UID 501, writes fail with `Permission denied`. Fixes: run the container with `--user "$(id -u):$(id -g)"`, change the host directory's ownership, or use a named volume instead.
- **They tie you to a host layout.** A Compose file full of `/Users/alice/...` paths works on exactly one laptop.
- **They expose the host.** A container with a writable bind mount of a sensitive host path can change it; mounting `/` or the Docker socket gives the container effectively full control of the host. Use `:ro` (read-only) whenever the container only needs to read.
- On SELinux hosts (Fedora, RHEL) a bind-mounted directory may need relabelling with the `:z` (shared) or `:Z` (private) suffix before the container can read it.

### Choosing

| Question | Named volume | Bind mount |
|---|---|---|
| Must the host edit the files directly? | No | Yes |
| Must it work the same on every machine? | Yes | Only with relative paths and care |
| Database or other heavy I/O on Docker Desktop? | Preferred | Slow |
| Should the image's default content appear in it? | Yes (if empty) | No, host content wins |
| Who manages the location? | Docker | You |

The common pattern in a development Compose file uses both: a bind mount for code, a named volume for the database.

```yaml title="compose.yaml"
services:
  api:
    build: .
    volumes:
      - ./src:/app/src            # bind mount: edit and reload
  db:
    image: postgres:16
    environment:
      POSTGRES_PASSWORD: devonly
    volumes:
      - pgdata:/var/lib/postgresql/data   # named volume: persists

volumes:
  pgdata:                         # declared here so Compose creates and owns it
```

Compose prefixes the volume with the project name, so on disk it appears as something like `myproject_pgdata`. That is why `docker volume ls` shows a name you did not type.

> [!MISTAKE] Bind-mounting over dependencies
> A Node or Java dev setup that bind-mounts the whole project at `/app` also hides the `node_modules` or build output the image installed. A common fix is a second, more specific mount for that directory (`- /app/node_modules`, an anonymous volume) so the image's copy shows through. More specific mount paths win over the broader one.

## Sharing Data Between Containers {#c14-sharing-volume-data}

Sharing data between containers means attaching the same storage to more than one container so they can read or write the same files. A volume is not bound to the container that created it, so this needs no special feature: mount the same volume (or bind mount the same host directory) into each container.

```bash title="An app writes uploads; a worker processes them"
docker volume create uploads
docker run -d --name api    -v uploads:/data/uploads    my-api
docker run -d --name worker -v uploads:/data/uploads:ro my-worker
```

Both containers see the same directory. The `:ro` suffix makes the worker's view read-only: a bug in the worker cannot delete an upload. **Mount read-only wherever a container only consumes data** — it turns a class of bugs into an immediate, visible error.

`--volumes-from` copies every mount of another container, with the same paths:

```bash
docker run --rm --volumes-from api alpine ls /data/uploads
```

It is handy for one-off tools (backups, debugging) but hides which data is shared, so in long-lived services prefer naming the volumes explicitly.

### What Docker does not do for you

Docker provides shared storage, not coordination. Two processes writing the same file at once can interleave their writes and corrupt it; Docker does no locking. Whether sharing is safe depends on the software:

- **Write-once files** (uploads named by a unique ID, then only read) are safe to share. A common protocol: write to a temporary name, then rename into place, because a rename within one filesystem is atomic and the reader never sees a half-written file.
- **Logs** appended by one writer and read by a sidecar are usually fine.
- **Database data directories must have exactly one database process.** PostgreSQL, MySQL and similar engines assume they own their files; two servers on the same data directory will corrupt it. Postgres keeps a lock file in its data directory, but its stale-process check is not designed for servers in separate containers, so never rely on it. To share a database, share the database *server* over the network, not its files.

> [!WARNING] Shared volumes do not cross hosts
> A local volume lives on one machine's disk. Containers on another Docker host — another node in a cluster, another CI runner — cannot see it. Multi-host sharing needs storage designed for it: a network filesystem (NFS) through a volume driver, object storage such as S3, or, in Kubernetes, a PersistentVolume with an appropriate access mode ([[c14-kubernetes]]).

### Sharing through Compose

```yaml title="compose.yaml"
services:
  app:
    image: my-app
    volumes:
      - reports:/app/reports
  nginx:
    image: nginx:1.27
    volumes:
      - reports:/usr/share/nginx/html/reports:ro
volumes:
  reports:
```

The app writes HTML reports; nginx serves them read-only. Neither knows about the other, and replacing either container leaves the reports in place. For data that only needs to move between containers over the network — requests, messages — use [[c14-networking]] instead; a volume is the right tool when the data is genuinely files.

## Storage Drivers & Data Persistence {#c14-docker-storage-driver}

A **storage driver** is the part of Docker that builds a container's root filesystem out of image layers plus the writable layer. It decides how layers are stored on disk and what happens when a container modifies a file that came from the image. Understanding it explains both why the writable layer is not the place for data and why volumes behave differently.

### overlay2 and the union filesystem

On current Linux distributions the default driver is **overlay2**, built on the kernel's OverlayFS. OverlayFS takes several directories and presents them as one:

- `lowerdir` — the image layers, read-only, stacked.
- `upperdir` — the container's writable layer.
- `merged` — the combined view the container sees as `/`.

You can see these paths for a running container:

```bash
docker inspect --format '{{json .GraphDriver.Data}}' db
```

The output is a JSON object with `LowerDir`, `UpperDir`, `MergedDir` and `WorkDir` entries pointing under `/var/lib/docker/overlay2/` (inside the Docker Desktop VM on macOS and Windows). Because image layers are shared read-only, ten containers from the same image use the image's disk space once, plus ten small upper directories.

### Copy-on-write

**Copy-on-write** (CoW) is the rule for modifying a file that lives in a lower layer: the first time a container opens such a file for writing, OverlayFS copies the *whole file* up into the upper directory, and the write happens on that copy. Every later read and write uses the copy. Deleting a lower-layer file creates a **whiteout** marker in the upper layer that hides it; the original still exists in the image.

```mermaid title="First write to an image file under overlay2"
sequenceDiagram
  participant P as Process in container
  participant O as OverlayFS
  participant U as Upper (writable)
  participant L as Lower (image)
  P->>O: open /etc/app.conf for write
  O->>L: file found in lower layer
  O->>U: copy whole file up
  O-->>P: handle to upper copy
  P->>O: write bytes
  O->>U: write to copy
```

This is cheap for a small config file and expensive for a large one: modifying one byte of a 2 GB file copies 2 GB first. It also explains a puzzle beginners hit: deleting a large file in a later Dockerfile layer does not make the image smaller, because the earlier layer still contains it.

Other drivers exist — `btrfs` and `zfs` (using those filesystems' snapshots), `fuse-overlayfs` (rootless Docker on older kernels), `vfs` (no CoW, full copies, for testing) — and newer Docker Engine releases can use containerd's image store and snapshotters instead of the classic graph drivers. The principle is the same in all of them: layers plus a disposable writable layer.

### Why volumes bypass all of this

A volume or bind mount is mounted *on top of* the merged filesystem at its target path. Reads and writes under that path go straight to an ordinary host directory (or tmpfs, or a driver-provided filesystem). There is no copy-up, no layer lookup and no whiteout. That gives volumes three properties the writable layer lacks:

| Property | Writable layer | Volume |
|---|---|---|
| Lifetime | Deleted with the container | Independent of any container |
| Write path | Through the storage driver, with copy-up | Direct to the host filesystem |
| Visible outside | Only via the container | `docker volume inspect` shows a normal directory |
| Included in `docker commit` | Yes | No |

The last row matters: `docker commit` snapshots the writable layer into a new image, but mounted volumes are not part of it. Persisted data never leaks into images that way, and you cannot "save" a database by committing its container.

> [!NOTE] The `VOLUME` instruction
> Many official database images contain `VOLUME /var/lib/postgresql/data` (or similar). It tells Docker that this path holds data: if you start the container without mounting anything there, Docker creates an **anonymous volume** for it automatically, so writes still bypass the storage driver. It does not give you persistence across `docker run` — a new container gets a new anonymous volume — and those anonymous volumes accumulate on disk until pruned.

### Persistence in production

On a single host, a named volume is persistent but no more durable than that host's disk: if the disk fails or the VM is replaced, the data is gone. That is why production databases usually run as managed services (Amazon RDS, Cloud SQL) or on orchestrator-managed persistent storage with replication and snapshots, and application containers stay stateless. Local volumes remain the right tool for development, CI, single-server deployments, and caches that can be rebuilt.

## Backup & Volume Lifecycle {#c14-volume-backup}

A volume's **lifecycle** is everything that happens to it from creation to deletion: created (explicitly or implicitly), attached to containers, detached when they are removed, possibly reused, backed up, and eventually deleted. Because volumes deliberately outlive containers, Docker never deletes a named volume unless you ask, which protects data and also lets unused volumes pile up. Managing that lifecycle — and having a backup before any destructive step — is part of running anything stateful.

### Inspecting volumes

```bash
docker volume ls
```

```output
DRIVER    VOLUME NAME
local     myproject_pgdata
local     pgdata
```

`docker volume inspect pgdata` shows the driver, labels, creation time and `Mountpoint` (the host directory). `docker system df -v` lists each volume's size and how many containers reference it — the starting point when a CI runner's disk fills up.

### What deletes a volume, and what does not

| Command | Named volumes | Anonymous volumes |
|---|---|---|
| `docker stop`, `docker rm` | Kept | Kept |
| `docker rm -v <container>` | Kept | Removed |
| `docker run --rm ...` (on exit) | Kept | Removed |
| `docker compose down` | Kept | Kept |
| `docker compose down -v` | **Removed** (those declared in the Compose file) | Removed |
| `docker volume rm <name>` | Removed (fails if a container still uses it) | Removed |
| `docker volume prune` | Kept on Docker Engine 23+; add `--all` to include them | Removed if unused |

Two rows cause most accidental data loss. `docker compose down -v` is often typed to "reset everything" and silently deletes the development database. And on Docker Engine versions before 23.0, `docker volume prune` removed *all* unused volumes, named ones included; scripts written for one version behave differently on the other. Check `docker version` before running prune in automation.

### Backing up a volume

Docker has no built-in backup command, but a volume is a directory, so a throwaway container can archive it. The standard pattern mounts the volume and a host directory, then runs `tar`:

```bash title="Back up and restore a volume"
# Back up: volume -> ./backup/pgdata.tar.gz
docker run --rm \
  -v pgdata:/source:ro \
  -v "$(pwd)/backup:/backup" \
  alpine tar czf /backup/pgdata.tar.gz -C /source .

# Restore into a new, empty volume
docker volume create pgdata_restored
docker run --rm \
  -v pgdata_restored:/target \
  -v "$(pwd)/backup:/backup:ro" \
  alpine tar xzf /backup/pgdata.tar.gz -C /target
```

Read it step by step. The first container mounts the volume read-only at `/source` (so the backup cannot damage it) and a host directory at `/backup`. `-C /source .` archives the *contents* of the volume, not a `source/` folder, so the archive restores cleanly into any path. `--rm` deletes the helper container afterwards. The restore reverses the direction into a fresh volume; restoring into a new volume rather than over the old one means a bad archive cannot destroy the original.

`tar` in Alpine preserves numeric ownership and permissions when extracting as root, which matters for database files owned by the database's UID.

> [!IMPORTANT] File copies of a live database are not reliable backups
> Copying a database's data directory while the server is writing can capture files at different moments, giving a backup that will not start or is silently inconsistent. Either stop the database container first (`docker stop db`, back up, `docker start db`) or, better, use the database's own logical backup tool, which produces a consistent snapshot while it runs:
>
> ```bash
> docker exec db pg_dump -U postgres -Fc appdb > appdb.dump
> ```
>
> Restore with `pg_restore`. A logical dump is also portable across Postgres major versions, which a raw data directory is not.

### A backup is only real once restored

Test restores on a schedule: restore into a new volume, start a database container on it, and run a query that proves the data is there. An untested backup is a hope.

### Cleaning up

Volumes left behind by old containers and CI jobs consume disk until removed. A safe routine:

1. `docker system df -v` to see what is large and what is unused.
2. Remove volumes you recognise by name with `docker volume rm`.
3. Use `docker volume prune` for anonymous leftovers; add `--all` only on machines where no named volume holds anything you need (an ephemeral CI runner, for example).
4. Use labels (`docker volume create --label project=shop pgdata`) and `docker volume prune --filter label=...` to clean up one project without touching others.

## Worked example: a database that survives an upgrade

This example upgrades a Postgres container from one patch image to another while keeping the data, then shows the backup and restore path. It uses only commands covered above; outputs are described rather than reproduced, because they include generated IDs and timestamps.

```bash title="Upgrade with a named volume"
docker volume create shopdata

docker run -d --name shopdb \
  -e POSTGRES_PASSWORD=devonly \
  -v shopdata:/var/lib/postgresql/data \
  postgres:16.3

docker exec shopdb psql -U postgres -c \
  "CREATE TABLE item(id int primary key, name text); INSERT INTO item VALUES (1,'pen');"

# Safety net before changing anything
docker exec shopdb pg_dump -U postgres -Fc postgres > before-upgrade.dump

# Replace the container, keep the volume
docker rm -f shopdb
docker run -d --name shopdb \
  -e POSTGRES_PASSWORD=devonly \
  -v shopdata:/var/lib/postgresql/data \
  postgres:16.4

docker exec shopdb psql -U postgres -c "SELECT * FROM item;"
```

The final query returns the row `1 | pen`, because the new container mounted the same data directory. This works for minor (patch) upgrades within PostgreSQL 16, which share an on-disk format. A *major* upgrade (16 to 17) cannot simply reuse the directory — the new server refuses to start on an older format — so you restore the `pg_dump` file into a fresh volume instead, or run `pg_upgrade`. The dump taken before the change is what makes either path safe.

Edge cases to notice: if the second `docker run` had a typo in the volume name (`shopdta`), Docker would create a new empty volume and Postgres would initialise a blank database without any error — the classic "where did my data go?" moment. Listing volumes after the run reveals the stray one.

## In real systems

- **Local development.** Compose files declare named volumes for Postgres, Redis and Kafka data so developers can restart the stack without reseeding, and bind mounts for source code. A `make reset-db` target runs `docker compose down -v` deliberately, so it is never typed by accident.
- **Continuous Integration (CI).** Test containers start with no volume or a tmpfs (`--tmpfs /var/lib/postgresql/data`) because data should *not* persist between runs, and RAM-backed storage makes database-heavy tests faster. Tools such as Testcontainers ([[c13-testcontainers]]) create and remove these containers per test run. Long-lived self-hosted runners run scheduled prune jobs.
- **Single-server deployments.** Small products run a database in a container on one VM with a named volume, nightly `pg_dump` to object storage, and a monthly restore test.
- **Clusters.** Orchestrators replace Docker volumes with their own abstractions: Kubernetes PersistentVolumes and PersistentVolumeClaims, AWS ECS with EFS or EBS volumes. The ideas — storage outlives the workload, access modes decide who can write — carry over directly.

## Trade-offs and alternatives

Volumes make state possible in containers, but every container with state is harder to move, scale and replace. Before reaching for a volume, ask whether the state can live somewhere designed for it:

| Option | Strengths | Costs |
|---|---|---|
| Local named volume | Simple, fast, no host paths | Tied to one host; backups are your job |
| Bind mount | Host can read and edit; good for dev | Host-path coupling, permission mismatches, slow on Docker Desktop |
| tmpfs | Fastest; never persists | Uses memory; gone on stop; Linux only |
| Volume driver (NFS, cloud disk) | Survives host loss, can move between hosts | Network latency, driver operations |
| Managed database / object storage | Replication, backups, upgrades handled | Cost, less local control |

Stateless containers plus managed state services is the usual production shape; local volumes are a development and small-deployment tool. Logs are a special case: write them to standard output and let the platform collect them, rather than to a volume.

## Common mistakes

- **No volume for the database.** Data lives in the writable layer and vanishes on `docker rm`. Fix: always mount a named volume at the image's data path (check the image documentation for the exact path; for `postgres` it is `/var/lib/postgresql/data`).
- **A typo creates a new volume.** `-v pgdat:/...` silently creates an empty volume. Fix: create volumes explicitly and use `--mount`, or check `docker volume ls` after starting.
- **Bind mount hides the app.** Mounting an empty host directory over `/app` removes the application from view. Fix: mount only the subdirectory you need, or use a named volume, which gets pre-populated.
- **UID mismatch.** `Permission denied` on a bind mount because host and container users have different numeric IDs. Fix: `--user`, matching ownership, or a named volume.
- **Believing `docker rm -v` deletes named volumes.** It removes only anonymous ones. The commands that do delete named volumes are `docker volume rm`, `docker compose down -v` and `docker volume prune --all` (or plain prune before Engine 23).
- **Two database servers on one data directory.** Corrupts data. Fix: one server per data directory, share it over the network.
- **Copying a live database's files as a backup.** Inconsistent snapshot. Fix: stop the container or use `pg_dump`.

## Interview perspective

**"How would you persist a Postgres database running in Docker?"** Mount a named volume at the data directory; explain that the writable layer is deleted with the container. A strong answer adds the production caveat — a local volume is as durable as one disk, so production uses a managed database or replicated storage, plus tested backups.

**"Named volume or bind mount?"** Frame it by who owns the data: Docker (portable, pre-populated, fast on Desktop) versus the host (editable, but path- and permission-coupled). Give the dev pattern: bind for code, volume for the database.

**Follow-ups to expect:** what copy-on-write is and why large-file writes in the container layer are slow; what the `VOLUME` instruction does; why two containers cannot share a Postgres data directory; how volumes map to Kubernetes PersistentVolumeClaims; how you back up a volume and why `pg_dump` beats file copies for a running database.

## Practice

1. Run Redis with no volume, `SET` a key, remove and recreate the container, and confirm the key is gone. Repeat with a named volume and `--save 60 1`, and explain the difference.
2. Mount an empty named volume at `/usr/share/nginx/html` in an `nginx` container, then do the same with an empty bind-mounted directory. Explain why one serves the default page and the other returns 403.
3. Write a script that backs up a named volume to a dated `.tar.gz`, restores it into a new volume, and verifies the restored files match (`diff -r` in a helper container).
4. Create two containers sharing a volume, one with `:ro`. Show that the read-only one cannot write, and describe a real scenario where that would prevent an incident.

```quiz
Q: A team runs `docker volume prune` on a Docker Engine 25 host to free disk. Which volumes are removed by default?
- [ ] Every volume not attached to a running container, named or anonymous
- [x] Unused anonymous volumes only; named volumes need `--all`
- [ ] Only volumes created by Docker Compose
- [ ] Nothing, because prune only removes images
> Since Docker Engine 23.0, `docker volume prune` removes unused anonymous volumes and leaves named ones unless `--all` is passed. The first option describes the behaviour of older engines, which is exactly why scripts should not assume one version.
```

```quiz
Q: Why does a write-heavy database run faster on a volume than in the container's writable layer?
- [ ] Volumes are always stored in memory
- [ ] The writable layer is compressed
- [x] Volume I/O goes directly to a host directory, bypassing the storage driver's layer lookup and copy-up
- [ ] Docker throttles writes to the container layer
> A volume is mounted over the merged overlay filesystem, so writes under it never pass through OverlayFS. Volumes are ordinary disk directories, not memory — that is tmpfs.
```

```quiz
Q: An `api` and a `worker` container must both see uploaded files; only the API writes them. What is the best setup?
- [ ] Run both containers with `--volumes-from` each other
- [ ] Give each its own named volume and sync them with cron
- [x] Mount one named volume in both, read-only in the worker
- [ ] Store uploads in the API's writable layer and read them via `docker cp`
> One volume shared by both gives a single copy of the data; `:ro` in the worker means a worker bug cannot alter or delete uploads. Separate volumes would need synchronisation and could diverge.
```

## Quick revision {#quick-revision}

- Image = read-only layers; container adds one **writable layer**, deleted on `docker rm` (kept across stop/start).
- **Named volume**: Docker-managed, referenced by name, survives containers, pre-populated from image content if empty, fast on Docker Desktop.
- **Bind mount**: a host path you choose; host can edit; hides image content at that path; UID/GID permission mismatches; `-v` auto-creates a missing host dir, `--mount` errors.
- **tmpfs**: RAM only, gone on stop, Linux only.
- `:ro` for consumers; share files freely, but **one database server per data directory**.
- **overlay2** = lowerdir (image) + upperdir (container) → merged; **copy-on-write** copies the whole file on first write; volumes bypass it.
- `VOLUME` in a Dockerfile → anonymous volume if nothing is mounted.
- Deletes named volumes: `docker volume rm`, `docker compose down -v`, `docker volume prune --all` (plain prune on Engine < 23). `docker rm -v` and `--rm` remove only anonymous volumes.
- Backup: helper container + `tar` with the volume mounted `:ro`; for a live database use `pg_dump`; test restores.
- Production state: managed services or replicated orchestrator storage.

## Key takeaways {#key-takeaways}

- Containers are disposable; anything that must survive them belongs in a mount, not the writable layer.
- Use named volumes for data Docker should own, bind mounts when the host must see or edit the files, and tmpfs for data that must never touch disk.
- Volumes bypass the storage driver's copy-on-write layers, which makes them both persistent and faster for heavy writes.
- Sharing a volume shares files, not coordination: read-only mounts for consumers, one writer for databases.
- Know exactly which commands delete named volumes, back up before running them, and prove backups by restoring them.
