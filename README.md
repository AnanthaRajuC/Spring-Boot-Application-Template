# Spring Boot Application Template

[![Build](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/actions/workflows/build.yml/badge.svg)](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/actions/workflows/build.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE.md)
![Java 21](https://img.shields.io/badge/Java-21-orange.svg)
![Spring Boot 4.1](https://img.shields.io/badge/Spring%20Boot-4.1-brightgreen.svg)

**A secure Spring Boot monolith starter that you can rename and run in minutes.** It gives you the parts every web application needs before its first feature, as ordinary code that you own and can read, with a sample feature to copy.

[![The API in Swagger UI](documents/images/api.png)](documents/images/api.png)

## In plain words

New to the project? This is a ready-made starting point for building a web application with Java and Spring Boot. Almost every application needs the same groundwork before its first real feature: sign-in, user accounts, a database and a way to deploy it. That is already built here, so you can start on your own idea.

Think of it as a furnished, empty shop. The wiring, locks and shelves are in, and you bring what you want to sell.

* **Sign-in and accounts:** log in, sign up with e-mail confirmation, reset a forgotten password, and a block on repeated password guesses
* **Permissions:** who is allowed to see or change what
* **A web interface and an API:** pages for people, and endpoints for other programs or a mobile app
* **A database:** MySQL or PostgreSQL, plus a built-in one for trying it out with nothing to install
* **An example feature:** managing people and their addresses, to copy and then delete
* **Deployment basics:** Docker files, health checks and automated tests

It is for Java developers starting a new application, and for people learning how these pieces fit together in a working project. To try it and to make it yours, follow the [Quick start](#quick-start).

It is not a finished product or a library you plug in: you get the code itself, and you own and change it. It is one application rather than a set of microservices, and some things, such as signing in with Google or uploading files, are not built yet.

## What you get

* **Sign-in that is already done:** form login for the web pages, JWT with rotating refresh tokens for the API, sign-up with e-mail verification, password reset and login throttling
* **Roles and permissions** read from the database, with a user management API
* **A sample feature to copy:** request and response types, pagination, caching, record ownership, HATEOAS links and tests, all in [one package](src/main/java/io/github/anantharajuc/sbat/example/person/) you can delete, plus a [guide to adding your own](documents/ADD_A_FEATURE.md)
* **API conventions:** OpenAPI 3 and Swagger UI, RFC 9457 error responses, rate limiting per API key, CORS settings for a separate front end
* **Data:** Spring Data JPA with Flyway migrations, MySQL or PostgreSQL, and in-memory H2 for development
* **Operations:** non-root Docker image, Compose files, Actuator with Prometheus metrics, a request id on every log line, GitHub Actions
* **Web UI:** Thymeleaf with Bootstrap 5, dark mode, English and Spanish

## Quick start

### 1. Make it yours

Click **Use this template** on GitHub (or clone the repository), then give the project your own names:

```bash
java scripts/Rename.java --package com.acme.shop --name shop-service   # optional: --title "Shop Service" --group com.acme
```

This renames the Java package, application class, Maven coordinates, jar and image names and titles, then removes itself. Run it once, before you start changing things. It lists what it leaves for you to decide, such as the licence and the pages that still link here.

### 2. Run it

With **Java 21** (Maven is provided through the wrapper):

```bash
./mvnw spring-boot:run        # http://localhost:8080 , in-memory H2 database (default "test" profile)
./mvnw verify                 # tests + coverage report in target/site/jacoco/index.html
```

With only **Docker**, against a real MySQL:

```bash
docker compose -f compose.local.yml up --build   # http://localhost:8080 , reachable from this machine only
```

Sign-up e-mails land in a local inbox at http://localhost:8025. Prefer PostgreSQL? Use `compose.local.postgres.yml` instead.

With **neither**, open the repository in a [dev container](.devcontainer/devcontainer.json) (VS Code Dev Containers or GitHub Codespaces) and run `./mvnw spring-boot:run` there.

Seeded users (password `password`): `Admin1`, `Admin2` (ROLE_ADMIN), `AdminTrainee1`, `AdminTrainee2` (ROLE_ADMINTRAINEE), `johndoe`, `janedoe` (ROLE_PERSON).
They work only in the local `test` (default) and `dev` profiles. Everywhere else they are disabled at startup. To get an administrator there, set `ADMIN_PASSWORD` (see [Configuration](#configuration)).

| What | Where |
|------|-------|
| Web UI (form login, CSRF protected) | `/sbat/index` |
| REST API (JWT bearer token or HTTP Basic) | `/api/**`, `/rbac/**` (admin only) |
| Swagger UI / OpenAPI document (not in production) | `/swagger-ui.html`, `/v3/api-docs` |
| Actuator: health and info are public, the rest needs ROLE_ADMIN | `/actuator/**` |
| H2 console (test profile, localhost only) | `/h2-console` |

## Using the API

```bash
# 1. Login: returns a short lived access token and a single use refresh token
curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
     -d '{"username":"Admin1","password":"password"}'

# 2. Call the API with the access token (the person APIs are rate limited per user)
curl -s localhost:8080/api/v1/persons -H "Authorization: Bearer $ACCESS_TOKEN"

# 3. Exchange the refresh token for a new pair; the old refresh token stops working
curl -s -X POST localhost:8080/api/v1/auth/refresh/token -H 'Content-Type: application/json' \
     -d "{\"token\":\"$REFRESH_TOKEN\"}"
```

## Configuration

Common settings live in `src/main/resources/application.properties`; the `dev`, `qa`, `staging` and `production`
profiles use MySQL and only override what differs. For PostgreSQL, add the `postgres` profile after one of them,
for example `production,postgres`. The order matters: `postgres` goes last. Everything environment specific is read from environment
variables, or from a git-ignored `.env` file (see [`.env.example`](.env.example)).

| Variable | Purpose |
|----------|---------|
| `SPRING_PROFILES_ACTIVE` | `test` (default, H2), `dev`, `qa`, `staging`, `production`. Add `postgres` last to use PostgreSQL |
| `DB_HOST`, `DB_PORT`, `DB_DATABASE`, `DB_USERNAME`, `DB_PASSWORD` | Database connection. `DB_PORT` defaults to 3306, or 5432 with `postgres` |
| `JWT_KEY_STORE`, `JWT_KEY_STORE_PASSWORD`, `JWT_KEY_ALIAS` | RSA key used to sign access tokens. **Required in production**, which does not start without it. Elsewhere a throw-away key is generated at startup |
| `REMEMBER_ME_KEY` | Secret for remember-me cookies. **Required in production**, random per start elsewhere |
| `DB_SSL_MODE` | TLS to the database. Production verifies the certificate by default, see [database encryption](documents/DEPLOYMENT.md#database-encryption) |
| `ADMIN_PASSWORD`, `ADMIN_USERNAME`, `ADMIN_EMAIL` | Administrator created at startup if it does not exist yet. Password of at least 12 characters; username defaults to `admin` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP server for verification and password reset e-mails |
| `BASE_URL` | Public URL used in the links of those e-mails |
| `CORS_ALLOWED_ORIGINS` | Web front ends on other addresses that may call the API, comma separated |
| `FORWARD_HEADERS_STRATEGY` | Set to `native` or `framework` when running behind a reverse proxy |

Create a JWT signing key store (keep it out of the repository):

```bash
mkdir -p secrets
keytool -genkeypair -alias sbat -keyalg RSA -keysize 2048 -validity 3650 \
        -storetype PKCS12 -keystore secrets/jwt.p12 -dname "CN=sbat"
```

> **Security note:** earlier versions of this repository committed a JWT key store (`redditclone.jks`) and an SSL key store, with their passwords. Both have been removed, but they remain in the Git history: if you deployed an earlier version, generate new keys as shown above and never reuse those files.

## Deploying with Docker

To try the application, use `compose.local.yml` as in [Quick start](#quick-start). To deploy it, `docker-compose.yml` runs the production profile and needs your own secrets, plus the key store described above:

```bash
export DB_PASSWORD=... DB_ROOT_PASSWORD=... JWT_KEY_STORE_PASSWORD=... REMEMBER_ME_KEY=$(openssl rand -base64 32)
export ADMIN_PASSWORD=...   # at least 12 characters, log in as "admin"
docker compose up --build     # MySQL 8.4 + the application in the production profile
```

For PostgreSQL 17, run `docker compose -f docker-compose.postgres.yml up --build`. It needs the same secrets except `DB_ROOT_PASSWORD`.

## Documentation

| | |
|---|---|
| Start here | [Getting started](documents/GETTING_STARTED.MD) · [Add your own feature](documents/ADD_A_FEATURE.md) · [Architecture](documents/ARCHITECTURE.md) · [Installation](documents/INSTALLATION.MD) |
| Security | [Authentication](documents/AUTHENTICATION.MD) · [Users and roles](documents/USER_ROLES.MD) |
| API | [Reference](documents/API.md) · [Testing](documents/TESTING.MD) · [Swagger and Postman](documents/DOCUMENTATION.MD) |
| Run and ship | [Docker](documents/DOCKER.md) · [Deployment](documents/DEPLOYMENT.md) · [Performance](documents/PERFORMANCE.md) · [Code coverage](documents/CODE_COVERAGE.MD) |
| About | [Technology stack](documents/TECHNOLOGY_STACK.MD) · [Features and ideas](documents/TECHNICAL_FUNCTIONALITIES.MD) · [Internationalization](documents/INTERNATIONALIZATION.MD) · [Changelog](documents/CHANGELOG.md) |

## Contributing

Bug reports and pull requests are welcome, and so is telling us where you got stuck. Start with [CONTRIBUTING.md](CONTRIBUTING.md) or a [good first issue](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/labels/good%20first%20issue). Questions and ideas go in [Discussions](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/discussions).

If the template saves you time, a star helps others find it.

## License

[MIT](LICENSE.md). Built by [Anantha Raju C](https://twitter.com/anantharajuc) (arcswdev@gmail.com) and [contributors](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/graphs/contributors).
