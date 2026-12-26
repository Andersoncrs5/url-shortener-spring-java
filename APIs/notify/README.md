# URL Shortener — Notification service

Sends the welcome e-mail. It has no public routes; it only listens to Kafka.

| Topic | What it does |
| ----- | ------------ |
| `notify` | Sends the e-mail asked for by the Write API |
| `users`, `roles`, `user_roles` | Keeps its own copy, in the `url_shortener_notify` database |

- **Each event sends one e-mail.** The event id is stored in `notifications`, so a repeated message is ignored.
- **Failures** are retried and then go to `notify.dlq` or `notify.<table>.dlq`, which raises an alert. Nobody reads these topics back: fix the cause and republish the message, with AKHQ for example.
- **Password hashes never arrive here**: TiCDC removes them.

```text
com.notify.notify
├── domain           models and repository interfaces
├── application      send the e-mail, replicate a change
└── infrastructure   Kafka, SMTP, templates, database, metrics
```

## Running

```bash
cd Ops/docker && ./init-env.sh && docker compose up -d --build   # e-mails show up at http://localhost:8025
cd APIs/notify && ./mvnw verify                                   # tests; needs Docker
```

| Variable | What for |
| -------- | -------- |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | TiDB |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_AUTH`, `MAIL_STARTTLS`, `MAIL_FROM` | Real mail server. The default is Mailpit, which delivers nothing outside |
| `PUBLIC_URL` | Address used in the e-mail's link |

Health and metrics are on port `8081`.
