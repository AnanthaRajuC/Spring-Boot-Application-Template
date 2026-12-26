## Deployment

The application is a single executable jar (or container image) configured entirely through environment variables, so it runs on any platform that can run Java 21 or containers.

* [Before going live](#before-going-live)
* [Database encryption](#database-encryption)
* [Signing keys and secrets](#signing-keys-and-secrets)
* [Containers](#containers)
* [Plain JVM](#plain-jvm)
* [Running more than one instance](#running-more-than-one-instance)
* [Backup and restore](#backup-and-restore)
* [Operating it](#operating-it)
* [Upgrading](#upgrading)
* [Dependencies and images](#dependencies-and-images)

### Before going live

Use the **`production`** profile (`SPRING_PROFILES_ACTIVE=production`) with a MySQL database, or `production,postgres` with a PostgreSQL database. The test and dev profiles have demo accounts with public passwords, and `compose.local*.yml` is for trying the application on your own machine only. The Docker image uses `production` when no profile is set, but the jar started with `java -jar` uses `test`, so always set the profile there.

| Check | Setting | Without it |
|-------|---------|------------|
| [ ] Signing key store | `JWT_KEY_STORE`, `JWT_KEY_STORE_PASSWORD`, `JWT_KEY_ALIAS` | The application **does not start** |
| [ ] Remember-me key | `REMEMBER_ME_KEY` | The application **does not start** |
| [ ] Encrypted, verified database connection | `DB_SSL_MODE`, see [below](#database-encryption) | The application **does not start** if the certificate cannot be verified |
| [ ] Administrator, on the first start | `ADMIN_PASSWORD` (12 characters or more), `ADMIN_USERNAME`, `ADMIN_EMAIL` | Nobody can administer the application |
| [ ] Mail server | `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | Sign-ups cannot be verified, passwords cannot be reset |
| [ ] Public address | `BASE_URL` | The links in e-mails point at `localhost` |
| [ ] HTTPS, usually at a reverse proxy | `FORWARD_HEADERS_STRATEGY=web-server` behind a proxy | All visitors seem to have the proxy's address: a few failed logins block everyone |
| [ ] Web front ends on other addresses | `CORS_ALLOWED_ORIGINS` | Their browsers cannot call the API |

`web-server` (called `native` before, which still works) accepts the forwarded address only from a proxy on a private network. Avoid `framework`: it takes the first entry of `X-Forwarded-For`, which the client chooses unless the proxy overwrites the header, and every login and mail limit could then be dodged.

Also:

*	The seeded demo users are disabled automatically; leave `sbat.security.demo-users-enabled` unset. Delete the sample `example_*` data if you don't need it.
*	API documentation (Swagger UI and `/v3/api-docs`) is switched off in the production profile.
*	Only `health` and `info` are public actuator endpoints. The others, including `/actuator/prometheus`, require a user with the ADMIN role (HTTP Basic or a bearer token).

### Database encryption

The production profile connects with TLS and checks that the server's certificate is trusted and was issued for `DB_HOST`. `DB_SSL_MODE` changes that:

| | Encrypted and verified | Encrypted, not verified | Not encrypted |
|---|---|---|---|
| MySQL | `VERIFY_IDENTITY` (production default), `VERIFY_CA` | `REQUIRED` | `DISABLED` |
| PostgreSQL | `verify-full` (production default), `verify-ca` | `require` | `disable` |

MySQL without TLS (`DISABLED`) also needs `DB_ALLOW_PUBLIC_KEY_RETRIEVAL=true`, so that the driver can send the password.

Use an unverified mode only where nobody can get between the application and the database. The Compose files do: their database is reachable only inside the Compose network and has no certificate from a known authority.

A database service with a certificate from a public authority needs nothing else. With a private authority, which many managed databases use, tell the driver where its certificate is by giving the whole URL in `SPRING_DATASOURCE_URL`:

```shell
# MySQL: import the authority's certificate into a trust store first
keytool -importcert -noprompt -alias db-ca -file ca.pem -storetype PKCS12 -keystore truststore.p12 -storepass changeit
SPRING_DATASOURCE_URL='jdbc:mysql://db.example.com:3306/sbat?sslMode=VERIFY_IDENTITY&trustCertificateKeyStoreUrl=file:/etc/sbat/truststore.p12&trustCertificateKeyStoreType=PKCS12&trustCertificateKeyStorePassword=changeit'

# PostgreSQL: point at the authority's certificate
SPRING_DATASOURCE_URL='jdbc:postgresql://db.example.com:5432/sbat?sslmode=verify-full&sslrootcert=/etc/sbat/ca.pem'
```

In a Compose file, add `SPRING_DATASOURCE_URL` to the `environment` of the app and mount the certificate.

### Signing keys and secrets

Create the key store once, outside the repository (`secrets/` is git-ignored):

```shell
mkdir -p secrets
keytool -genkeypair -alias sbat -keyalg RSA -keysize 2048 -validity 3650 \
        -storetype PKCS12 -keystore secrets/jwt.p12 -dname "CN=sbat"
openssl rand -base64 32   # a value for REMEMBER_ME_KEY
```

*	**Storage:** keep the key store and the passwords in your platform's secret store, not in the image or the repository. The container user (id 10001) must be able to read the mounted file.
*	**Backup:** keep a copy with your other secrets. Losing it is not a disaster, but see rotation.
*	**Rotation:** replace the key store and restart. Access tokens signed with the old key are refused; clients get new ones with their refresh token, which is not signed. Do this at once if the key may have leaked. A new `REMEMBER_ME_KEY` signs out everyone who relied on "remember me".
*	Every instance needs the same key store and remember-me key.
*	Use a different key store in every environment and application. Tokens of another issuer (`sbat.security.jwt.issuer`, the application name by default) are refused, but copies that keep the name share the issuer.

### Containers

Build the image from the [Dockerfile](../Dockerfile) (or with `./mvnw spring-boot:build-image`), push it to a registry and pass the variables above. [DOCKER.md](DOCKER.md) shows a complete setup with Docker Compose.

The image runs as an unprivileged user, has a health check and logs to the console. It only needs to write to `/tmp`, so it can run as the Compose files run it: read only, with no capabilities and no new privileges. To log to a file too, mount a writable directory and set `LOGGING_FILE_NAME`.

Health probes:

*	Liveness: `GET /actuator/health/liveness`
*	Readiness: `GET /actuator/health/readiness`

### Plain JVM

```shell
./mvnw package -DskipTests
SPRING_PROFILES_ACTIVE=production DB_HOST=... DB_PASSWORD=... JWT_KEY_STORE=file:/etc/sbat/jwt.p12 ... \
  java -jar target/spring-boot-application-template-latest.jar
```

The HTTP port can be changed with the `PORT` environment variable (default `8080`), which also suits platforms such as Heroku that assign the port at runtime.

### Running more than one instance

The application runs as a single instance as it is. The following live in the memory of each instance, so with several of them:

| What | Effect | What to do |
|------|--------|------------|
| Web UI sessions | A user has to reach the same instance again, and "one session per user" holds per instance | Sticky sessions, or [Spring Session](https://spring.io/projects/spring-session) |
| Login throttling | Each instance counts failures itself, and a restart clears them | Also limit login requests at the load balancer |
| One account per e-mail address | Sign-ups for one address are taken one at a time within an instance only | A unique index on `user.email`, once you are sure there are no duplicates |
| API and mail request limits | The limits apply per instance | Keep the buckets in a shared store (Bucket4j supports several) or limit at the gateway |
| Cache of person pages | A change made through one instance shows up on the others after at most 10 minutes | A shared cache such as Redis, or no cache |

Tokens, users and everything else in the database are shared, and refresh and reset tokens work once across all instances.

### Backup and restore

The database holds all data. With the Compose files:

```shell
# MySQL
docker compose exec -T db sh -c 'exec mysqldump --no-tablespaces -u sbat -p"$MYSQL_PASSWORD" sbat' > sbat.sql
docker compose exec -T db sh -c 'exec mysql -u sbat -p"$MYSQL_PASSWORD" sbat' < sbat.sql

# PostgreSQL
docker compose -f docker-compose.postgres.yml exec -T db pg_dump -U sbat --clean --if-exists sbat > sbat.sql
docker compose -f docker-compose.postgres.yml exec -T db psql -U sbat -q sbat < sbat.sql
```

Stop the application before restoring, and try a restore before you need one.

### Operating it

*	**Logs** go to the console. For a log collector, set `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` (or `logstash`) to get JSON lines. Every line written during a request carries its `requestId`, which is also returned in the `X-Request-Id` header.
*	**Metrics** are at `/actuator/prometheus` (ADMIN). Worth an alert: `sbat_login_failures_total`, `sbat_login_blocked_total`, `sbat_rate_limit_requests_total{outcome="throttled"}`, `sbat_mail_requests_throttled_total`, `hikaricp_connections_timeout_total`.
*	**Migrations** run at startup (Flyway). Never edit a migration that has run somewhere; add a new one for each database you support.
*	**Capacity:** see [Performance](PERFORMANCE.md) for a baseline.

### Upgrading

1.	Read the upgrade notes in the [changelog](CHANGELOG.md).
2.	Back up the database.
3.	Deploy the new version; migrations run at startup.
4.	Check `/actuator/health` and sign in.

Going back to an older version means restoring that backup: migrations only go forward.

### Dependencies and images

*	The build writes a software bill of materials to `META-INF/sbom/application.cdx.json` in the jar, and CI publishes it with every build.
*	CI scans the dependencies and the image on every push and weekly. A **critical** finding that has a fix fails the build; the others are listed in the log.
*	Dependabot proposes updates of Maven dependencies, GitHub Actions and the base image. Rebuild and redeploy at least monthly (`docker build --pull`), even without code changes, to pick up operating system fixes.

### Reference

[Deploying Spring Boot Web Application on Heroku](https://anantharajuc.github.io/Spring-Boot-Heroku/)
