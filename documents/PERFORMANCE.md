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
| Public endpoint | 8595 | 1.7 / 3.1 / 5.4 | 8841 | 1.6 / 3.1 / 4.8 |
| Own user record (JWT) | 1951 | 7.5 / 12.6 / 17.3 | 2420 | 6.0 / 10.3 / 13.2 |
| Person list, cached (JWT) | 2209 | 6.9 / 10.7 / 12.5 | 2564 | 5.9 / 9.2 / 10.7 |
| User list (JWT) | 1929 | 7.8 / 11.8 / 13.9 | 1890 | 7.9 / 12.9 / 15.4 |
| Login (300 requests) | 186 | 83 / 111 / 120 | 125 | 125 / 136 / 146 |

No request failed. Peak memory of the application was about 500 MB, and it used up to 15 to 17 of the 20 CPU threads. No request timed out waiting for one of the 10 database connections.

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

Treat these as a starting point for your own regression budget, measured on the same machine before and after a change: no errors, p95 no more than one and a half times the earlier value, and no request type that needs more statements than above.
