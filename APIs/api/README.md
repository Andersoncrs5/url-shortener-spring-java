# URL Shortener — Read API

Opens short links and answers queries. It never writes business data: its MongoDB is filled only by the changes that TiCDC reads from the write database.

```text
Write API ──► TiDB ──► TiCDC ──► Kafka ──► Read API ──► MongoDB
                                              ▲            │
                              visitor ────────┘ ◄── Dragonfly (cache)
```

## Code layout

```text
com.read.api
├── api              controllers, DTOs and error handling
├── application
│   ├── usecase      one class per use case, behind an interface
│   ├── replication  applies a change from the write database, one replicator per table
│   └── security     who may read what (`@access`)
├── domain
│   ├── model        no framework annotations
│   ├── redirect     decides whether a link opens, and where to
│   └── repository   interfaces that the infrastructure implements
└── infrastructure   MongoDB, Kafka, Dragonfly, Spring Security, metrics
```

`domain` depends on nothing, `application` depends on `domain`, and `infrastructure` implements their interfaces.

## Opening a link

`GET /{shortCode}` (also `/v1/url/r/{shortCode}`) needs no login:

1. The link and its rules come from the cache, or from MongoDB.
2. Status, expiration, access type and each active access rule are checked. A password goes in the `X-Url-Password` header.
3. The first matching redirect rule, by priority, picks the destination; without one, the link's own destination is used.
4. The answer is `302` with `Cache-Control: no-store`, so that a deleted or changed link stops working at once.

Rules by country exist in the model but have no effect: nothing resolves an IP to a country yet.

## Replication

- Each table has its own topic, with the changes of one row always in order.
- Every document keeps the version of the change that wrote it. A repeated or older change is ignored.
- A change that arrives before what it depends on is retried. What still fails goes to `<table>.dlq`, is stored in `dead_letter_events` and raises an alert.
- Changing a link, a rule or a tag clears that link from the cache.

## Access control

| Route | Who |
| ----- | --- |
| `GET /{shortCode}` | Anyone; the link's own rules decide |
| `/v1/url`, access rules, redirect rules, tags | The owner. `ADMIN` and `SUPER_ADMIN` see everyone's |
| `/v1/user`, dead letters | `ADMIN` and `SUPER_ADMIN` |

A list without permission to see everything is filtered by owner in the query itself. Roles come from the token issued by the Write API; both services share `JWT_SECRET`.

## Filters

Lists accept filters, `page`, `size` and sorting as query parameters. The full list per route is in Swagger, at `/swagger-ui.html`.

## Running

```bash
cd Ops/docker && ./init-env.sh && docker compose up -d --build   # everything
cd APIs/api && ./mvnw verify                                      # tests; needs Docker
```

| Variable | What for |
| -------- | -------- |
| `JWT_SECRET` | Same as the Write API |
| `MONGODB_URI` | MongoDB, with user and replica set |
| `SPRING_DATA_REDIS_PASSWORD` | Dragonfly |
| `FORWARD_HEADERS_STRATEGY` | `native` only behind a trusted proxy; `none` otherwise |

Health and metrics are on port `8081`, which must not be published.
