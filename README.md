# URL Shortener

A distributed URL shortening platform built with **Java and Spring Boot**, designed to explore real-world backend engineering concepts such as **CQRS, Change Data Capture (CDC), event-driven communication, polyglot persistence, distributed databases, caching, observability, and containerized infrastructure**.

![Architecture Schema](docs/schema-arch.drawio.png)

---

## About the Project

This project is more than a traditional URL shortener.

The main goal is to explore how a backend system can evolve from a simple CRUD application into a **distributed, observable, event-driven system** capable of separating workloads, asynchronously propagating data changes, and using different technologies according to each component's requirements.

The project uses a **write-oriented application**, a dedicated **read API**, and a **notification service**, connected through a CDC and event-driven pipeline.

The system combines:

* **Java 25**
* **Spring Boot**
* **CQRS**
* **Change Data Capture**
* **TiDB**
* **TiKV**
* **TiFlash**
* **TiCDC**
* **Apache Kafka**
* **MongoDB**
* **Dragonfly**
* **OpenTelemetry**
* **Grafana**
* **Prometheus / VictoriaMetrics**
* **Loki**
* **Tempo**
* **Grafana Alloy**
* **Docker Compose**
* **Kubernetes**
* **Jenkins**

The infrastructure is intentionally close to what could be found in a production-oriented distributed backend environment.

---

## Main Idea

The application follows an event-driven data flow:

```text
Client
  │
  ▼
Write Application
  │
  ▼
TiDB
  │
  ▼
TiCDC
  │
  ▼
Kafka
  │
  ├──────────────► Read API
  │                    │
  │                    ▼
  │                 MongoDB
  │                    │
  │                    ▼
  │                 Dragonfly
  │
  └──────────────► Notification Service
```

The transactional database remains responsible for the application's source data, while database changes are propagated asynchronously through **CDC**.

This allows other components to react to changes without requiring the write application to synchronously coordinate every downstream operation.

---

## Architecture

The system is based on a few important architectural ideas:

### CQRS

The project separates **write operations** from **read operations**.

The write side is optimized around transactional consistency and persistence, while the read side maintains its own representation of the data optimized for queries.

### Change Data Capture

Instead of explicitly publishing an event every time the application modifies the database, **TiCDC observes database changes** and propagates them to Kafka.

This makes the database changes themselves the source of events for downstream consumers.

### Event-Driven Architecture

Kafka acts as the communication layer between independent components.

This allows consumers to process events asynchronously and independently from the application that generated the original database change.

### Polyglot Persistence

Different storage technologies are used according to their responsibilities:

| Technology | Responsibility                         |
| ---------- | -------------------------------------- |
| TiDB       | Transactional relational database      |
| TiKV       | Distributed storage layer used by TiDB |
| TiFlash    | Analytical storage layer               |
| MongoDB    | Read-side persistence                  |
| Dragonfly  | Cache                                  |
| Kafka      | Event streaming                        |

---

# Technology Stack

## Backend

* **Java 25**
* **Spring Boot**
* **Spring Web**
* **Spring Actuator**
* **jOOQ**
* **Flyway**
* **JUnit**
* **Mockito**
* **Testcontainers**

## Databases & Storage

* **TiDB**
* **TiKV**
* **TiFlash**
* **MongoDB 7**
* **Dragonfly**

## Messaging & Streaming

* **Apache Kafka**
* **TiCDC**
* **AKHQ**
* **KMinion**
* **Kafka JMX Exporter**

## Observability

The project includes a complete observability stack based on **OpenTelemetry** and Grafana components.

* **OpenTelemetry**
* **Grafana Alloy**
* **Grafana**
* **Prometheus / VictoriaMetrics**
* **Loki**
* **Tempo**
* **cAdvisor**
* **Node Exporter**
* **MongoDB Exporter**
* **Redis Exporter**
* **Kafka JMX Exporter**
* **KMinion**

This allows the application and infrastructure to be monitored through:

* Metrics
* Logs
* Distributed traces
* Infrastructure metrics
* Kafka metrics
* Database metrics

---

# Infrastructure

The complete development environment is containerized using **Docker Compose**.

The Compose environment includes the application services as well as the infrastructure required to run the complete distributed system.

### Application services

* Write application
* Read API
* Notification service

### Database infrastructure

* TiDB
* TiKV
* TiFlash
* MongoDB Replica Set
* Dragonfly

### Event infrastructure

* Kafka
* TiCDC
* AKHQ
* Kafka exporters

### Observability infrastructure

* Grafana
* VictoriaMetrics
* Loki
* Tempo
* Grafana Alloy
* cAdvisor
* Node Exporter
* MongoDB Exporter
* Redis Exporter

---

# Observability

Observability is treated as part of the system rather than an external addition.

The applications export telemetry using **OpenTelemetry**, while Grafana Alloy is responsible for collecting and forwarding telemetry to the observability stack.

The project supports the three main observability signals:

```text
                 ┌──────────────────┐
                 │    Applications  │
                 └────────┬─────────┘
                          │
                  OpenTelemetry
                          │
                          ▼
                 ┌──────────────────┐
                 │   Grafana Alloy  │
                 └──────┬────┬──────┘
                        │    │
              ┌─────────┘    └─────────┐
              ▼                         ▼
           Tempo                       Loki
         Traces                        Logs
              │                         │
              └──────────┬──────────────┘
                         ▼
                      Grafana
                         ▲
                         │
                    Metrics
                         │
                  VictoriaMetrics
```

Every log line of the services carries the trace id, so Grafana goes from a log to its trace and back.

Grafana starts with **17 dashboards** (every container has one) and **14 alerts**, already loaded. See [`Ops/README.md`](Ops/README.md#dashboards).

---

# Distributed Database

One of the main experimental aspects of the project is the use of **TiDB** instead of a traditional single-node relational database.

The environment runs:

```text
                    TiDB
                      │
              ┌───────┴───────┐
              │               │
             PD              TiKV
                              │
                         Distributed
                           Storage
```

TiDB provides a MySQL-compatible SQL interface while using TiKV as its distributed storage layer.

TiFlash keeps a columnar copy of every table. The *business* dashboard queries TiDB directly, and its analytical queries are answered by TiFlash.

---

# Change Data Capture

The project uses **TiCDC** to capture changes occurring in TiDB.

The resulting pipeline is:

```text
TiDB
  │
  ▼
TiCDC
  │
  ▼
Kafka
  │
  ├──► Read API
  │
  └──► Notification Service
```

This allows database changes to become asynchronous events consumed by independent services.

The CDC infrastructure is automatically configured through the scripts under:

```text
Ops/docker/tidb/changefeed-setup.sh
```

A changefeed only sees changes made after it exists; it does not copy rows that were already there. That is why the changefeeds are created before the tables.
Password hashes, refresh tokens and API key hashes never leave the write database.

---

# MongoDB Read Model

The read side uses MongoDB as its persistence layer.

The environment also runs MongoDB as a **Replica Set**, providing a more realistic distributed database setup than a single standalone MongoDB instance.

```text
MongoDB Replica Set

       ┌─────────────┐
       │   Primary   │
       └──────┬──────┘
              │
              ▼
       ┌─────────────┐
       │   Secondary │
       └─────────────┘
```

The read model is populated asynchronously from the event stream.

This allows the read side to be optimized independently from the transactional database.

---

# Caching

The project uses **Dragonfly** as its cache layer.

Dragonfly provides a Redis-compatible interface while allowing the project to explore a modern high-performance in-memory data store.

The cache is also integrated into the observability stack through a Redis-compatible exporter.

---

# Testing

Testing is part of each application module.

The project uses:

* **JUnit**
* **Mockito**
* **Spring Boot Test**
* **Testcontainers**

Testcontainers allows integration tests to execute against real infrastructure instead of relying exclusively on mocks.

This is particularly useful for components that interact with:

* Databases
* Kafka
* MongoDB
* External infrastructure

---

# Containerization

The three services share one Dockerfile, `Ops/docker/app.Dockerfile`, and `Ops/docker/docker-compose.yaml` runs the complete environment.

---

# Kubernetes

`Ops/k8s` runs the same system on Kubernetes, with the same configuration files and dashboards. Pods run without root, the network is closed by default and each workload receives only its own secrets. See [`Ops/README.md`](Ops/README.md#kubernetes).

---

# Project Structure

```text
.
├── APIs/
│   ├── demo/              # Write API
│   ├── api/               # Read API
│   └── notify/            # Notification service
├── Ops/
│   ├── docker/            # Docker Compose, images, database setup, smoke test
│   ├── k8s/               # Kubernetes (kustomize)
│   ├── observability/     # Grafana, metrics, logs, traces, alerts
│   └── jenkins/           # Jenkins image, configuration as code, pipelines
├── .github/workflows/     # CI
└── docs/                  # Architecture documentation
```

---

# Running the Project

## Requirements

Make sure the following tools are installed:

* Docker
* Docker Compose
* Git

For local development of the Java applications:

* JDK 25
* Maven or the included Maven Wrapper

---

## Start the complete environment

```bash
git clone https://github.com/andersoncrs5/url-shortener-spring-java.git
cd url-shortener-spring-java/Ops/docker

./init-env.sh                                            # creates .env with random passwords
docker compose --profile observability up -d --build     # services, databases and Grafana
./smoke_test.py                                          # 30 end-to-end checks
```

Passwords are in `Ops/docker/.env`, which is not committed. Without a profile, only the services and their databases start; `--profile full` adds Jenkins and the tools.

---

# Available Services

Once the environment is running, some of the main interfaces are available at:

| Service                      | Address                 |
| ---------------------------- | ----------------------- |
| Write API                    | `http://localhost:8080` |
| Read API (opens short links) | `http://localhost:8888` |
| Grafana                      | `http://localhost:3000` |
| Mailpit (sent e-mails)       | `http://localhost:8025` |
| Jenkins                      | `http://localhost:8090` |
| AKHQ                         | `http://localhost:8082` |
| Prometheus / VictoriaMetrics | `http://localhost:9090` |

Some services are infrastructure components and are not intended to be accessed directly by end users.

---

# Monitoring

After starting the environment, Grafana can be used to inspect the system.

The monitoring stack allows observing:

* Application metrics
* JVM metrics
* Container metrics
* Kafka metrics
* MongoDB metrics
* Cache metrics
* Database metrics
* Distributed traces
* Application logs

The project therefore provides an environment where application behavior can be analyzed together with the infrastructure supporting it.

---

# What This Project Explores

The main purpose of the project is not simply shortening URLs.

It is an engineering exercise focused on understanding how different backend technologies and architectural patterns behave when combined into a distributed system.

The project explores:

* CQRS
* Event-driven architecture
* Change Data Capture
* Distributed SQL databases
* Distributed storage
* Asynchronous processing
* Kafka-based event streaming
* Polyglot persistence
* Read models
* Caching
* Database replication
* Observability
* Distributed tracing
* Metrics collection
* Centralized logging
* Containerization
* Kubernetes
* CI/CD

---

# Engineering Goals

The project was created to investigate questions such as:

* How can a transactional database become an event source?
* How can CDC be used instead of application-managed domain event publishing?
* How can read workloads be separated from write workloads?
* How can different databases be used for different responsibilities?
* How can asynchronous communication reduce coupling between services?
* How can distributed systems be observed and diagnosed?
* How can the same application environment be reproduced consistently with containers?
* How can a local development environment resemble a production-oriented distributed architecture?

The project intentionally combines these technologies to make those questions practical rather than purely theoretical.

---

# Access control

| Role | Write API and Read API |
| ---- | ---------------------- |
| `USER` | Given at registration. Manages and reads only their own URLs, rules and tags |
| `ADMIN` | Also reaches other people's data, lists users and dead letters, and manages API keys |
| `SUPER_ADMIN` | Same access as `ADMIN`; created at startup from `SUPER_ADMIN_*` |

Being logged in is never enough: every operation on a resource checks its owner or the role. Grafana, Jenkins, Kubernetes and each database have their own users and roles, listed in [`Ops/README.md`](Ops/README.md#access-control).

---

# Documentation

* [`APIs/demo/README.md`](APIs/demo/README.md): Write API
* [`APIs/api/README.md`](APIs/api/README.md): Read API
* [`APIs/notify/README.md`](APIs/notify/README.md): Notification service
* [`Ops/README.md`](Ops/README.md): Docker, Kubernetes, observability and Jenkins

---

# Status

This project is primarily an **engineering and architecture study**, continuously evolving as new technologies, patterns, and infrastructure components are evaluated.

The implementation may change as different approaches are benchmarked, replaced, or simplified.

---

# License

This project is intended for educational and experimental purposes.
