## Performance

A baseline to compare against after a change, not a promise about your hardware or your data.

### Measure it yourself

Start the application, raise the rate limit of the account used, and run the script, which needs only Java:

```shell
# with the other variables of docker-compose.yml set, see the README
cat > bench.yml <<'YAML'
services:
  app:
    environment:
      SBAT_RATELIMIT_PROFESSIONAL: "1000000"
YAML
docker compose -f docker-compose.yml -f bench.yml up -d --build
java scripts/Benchmark.java http://localhost:8080 admin "$ADMIN_PASSWORD" 3000 16
docker stats --no-stream
```

### Baseline

Measured on 1.4.0 development code with an Intel i7-12700H (20 threads), 31 GB, Docker 27.3, the production Compose files (application limited to 768 MB), 3000 requests per row at 16 at a time, after a warm up. The load generator ran on the same machine, and the database holds only the sample data.

| Request | MySQL 8.4: req/s | p50 / p95 / p99 ms | PostgreSQL 17: req/s | p50 / p95 / p99 ms |
|---|---|---|---|---|
| Public endpoint | 7730 | 1.8 / 4.0 / 5.5 | 8176 | 1.7 / 3.6 / 5.6 |
| Own user record (JWT) | 1635 | 9.0 / 15.2 / 20.0 | 1987 | 7.3 / 12.7 / 16.5 |
| Person list, cached (JWT) | 2065 | 7.3 / 11.2 / 13.0 | 2332 | 6.4 / 10.4 / 12.1 |
| User list (JWT) | 1719 | 8.7 / 13.4 / 17.1 | 2354 | 6.2 / 10.6 / 14.3 |
| Login (300 requests) | 184 | 85 / 96 / 106 | 163 | 83 / 196 / 321 |

No request failed. Peak memory of the application was about 480 MB, and it used up to 12 to 16 of the 20 CPU threads. No request timed out waiting for one of the 10 database connections.

Read these as an order of magnitude. The machine was also running a desktop, and repeated runs of the same build differed a lot: on MySQL the own user record came out between 1185 and 1831 requests per second, with a p95 between 13 and 21 ms.

Login is slow on purpose: checking a password costs CPU, which is what makes guessing expensive.

### Database statements per request

| Request | Statements |
|---|---|
| Login | 4 |
| Refresh a token | 6 |
| Own user record | 6 |
| Person list, not cached / cached | 5 / 3 |
| User list | 6, however many users are on the page |

Every authenticated request reads the user with their roles and permissions. That costs a few statements, and in return a deleted or disabled account and a changed role take effect at once.

### When to worry

Treat these as a starting point for your own regression budget: no errors, p95 no more than one and a half times the earlier value, and no request type that needs more statements than above. Single runs vary too much to show a change in speed, so run the old and the new build in turn, at least three times each, on the same machine, and compare those.
