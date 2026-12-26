# Operations

```text
Ops/
├── docker/          Compose, images, database setup, end-to-end test
├── k8s/             Kubernetes
├── observability/   Grafana, metrics, logs, traces and alerts, used by both
└── jenkins/         Jenkins image, configuration as code and pipelines
```

## Docker Compose

```bash
cd Ops/docker
./init-env.sh
docker compose --profile observability up -d --build
./smoke_test.py
```

| Profile | Adds | Memory limit, in total |
| ------- | ---- | ---------------------- |
| none | The three services, TiDB, TiCDC, Kafka, MongoDB, Dragonfly, Mailpit | about 15 GB |
| `observability` | Grafana, metrics, logs, traces, exporters | about 5 GB |
| `ci` | Jenkins and its isolated Docker | about 8 GB |
| `tools` | AKHQ, to look inside Kafka | 0.5 GB |
| `full` | Everything | about 28 GB |

These are ceilings. In use, the services plus observability take about 8 GB, so 12 GB of free memory is enough.

`init-env.sh` creates `.env` with a random password for each user and never overwrites one that exists. To change a database password, edit `.env` and run `docker compose up -d` again.

Only the APIs, Grafana and Jenkins listen on every network interface. The other ports are open to `127.0.0.1` only.

**Coming from the old compose file:** the volumes have new names and start empty, because TiCDC does not copy rows that already existed.

## Dashboards

Grafana loads them on its first start, from files. `grafana/build.py` generates the files; edit it, not the JSON.

| Dashboard | Shows |
| --------- | ----- |
| Visão geral | The three services, databases and what is wrong now |
| Negócio | Links, accounts, visits, blocked visits |
| Containers | CPU, memory, network, restarts and logs of every container |
| Máquina | CPU, memory, disk and network of the host |
| Serviço de escrita, leitura, avisos | Requests, use cases, logs and traces of each service |
| JVM | Memory, garbage collection, threads |
| TiDB, TiKV e PD · TiFlash · TiCDC · Kafka · MongoDB · Dragonfly · Jenkins | One per technology |
| Mapa de serviços e traces | Who calls whom, slow and failed traces |
| Pilha de observabilidade | Whether monitoring itself is healthy |

```bash
Ops/observability/grafana/build.py           # after editing
GRAFANA_PASSWORD=... Ops/observability/grafana/verify.py   # runs every panel's query against the running stack
```

The 14 alerts go by e-mail to `ALERT_EMAIL`, through Mailpit (`http://localhost:8025`) until you set a real server in `GF_SMTP_*`. In Grafana, the *Alerting* page lists them.

## Kubernetes

Needs a cluster with a default StorageClass, an Ingress controller and a network plugin that applies NetworkPolicy (Calico and Cilium do).

```bash
# 1. Build and push the images, then point Ops/k8s/apps/kustomization.yaml at them
docker build -f Ops/docker/app.Dockerfile --build-arg SERVICE=demo   -t registry/write-api:1 .
docker build -f Ops/docker/app.Dockerfile --build-arg SERVICE=api    -t registry/read-api:1 .
docker build -f Ops/docker/app.Dockerfile --build-arg SERVICE=notify -t registry/notify-api:1 .
docker build -t registry/kafka:1 Ops/docker/kafka

# 2. Secrets, from Ops/docker/.env
Ops/docker/init-env.sh && Ops/k8s/create-secrets.sh

# 3. Everything. --server-side is required: the dashboards are too large for the regular mode
kubectl apply -k Ops/k8s --server-side

# Grafana
kubectl -n url-shortener port-forward statefulset/grafana 3000
```

Set your own addresses in `apps/ingress.yaml` and `PUBLIC_URL` in `apps/services.yaml`.

- The write service is a StatefulSet because the pod number is the worker id of its Snowflake ids. It accepts up to 32 replicas.
- Each database runs with one node, enough for study and tests. For production use the TiDB Operator, Strimzi and a managed MongoDB, and keep the services.

## Jenkins

```bash
docker compose --profile ci up -d --build    # http://localhost:8090
```

It starts with plugins, users, roles, agents and the three pipelines (`write-api`, `read-api`, `notify-api`) in place. Everything comes from `jenkins/`; what is changed on the screen is undone at the next start.

Each pipeline runs the tests, builds the image and scans it. It publishes the image only if you define `REGISTRY` and a credential named `registry`. The pipelines read the branch in `PIPELINE_BRANCH`, `master` by default, which must contain `Ops/jenkins/Jenkinsfile`.

Builds never run on the controller, nor on the machine's Docker: they get a container inside a separate Docker (Compose) or a pod in the `url-shortener-ci` namespace (Kubernetes: `create-secrets.sh --ci`, then `kubectl apply -k Ops/k8s/ci --server-side`).

## Access control

| Where | Who | Can |
| ----- | --- | --- |
| **TiDB** | `write_api` | Only the `url_shortener` database |
| | `notify_api` | Only the `url_shortener_notify` database |
| | `grafana` | Read the few columns the business dashboard uses; no names, e-mails or hashes |
| **MongoDB** | `read_api` | Only the `url_shortener` database |
| | `monitor` | Read metrics |
| **Grafana** | `admin` | Everything; new users start as *Viewer* |
| **Jenkins** | `admin` | Everything |
| | `developer` | See, start and cancel builds |
| | `viewer` | See builds |
| | `metrics` | Read metrics |
| **Kubernetes** | `prometheus` | List nodes and pods, read their metrics |
| | `alloy` | Read pod logs |
| | `jenkins` | Create and delete pods, only in `url-shortener-ci` |
| | every other pod | No access to the Kubernetes API |
| | `url-shortener-viewer`, `url-shortener-operator` | Roles for people: read without secrets, and restart or scale |

In Kubernetes a pod reaches a database only if it has the matching label, such as `uses-tidb: "true"`.
