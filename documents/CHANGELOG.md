<!--
*** "A changelog is a log or record of all notable changes made to a project.
*** The project is often a website or software project, and the changelog
*** usually includes records of changes such as bug fixes, new features,
*** etc.” – Wikipedia
-->

CHANGELOG
================================================================================
This project is using [Semantic Versioning 2.0.0](http://semver.org/)

## 2.2.0 - 2026-12-26

### Security
 - The Docker image uses the `production` profile when none is set. Before, it started the `test` profile, with demo administrators whose password is `password`.
 - Access tokens with another issuer, or none, are refused.

### Added
 - Indexes for the columns that requests look rows up by, and on PostgreSQL for foreign keys (`V0_0_13`).
 - A test that calls every endpoint and fails when one that is not listed as public answers without a sign in.

### Upgrade notes
 - **An image run without `SPRING_PROFILES_ACTIVE` no longer starts unconfigured.** Set the profile you want, `test` to try it out. The Compose files already set one.
 - **A new database migration, `V0_0_13`.** If your copy already has its own migration numbered `V0_0_13` or higher, for example from the feature guide, keep yours and give `V0_0_13__SBAT_indexes.sql` your next free version number in each database folder. Creating the indexes can take a while on large tables.
 - Changing `sbat.security.jwt.issuer`, or `spring.application.name` which it follows, refuses the access tokens issued before. Clients get new ones with their refresh token.

## 2.1.0 - 2026-12-26

### Security
 - springdoc-openapi 3.3.1: under simultaneous requests, the `Host` sent by one client could appear in the API description returned to another. The production profile turns the description off.

### Changed
 - Spring Boot 4.2.1, springdoc-openapi 3.3.1, bucket4j 8.23.0 and jQuery 4.1.0.
 - jQuery UI is no longer loaded; no page used it. If your pages use it, add a release that supports jQuery 4 (1.14 or later).
 - `FORWARD_HEADERS_STRATEGY=native` is now called `web-server`. The old value still works.

### Fixed
 - Every web page with the shared layout logged a script error, because the table export add-on was loaded before the table library.

### Upgrade notes
 - **If you set `server.forward-headers-strategy` yourself,** for example through `SERVER_FORWARD_HEADERS_STRATEGY`, the application does not start. Use `FORWARD_HEADERS_STRATEGY`, or Spring's new `server.request.header.forwarded.strategy`.
 - **Behind a proxy that sends `X-Forwarded-Prefix`:** Spring Boot now ignores it. Set `FORWARD_HEADERS_STRATEGY=framework` and `server.request.header.forwarded.use-prefix=true`, and have the proxy overwrite `X-Forwarded-For`.
 - Spring Boot 4.2 removes what 4.0 deprecated and deprecates `RestTemplate`; code you added may need changes.

## 2.0.0 - 2026-12-26

A security release. It changes behaviour that production setups and API clients depend on, so read the upgrade notes first.

### Security
 - A successful login no longer resets the failed login count of the whole address, which gave anyone with an account unlimited guesses at others. Failures are counted per address and username, and per address.
 - Spring Boot 4.1.4, for fixed vulnerabilities in Tomcat, Jackson and Spring Security.
 - The name of a deleted user cannot be registered again, so it no longer gives access to that user's records. Deleting a user also ends their web sessions.
 - The API rate limit is per user. Before, any new `X-api-key` value got a fresh quota.
 - Signing up, password reset and resending the verification e-mail are limited to 10 an hour per address.
 - Signing up with a registered e-mail address no longer says so; its owner is told by e-mail.
 - A login to a disabled or locked account answers like a wrong password, which otherwise told whether such a sign-up had created an account.
 - Login limits hold when requests arrive all at once, and for other spellings of a name that the database treats as equal.
 - A sign in that runs while the password changes does not survive it.
 - Refresh and verification tokens are stored hashed. A password change also ends access tokens already issued.
 - The production profile verifies the database certificate and does not start without signing keys.
 - Admin created passwords follow the same rules as others, and the admin API no longer takes or returns database entities.

### Added
 - [Deployment](DEPLOYMENT.md) checklist, [performance](PERFORMANCE.md) baseline and `scripts/Benchmark.java`.
 - A software bill of materials, vulnerability scans in CI, a container health check and metrics for failed logins and throttling.
 - The Compose files pass on `FORWARD_HEADERS_STRATEGY` and `DB_SSL_MODE`, and run the application read only without capabilities.

### Fixed
 - Behind a reverse proxy the Compose setup could not be told to use the visitor's address.
 - Simultaneous requests with one refresh token failed with a server error instead of 401.
 - The container printed errors at startup because it could not create its log directory.
 - Dates before 1906 moved by a day in some time zones.
 - The profile page showed internal details instead of role names.
 - The user endpoint echoed the `X-api-key` header.

### Upgrade notes
 - **Production may not start until configured.** Set `JWT_KEY_STORE` and `REMEMBER_ME_KEY`. If your database's certificate cannot be verified, set `DB_SSL_MODE` (`REQUIRED` for MySQL, `require` for PostgreSQL) or give it the authority's certificate, see [database encryption](DEPLOYMENT.md#database-encryption). A database without TLS needs `disable` (PostgreSQL), or `DISABLED` together with `DB_ALLOW_PUBLIC_KEY_RETRIEVAL=true` (MySQL).
 - **API clients:** `X-api-key` is ignored, and the tier follows from the role. The admin API takes and returns its own request and response shapes, no longer the database entities. After a password change, sign in again. Signing up with a registered address answers `200`.
 - **Usernames** chosen from now on hold letters a-z, digits and `. _ @ + -` only, and **e-mail addresses** of new accounts plain ASCII only. Existing accounts keep working.
 - **Unverified accounts** can no longer tell from the answer that they are unverified: the login page says to open the link in the e-mail.
 - **`FORWARD_HEADERS_STRATEGY`:** use `native`. `framework` lets clients choose the address the limits see, unless the proxy overwrites `X-Forwarded-For`.
 - **Page sizes:** at most 100 (was 500). `/rbac/user` returns 100 users at a time (`page`, `size`) with `X-Total-Count`.
 - **Database:** migration `V0_0_12` hashes existing tokens in place, so sessions and links keep working. If you already have your own `V0_0_12`, for example from the feature guide, keep yours and renumber the template's script to a higher free number.
 - **Users deleted before this version** are not reserved. To find names that still own sample records, run `SELECT DISTINCT created_by FROM example_person WHERE LOWER(created_by) NOT IN (SELECT LOWER(username) FROM user)` (quote `"user"` in PostgreSQL) and add each, in lower case, to `sbat_auth_reserved_username`. Do the same for your own tables.
 - **Code that extends the template:** `RefreshTokenService` takes the token version and returns the new token as `Issued`, the `AuthenticationManager` uses `ThrottledAuthenticationProvider`, the unused authentication listeners and failure handler are gone, `APIUsageTiersService.resolveBucket` takes a username and tier, and ModelMapper is no longer a dependency.

## 1.3.0 - 2026-12-25

### Added
 - Forgotten passwords: a mailed, single use reset link, with API endpoints and web pages. Signed in users can change their password.
 - The verification e-mail can be sent again.
 - An hourly clean up of accounts never verified and of expired tokens.
 - `CORS_ALLOWED_ORIGINS` lets a web front end on another address call the API.
 - A request id on every log line of a request, in the `X-Request-Id` response header and in problem details. JSON logs through `LOGGING_STRUCTURED_FORMAT_CONSOLE`.
 - The production Compose files pass on the mail, `BASE_URL` and CORS settings.
 - An "In plain words" introduction in the README.

### Fixed
 - A password of more than 72 bytes caused a 500 error.
 - An administrator could not delete a user who had signed up.
 - A failed web login showed a missing message key above the form.
 - The web UI's limit of one session per user had no effect.

### Upgrade notes
 - **The clean up deletes data:** accounts that were never verified are removed, including old ones already in your database. Set `sbat.account.unverified-retention` to a long duration to keep them.
 - Migration `V0_0_11` adds the table `sbat_auth_password_reset_token`. If your copy already has its own `V0_0_11`, for example from the feature guide in 1.2.0, keep yours and give `V0_0_11__SBAT_password_reset.sql` your next free version number in each database folder. Never renumber a script that has already run on a database.
 - Passwords now have a limit of 72 bytes instead of 100 characters.
 - Set up SMTP and `BASE_URL` to use password reset.
 - Signing in to the web UI now ends the same user's earlier session, on another browser or device. The API is not affected.

## 1.2.0 - 2026-12-25

### Added
 - [Add your own feature](ADD_A_FEATURE.md), a walkthrough from database table to tested endpoint.
 - API validation errors list each invalid field in `errors`.
 - The local Compose setups include [Mailpit](https://mailpit.axllent.org/), so sign-up works end to end.
 - Integration tests against a real MySQL with Testcontainers, skipped when Docker is not available.

### Fixed
 - `SPRING_PROFILES_ACTIVE` in `.env` was ignored.
 - The home page had placeholder cards with dead links and an advert for a third-party template.
 - The login page had a dead link labelled "Password".
 - Accented characters in the Spanish texts were unreadable.

### Upgrade notes
 - If your `.env` already sets `SPRING_PROFILES_ACTIVE`, it now takes effect. An environment variable or `--spring.profiles.active` still wins.

## 1.1.0 - 2026-12-25

### PostgreSQL support
 - PostgreSQL works alongside MySQL: add the `postgres` profile after `dev`, `qa`, `staging` or `production`, for example `production,postgres`.
 - `compose.local.postgres.yml` to try it, `docker-compose.postgres.yml` to deploy it.
 - PostgreSQL driver 42.7.15, newer than the version Spring Boot 4.1.1 manages, which has known vulnerabilities.
 - Flyway migrations for PostgreSQL. A new migration now has to be written for H2, MySQL and PostgreSQL.
 - Integration tests against a real PostgreSQL with Testcontainers, skipped when Docker is not available.
 - PostgreSQL compares text case-sensitively: users sign in with their username written as registered.

### Upgrade notes
 - Nothing to do for MySQL, its migrations are unchanged.
 - Sign-up and user creation refuse a username or e-mail address that differs from an existing one only in capitalisation, on every database. MySQL already did.
 - `UserRepository.existsByUsernameOrEmail` is now `existsByUsernameIgnoreCaseOrEmailIgnoreCase`.
 - The `User` table name is quoted in the entity, because `user` is a reserved word in PostgreSQL.

## 1.0.0 - 2026-12-25

The first release. A secure starter that can be renamed and run in minutes, on Spring Boot 4.1 and Java 21.

### Housekeeping
 - Shorter README, rewritten contributing guide.
 - The status page is gone, as are compiled classes, IDE files and unused images.
 - Fixed five broken icons in the navigation bar.
 - Issues are no longer closed automatically for being quiet.

### Getting started
 - `java scripts/Rename.java --package ... --name ...` renames the template into your own project.
 - `docker compose -f compose.local.yml up --build` runs the application with MySQL on your machine, without any setup.
 - A dev container definition for VS Code and GitHub Codespaces.

### Upgrade notes
 - The seeded demo accounts (password `password`) are disabled at startup outside the `test` and `dev` profiles, including in existing databases. A demo account whose password was changed is not touched. If you relied on one of them, set `ADMIN_PASSWORD` to create an administrator.
 - `docker compose up` now requires `ADMIN_PASSWORD`.
 - The sample person feature was rebuilt, in package `example.person`:
   - `/api/v1/person` and `/api/v1/management/person` are replaced by one API, `/api/v1/persons`, with `/{id}` instead of `/id/{id}`. The `/username/{username}` and `/pageable` endpoints are gone; the list is always paged.
   - Request and response bodies changed: no `password`, `age` and `adult` are computed from `dob`, dates are `yyyy-MM-dd`, `dob` is required, `PUT` replaces the whole person including the address. The `sbat-api-version` and `X-api-key` response headers are no longer echoed.
   - Users other than administrators and trainees only see and change the records they created.
   - Migration `V0_0_10` **drops `example_person.password`**, deleting the values stored in it.

### Fixes
 - Person lists could return stale data after a create, update or delete.
 - The login page pre-filled a demo account's credentials in every profile.
 - The person API stored passwords as sent, and let every user with the `PERSON` role change or delete anyone's records.

Modernization to Spring Boot 4 (#396, #401).

### Breaking changes
 - Requires **Java 21** (was Java 8). Spring Boot 2.7 → **4.1**, `javax.*` → `jakarta.*`, Spring Security 7, Hibernate 7, Jackson 3.
 - Configuration comes from environment variables or a git-ignored `.env` file, read as Spring properties; dotenv-java was removed. See `.env.example` and [Getting Started](GETTING_STARTED.MD).
 - The JWT signing key is configured with `JWT_KEY_STORE`, `JWT_KEY_STORE_PASSWORD` and `JWT_KEY_ALIAS` instead of key store settings in the `sbat_settings` table (removed by migration `V0_0_9`). Without a key store a temporary key is generated at startup.
 - The refresh token endpoint issues tokens for the owner of the refresh token; a `username` that doesn't match is rejected. Refresh tokens are single use and expire after 7 days.
 - `/rbac/**`, and every actuator endpoint except `health` and `info`, require the ADMIN role. The actuator `shutdown` endpoint is no longer exposed; "close app" in the UI is an admin-only POST.
 - The web UI has CSRF protection; custom forms need the CSRF token (Thymeleaf `th:action` forms include it automatically).
 - Swagger 2 (Springfox) replaced by OpenAPI 3 (springdoc): `/swagger-ui.html` and `/v3/api-docs`; `/v2/api-docs` is gone. Not published in the `production` profile.
 - XML responses (`Accept: application/xml`) are no longer offered.
 - Bootstrap 4 → **5.3** in the templates.

### New Features
 - Two security filter chains: stateless JWT / HTTP Basic for `/api/**`, `/rbac/**` and `/actuator/**`; sessions, remember-me and CSRF for the web UI.
 - REST errors as RFC 9457 problem details.
 - Multi-stage, non-root Dockerfile; Docker Compose with MySQL 8.4 and health checks.
 - GitHub Actions workflow (build, tests, coverage report, Docker image); JaCoCo replaces Cobertura.
 - Integration test suite.

### Fixes
 - Unverified or disabled accounts could log in.
 - `/rbac/**` was open to every authenticated user and returned password hashes; created users got unhashed passwords.
 - Expired verification links deleted the wrong user.
 - Login throttling could be bypassed or abused through the `X-Forwarded-For` header, and returned a server error when blocking.
 - Sign-up created a duplicate `ROLE_PERSON` per user; deleting a user deleted shared roles.
 - The person management API (`/api/v1/management/person/**`) was not rate limited because the interceptor was registered for a non-existent path; it now needs an `X-api-key` header like `/api/v1/person/**`.
 - `POST /rbac/user` failed on Jackson 3 (#402).
 - Removed the committed JWT key store (`redditclone.jks`) and SSL key store (`ebininfosoft-ssl-key.p12`). They are still in the Git history and must not be reused.
 - Broken webjar paths, missing `/403` page, invalid JWTs causing server errors, and other bugs listed in #396.

## v0.1.3

### New Features
 - Added Help option in the UI

### Updates / Improvements
 - Updated Dockerfile

### Fixes
 - Fixed image path in SCREENSHOTS.md

## v0.1.2
 - Updated readme with better description

## v0.1.1
 - Added screenshots

## v0.1.0
 - Release

 ================================================================================

## Fixes

c9bb97c9d516b421a7423c1f0dde9ea185eebce6 - fix: upgrade io.springfox:springfox-swagger-ui from 2.9.2 to 2.10.5

6e57221445f90fc2ac3661ea455c88aaff0c2afd - fix: upgrade org.modelmapper:modelmapper from 2.3.8 to 2.3.9

c66367db9d30b31180338ed186a716dc70825a00 - fix: upgrade com.google.guava:guava from 30.0-android to 30.1-jre

ef19d1fb8540d378a70d66434cbcb0ed5d55bd95 - fix: upgrade org.hibernate:hibernate-validator from 6.1.6.Final to 6.2.0.Final


## Other Changes

a023d7e1a7d3402148620d71165037242c99101c - Merge pull request #78 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.4.3

2545f259f9c7e2b24610e0802e8b10ea4ad03252 - Merge pull request #79 from Spring-Boot-Framework/dependabot/maven/org.webjars-jquery-3.6.0

1b3b77687682336262669e0fd101c4ec4af19577 - ADDED FEATURES.md

4fd05b500699e9027d15868956e51da7da08a3c1 - UPDATED .gitignore file

58393566e4c0839df20fdb4b2c9fd61ff837d5a7 - UPDATED README.md

9faa13a82409cd85e4fa748fce8783cc9e65060c - UPDATED .gitignore file

c0913dc34601de6e2f2359c1e36d40e0bade1c37 - Merge pull request #77 from Spring-Boot-Framework/dependabot/maven/org.hibernate-hibernate-validator-annotation-processor-7.0.1.Final

2a289d013550a882466ef7bd8fdb8025b15cf0f7 - FIXED tech-stack broken url in SCREENSHOTS.md

4c0c60b279315fe04cb9186697b75acaed26f350 - ADDED CHANGELOG.md, updated README.md

470f25ab50fd470bf1d8245e6a1e5079ec9349ad - UPDATED README.md

b6bddb353fd61c8f1b7992a0d667f78c8d84d8bd - UPDATED Dockerfile and DOCKER.md

53117d3770b28fc75a991c0ed30e9ebe5cacf2bf - UPDATED Application Screenshots in .md files

1e966dd1e5b397a4565a64a96f9338766cd308a3 - Merge pull request #72 from Spring-Boot-Framework/snyk-upgrade-1f1451d9969d99112d6014d546f93865

5a30d4c7ade8c564ff52171826879d10c321b7b2 - Merge pull request #73 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.4.2

d35b7aa522b20372e2adaf0ba846a8236aecc311 - Merge pull request #74 from Spring-Boot-Framework/dependabot/maven/com.github.vladimir-bukhtoyarov-bucket4j-core-6.0.1

29ae2236065f6888163da7d892174b583458315e - Merge pull request #75 from Spring-Boot-Framework/dependabot/maven/org.webjars-bootstrap-4.6.0

35e38f9f540565941910b1e2d9c29df83f64a5de - UPDATED README.md

8d09b5125ab2b04327cb11bf4d504609291f5651 - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

5a023faba09f030bdbb43fb10cac5513980566fb - UPDATED README.md, SCREENSHOTS.md

0dbf82772279e76d16cec7e06fdab6ffcff65243 - ADDED Security page

b6ebd7a0cde41b93d34885dee92759c5d7e46fd7 - REFACTORED UI

0b9b3a65c21cc71f3716cf494032effcce78e085 - TESTING navbar dropdown

15fa21ece66f8ead2df51580878cf870958a2430 - ADDED ARCHITECTURE.md

2d7d6ecc6683b67890dfa5637d6421d634f0228d - REFACTORED README.md 16-01-2020

08ce09b9f5db461e0e64d8dc9a46c3d19d6032e3 - FIXED README after Refactor

02e40cb73c52f1dd692c7bc231e91a0a6be98998 - REFACTORED README.md - Security-API, Docker

783e276f103595538d8d7118035010b47cceef6c - UPDATED README.md, Dockerfile

9e3254c14b46dc23a5229854d9ece6aee28e5daa - UPDATED README.md, application.properties

b40513cae4dbd91b9b38b7a6c9a89adf3d04b13d - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

9e77f0b61c3135299e3981e7f45f3dd411b53766 - UPDATED version name in dockerfile, pom.xml

44091952223d36dd69621aa2a73a39778a8b1ee2 - ADDED Badges deepshield, snyk

f210730a72ccbe3c1258c61c42a3f310fef51727 - UPDATED README.md

6a80d67e0c2ef7e011cff38a2d155f795db45113 - UPDATES minor

105214a30eac2ecf7405a6642b6d3c26fc421596 - UPDATED Postman Collection

178cb42224e848d3908cecc27eb990c41defab67 - Merge pull request #68 from Spring-Boot-Framework/dependabot/maven/org.hibernate-hibernate-validator-annotation-processor-6.1.7.Final

e8cc33228bfc4849fa65d371fb0cb3cc4ef63031 - Merge pull request #66 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.4.1

f59dbd638e0645407a8f1c291c4a3ed4680d3c5d - Merge pull request #65 from Spring-Boot-Framework/snyk-upgrade-cc3674d5eb6ce51de6e65076fa813a74

93297a6b0654b622d362858f5d42aed7e71887c6 - UPDATED README.md

468c8b047ac7da50c04b9334eaa59b608941c8a3 - ADDED Description Column in application_settings

3805c622eb5ddd9f6801f61fdb3865469ed4f120 - ADDED Custom Actuator Endpoint

f3acbdc403e610a180e03c01dab475b2ba5b7596 - UPDATED about.html

8f78ff316b2b84cd186ca85a963e9f8ae37a0ad2 - FIXED login issue due to incorrect column name format

61ffc027f82905f016cd0e85aa4effd030261ca0 - Fixed Table Name app_settings

df6ba16c4bc1cd21195f1c0588ce23c939dc1c0f - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

f7a0f16f68aaa0a0e3029f49898c583356ca3aba - UPDATED pom.xml with spotify plugin

7fac8aa8eca5046d66705c3889d28b74ee2b8742 - UPDATED README.md

511059b4b961e9c4157a1bd84e361978f518a911 - REFACTORED - Person package to app.user app.admin packages

3e9c3fd130ce742d746100e6834ecd856741fd4b - REFACTORED Multiple packages

637c53f2b86e5d9ee9ec56f1485b86bcf0ddc121 - UPDATED EER Diagram and README.md

e4e9eb02f701cc6866236d8fff81e9aa83cf4bd8 - UPDATED H2DB scripts for TEST profile

7fd4592c7a485c4ab832c917b8ed4391772c71f3 - ADDED JWT for Authentication

111331ede3fc7e64b590e47d3e8ef0eede28b8bc - ADDED Email Feature

6066bc827249213392b29340bd4b16751be39dee - DISABLED SSL Certificate

a0189a65ec8cc6facad50890bb502234af184dd7 - Updated travis yml file

40b1f8420cf976737bdbb4faaaa7536e59d52d97 - UPDATED README.md with SSL info

30a8c3497e0c6477d66fd1d3b97b73bceadc82c7 - ADDED Self-Signed SSL Certificate

4cedf87e99c70fac88e8fc775da66cd97a80ec08 - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

cb481d2f46dbaecf617c1154958ee2ff0dc0732e - Updated a dependency

e98efcded2a4c51fb6f942150039c89d4c43a9b7 - Merge pull request #57 from Spring-Boot-Framework/dependabot/maven/com.spotify-dockerfile-maven-plugin-1.4.13

49cdc6122d65f534d9d0a3d2ff9247dfb2a78c69 - Merge pull request #55 from Spring-Boot-Framework/dependabot/maven/org.webjars-bootstrap-4.5.3

7a25aec0f285d382ccc359ec47b8558f5ac3f32c - Multiple Updates

0b14dcdf6f001e75dac933a6982fb097add4802d - UPDATED travis yml file

845aedabd81706bfa3733ef62670c8053d167377 - UPDATED .travis yml file

b3c855e0e2d4b1cfcfafabdab9d8ccbf8912df64 - UPDATED Dockerfile with Docker Hub cred echo

191afe13a3fab09b37796b228a38aa0534162c7c - ADDED Plugin to Build, Push Docker image to Docker Hub

8d6cc36a76d54a4ea7873a18dd0f00190579e908 - ADDED Spotify Docker build & Push Plugin

67ab95b125a3cb9ffe336b7ba04543a6d5fb12a7 - Minor Improvements

38e206bd2f0fd0cd386dd6a732102d86ea6bd85c - UPDATED README.md Docker section

4b3e7a1e199c793914708e96f0a1289230731bd6 - UPDATED README.md with MySQL Docker details

60c9b644685169c767668dcc9b76fbd750f801be - UPDATED README.md

36f4d67676e72a51d6dc636b3094478cfa2ed8cd - UPDATED README.md with Docker details

b9ba0c956ae1abaa2839eecfa3254eecc09e1644 - ADDED Field Defaults Level to Private in Security

86fdeac5999e0cad754c51074490c6511b3a3739 - ADDED PersonDTO

e23210c4a6d7c5123c409b586109fcbe5f5af319 - UPDATED README.md

b2be0eca2a815e3f9402424f3f44fa2db728c0bf - UPDATED README.md

d3ada31c2125af07ff80012dda2a50bc9a2d5a5e - UPDATED README.md

3e14e5de6db3f379f368382096fca33062052a7f - UPDATED application log file location

49a65f2ea5043547b64016d5bf1e6934faee5a31 - RENAMED sbtest to sbat

39b645ac982991a859338ec100e0b3e7c8df301b - ADDED H2DB Scripts for test profile

e192713c33494402e12c84aecb0b726e8e648f8c - ADDED ApacheBench Results to README.md

0ee5dc6d9011c7d485bc530392967808365a19e9 - ADDED HATEOAS to pageable method

eb347d59eaa1242dd0a321b394c4c4cf6fbf4579 - UPDATED HATEOAS

ef6ec074aeda0bea6b6b2d730f2773e85f1eaa3e - ADDED HATEOAS to getPersonById

dd8d13cad286deb33ee1307a70a9d25356044c40 - ADDED @FieldDefaults to all fields

926eddb41c47b1ee8434815d2ca87066ee8e9799 - Bumped Hibernate Validator Dependency

a6a172bd3d44c92b322e51369f88d161e5bf1120 - Updated Dependency version

e53ad2ac10d5cdeae6ab2ec9e6f8989013346961 - ADDED ResourcePath to SBATcontroller

f38c6029a61aa69b2a3d5412c09a830b5de9dcbd - ADDED Unit Test for Person Controller

e0282e6ddaceef9935341957a6f33a65c638ae42 - UPDATED javadoc in README.md

b74379321e58e9abc1a8d381f8f54432e296a013 - ADDED javadoc

3af990f67923fbceb7d4c0f431453b0561381186 - UPDATED README.md and about.html

e92357ce7fc8908dd393ec694a828fb1ddaa9f6b - UPDATED postman file

aea9892db94d67e786586e06262c539d86033a09 - ADDED Log statements to Rate Limiting classes

6b84e6c9b1b5868e94eb8f71f515d73bc7a15242 - ADDED Resource Path to Person Command Controller

c440fd8a3a935842fe780759eeccc063ee351f19 - ADDED Resource Path to Person Query Controller

6eaae193abea473bea35b13513c3caab8552ce9b - UPDATED Data Properties - Pageable - application.properties

4b0bda3f52f182621c7e22ca72d2c26f726ed18f - Updated README.md

3a7fe002b55baf87b44ef862edc8babe7250830d - Merge branch 'master' into Before-API-Resource-changes

ee478f59afec7417a517b008da2e9b6282e1bb11 - ADDED API Rate Limiting

11cd4a3f9f31d8ba8b7a749722201e8b40da37e2 - UPDATED pom.xml

1c10d449a31e7e1a35e05dfabc2f2a0ad44cd032 - UPDATED javadocs

a94661681ea636e559956eb0892150c3ca232cb8 - ADDED Prevent Brute Force Authentication Attempts

269bf506316f786cf1ad84640ca1f52f23daf446 - UPDATED Maven Dependencies

f443c86193bafeea6876f809193408ea82995003 - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

36bf3714f9985069b9d9da1460adbdad7b91767b - REFACTORED package structure

f2ec78cb677c0a1a20ba448fb5a10589d268a320 - ADDED JavaDoc comments, Swagger Annotations

8f59c48a8320cc0fd4fb8d2ceca7637f41492f15 - Merge pull request #43 from Spring-Boot-Framework/dependabot/maven/nz.net.ultraq.thymeleaf-thymeleaf-layout-dialect-2.5.1

fcec0d176bfc348653821681fc433f9787b2719c - Merge pull request #36 from Spring-Boot-Framework/dependabot/maven/org.webjars-bootstrap-4.5.2

f3a9e6661d8efe5a03d7e8443ca96b070e82bbc9 - Merge pull request #42 from Spring-Boot-Framework/dependabot/maven/com.squareup.okhttp3-okhttp-4.9.0

64b7b6d066d6cf6c441447f9083b5f17d20cac25 - ADDED Persons pagination Page

0c997e17f47c224c81fc24e4954569b1b8b7df93 - ADDED Caching

73168a97878f3d3c91f448375e81a1dfb23eb9ca - UPDATED RBACuserManagementController

660d4ad76441bb0338b52e9038fecb22fe44d539 - ADDED Basic RBAC controller

205d7e25a78324f08cb64b591bf28c0a310e2570 - WIP RBAC Controller

a6aa32f8e82923abf314db8a5bcff0b5d6910ef6 - ADDED Signup components

2c09979268ab395aeb49758d00be37a1da0275ee - UPDATED login page and Swagger

286ff2272324761da08dafa90215f63a3483dc35 - ADDED 2 Unit test classes

5502d049784102b72d5e54953aac9affdd8b4f64 - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

ada72dfbee8f7d745cde8a7aa0afc4cd19a5c7e0 - ADDED 2 Tests classes

f6dd7fcfaaa5b01959b4226e023e1582a4759a08 - ADDED Session Timeout

3ce96f57563da185b556310f1d30b79e3a323d1e - ADDED LoggedInUsers

69c287cad6541c7fe0ebeace0984d39c30912c6f - ADDED loggedin users

04593c0ab3200887e69a1654b21955557c230ee1 - UPDATED .sql scripts

929a2b5508ef5b46e99efd51959191575d2c0026 - UPDATED README.md

82e7ba73157657799a2d89a2f05369be00a5defd - RENAMED Packages

60680a456f850d54c49a8c5dda19a7944493315e - ADDED Audit

de5c1b884fdeced0a39de44fc3697f37021e11a1 - ADDED UI/UX minor updates

e1250e1cc9e9355a5a79d525d253f346ddc26572 - MODIFIED App UI/UX

265c6c942ee55a3de999a0c2a0559c81b70dde10 - REFACTORED Spring Security Classes

7b93925d40b8852f47ea0b441f9b1e8ff65f18a4 - MODIFIED security naming convention

551de2d50f6a7a4585478944777becb335840cc9 - ADDED Spring Security integration module

3bab6e3ccf49ea3bde7753b884b5f517ef8d7e12 - UPDATED README.md

eb810da716b6c8704174ffff91d2b60f6525d902 - REFACTORED moved Permission, Role class to auth package

cf7f0cf2569ffd7a2b063907c78dcb896364356e - ADDED Role, Permission based Security via MySQL

d69f9fc4e6de6c532db8e50313a272b7994ff532 - ADDED - Tables Role, Permission, AppUser

8d1dd15c05bb6125b17e6b0b7312bf58234b3c8d - ADDED Database Authentication

ec0e63aec7a5ede8062e3d29dbaeba2222fb13b3 - ADDED - Remember Me feature

fedbe69250584ab6032c21dc40629ca9aaf99551 - ADDED Method Security with PreAuthorize

173b6c5640bfab59bf0c2c4697b2572289f9e660 - ADDED Permission based Authentication

63383a7253327282c51f6d492ef9094ed614cb88 - ADDED FEATURE - Role Based Authorization

eeefd60f5f67adbd61c6594176f76fed8feebd93 - ADDED Sample data, 1000 records

658d86a9d6ddc7d489f5224c3b6daa04dab47843 - REMOVED Zolando from POM

f0bba07ab10a7f3cd56db2bd7940112786b913fb - REMOVED few test cases

d86189ddd1f1347bf278a701efec07ffa9304529 - REVERTED travis skip tests

8c27cc58faee75bf6f97a73a67f595b3f923a3c1 - UPDATED .travis yml file to include tests

89dc3355e825fc08e8d293ee356089ccfeeb0ae4 - UPDATED README.md

f1c07c7b5d0ec86303fc635c95f254810de7e2b6 - ADDED EER Diagram

72a1678fff79b961e97dac47206811ad37413113 - REMOVED app screenshots height and width

8c168ad3e8cae40ddfb451e4d2c34d79fd532ae8 - ADDED app screenshots

8ea332d9117a4c5b0a2b370664d3f267c804b023 - FIXED API request

a21efb16ad878faa91e35a9b15149e9ccc67400d - REVERTED Back to in-memory security

b9a8577337d43b4bc8fba63cf64677129b70c18b - ADDED few webjars

121c49bd69ac6786492987da41e032d672a9c726 - ADDED Repositories

fd61765648be35d6fae03f3a211aa313947d0b1f - ADDED Plan, Role, User, UserRole tables

28c3ebe3badcd5fbea1a43772140601527537ba1 - Added i18n

dae10d818d477c28f0befd26ff01e5c1660cf863 - pre i18n changes

ac7c37735ea73c2ddcfc15faeca007228aad0906 - REVERTED back to adding <html> tags in all pages

3b3bbd6894ca82f23d78643d1a1fbe7c439d88f9 - ADDED <title> tag to all .html pages

70557809248fb5b6a085b18595c8f5d19f1cd379 - ADDED logout button

1558e4559172ff468d403ca0fd917a8cf65dad49 - ADDED login scenario

755ea9e980e7613cee67565900809a37f6cc4768 - UPDATED README.md

5591da778b51bd3ae91b5e7da346ebc9cfc7c922 - ADDED Spring Security

6ad923af432357d1128a9108ecf7a9eca7a19160 - ADDED Login page

fb33d7ec47b826b103fe451f8f26d8c6deb743c9 - moved additional files

e2d1b24074b560136841aa77b89454d52e2e54c7 - packages moved

2bf21b969d86ef23309b721d4ba1d407f0cd08e3 - Merge branch 'login'

e4f119e6fdb00dfc43e306d2feb9a314f2439a19 - Merge pull request #32 from Spring-Boot-Framework/login

b53cc126b5d180326f66f99e7e0f3dde1d9838a6 - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

1ea9031544b60107eacf8cdd80ae1d4fdbe6655b - ADDED DEV, PRODUCTION, QA, STAGING profiles

2dfb17fba872e5a38f5d6fbd418b99896ac2cd78 - ADDED webjar for bootstrap and jquery

32ba103b480231198059fa96e898df05e3bb5963 - REPLACED align in error.html

6c812dc7d4788d8dfeb0fbc50c8efd6c1d05f97e - REPLACED align with text-center

b5eecdf24de9140579459766d2edb375ba52af0b - ADDED social buttons to fragments

dabfe432d9d58d5f7a0280f2a1596a2fcff901ef - REMOVED datatable css and js files

4b12ce8653746653ad4b96c9ef881b116dcea544 - FIXED few sonarcloud issues

1b37dbb603a2dfd8bcf8b4feddf3881fb1f367f1 - REFACTORED JS and CSS Refer CDN, Flyway enabled

85cfc38ce262fb53f18bb7e2bdb75a00bc3e2fca - UPDATED README.md

9e0b77c6609466693de61fb9822ce5dd0cff3071 - UPDATED postman collection

14e76b802fb84ed76d233706f29dfeffb88321c9 - ADDED nested one-to-one mapping

f8a1cedc5fc9cb226001e382cb50d4d0500a3cea - ADDED one-to-one mapping

b695444078dddcc3840e89ea66df6247a67cf566 - ADDED Footer, IMPROVED About and Tech-Stack

4e531bec802e6ad88dc797c9f21186c2cef6d285 - ADDED CONTRIBUTING.md and CODE_OF_CONDUCT.md

fa795339c3e02e9e06690b7cb93e999120528fa0 - FIXED App Close Issue

65b13466caa89dfe1be42a239d51663277849cc9 - ADDED Form

ded50c8d4acc988c724b31321b63e434cd14ca1e - ADDED tech-stack page

24f95faf3bda4b31274de53d2278fecb8bbc262e - ADDED UI elements

adbc323036022513cf337be076fca8f978c71e6a - ADDED pageable url to person resource

3eabc5db7e762c29413d6bf4afc7e309e70de8ca - ADDED unit test cases for Person Service - REMOVED Spring Security

7cf5b66634e20c8e638a5000dab54163494cb80d - ADDED 1 Test case (getAllPersons) for PersonServiceImpl

e01dddea25526da3c98539fa10055bf7b1eb44f3 - UPDATED README.md

99f24a3da35ceebefa968ae5bd71f75553f11c9d - UPDATED README.md

3fd9e24a8be8e594426ca98207341405fb9bd60c - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

aed507fe3f5fb8c6c57afa23e58921068d711176 - UPDATED README.md with docker info/commands

4895288cf0110d6b26fdc7ea6fdfa4bba108a756 - UPDATED README.md

7975c511ef8ee8ccbf47bac7c55061aaa53f619f - README.md file linted

ec6fcc8000c218e4b3766a07941c881b4c71c7b2 - UPDATED README.md added Codacy badge

c03d4cfdb57fe57fc4aa5f16bde4289f25943e0e - Merge pull request #19 from Spring-Boot-Framework/dependabot/maven/org.apache.maven.plugins-maven-surefire-plugin-2.22.2

746ee73d5ba95adab85456b82463e21d04a78e77 - ADDED .gitignore again

e27b83a3846f96f9d9e02252f7d73f06310df14f - REMOVED target folder from being tracked

c81b7d7d7a7e713a6b070add9a166707a045f808 - UPDATED .gitignore

5b22c90b9b0e5c59ce3e58a14cabb0d216497f2d - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

65df8aa9b2feccc1c40e7239359992fe1e5bf872 - TRACKING .gitignore file in git

005aac36cae59ad8af95e54cbf6410a2d161a785 - UPDATED README.md added Travis CI, Codecov details

5b202b5ed6229d3072fd0f52ed64bf39fb6c18ff - UPDATED README.md codecov badge

dd4366a886fdf680f4011bcda6bd41c038506da7 - UPDATED pom.xml cobertura-maven-plugin, .travis.yml script

33b6ca7d3513ed1efd44695fd4e2d72b4e43eff8 - UPDATED .travis.yml added codecov.io

3579619855b753798960842f03271a889a1a7384 - ADDED TRAVIS CI Status Image to README.md

6e02eaa37879f4a354b6e93680a0daddc608d478 - ADDED pom dependency maven-surefire-plugin 2.19.1

488dd9e95a3eb7befb85eec6b23cd7443f7e1b8b - UPDATED .travis.yml

201b6a789220044c4a800abcf3727a63a68e89f0 - UPDATED .travis.yml oraclejdk8 to openjdk8

cb747f3b46be64faed27801d9adbe275502916ca - UPDATED .travis.yml file

05887d87dfb3a53fd40eab780478173af1e4356c - ADDED .travis.yml file

3c892125811a0e896c78703067df4754b3d95c6d - UPDATED README.md

78807e06792bdbbba5ae4143ef54be53bd6ef12e - DOWNGRADED pom swagger dependency from 2.10.5 to 2.9.2

4822db67da1a3bdf26a914520bbc0ae90450b14d - Merge pull request #17 from Spring-Boot-Framework/dependabot/maven/io.springfox-springfox-swagger2-2.10.5

d31f305794edfc54b257c3ab548aa77559d48d4a - Merge pull request #18 from Spring-Boot-Framework/dependabot/maven/io.springfox-springfox-swagger-ui-2.10.5

017b7f9ac4d61e9d07ce525a0eebd911712ca28f - ADDED OkHttp postman-echo getRequest example

d824a28b89b4e835d328e3f27d14b90a019549b8 - ADDED Application Settings Table

69b16192db64aa4019119f80905bce2a1d56c755 - FIXED swagger details in README.md

57ee6878aaeab2992589b2ef86ee81d8d9b578ce - ADDED updated postman collection

9b16b50a77bf918b15a107a43d673544262c4e0b - ADDED minor updates

137eec38734bc7c44c9a29bba097d1b7acba89ce - ADDED Shields.io badges

0bc2cbb91fb17edf32eb4bb1b3cd85fd493054c0 - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

70c0a964f76245bae72dc5e4eab7f1ce87f19244 - ADDED minor updates

96b6e2583c079c579575a20e31581d4f8fa03034 - UPDATED README.md

27f16550bde4c8e3ae3fb0ef2a2c95b519585f51 - Custom user and password added

bb2de15228a3e80c0d735ebfa12b6a74a35c7f59 - ADDED URL Whitelisting via AntMatchers

bfb5670079ddec562d2d846c6f7a98fe5012041e - UPDATED Readme.md

3cfb5999b0ddc021fe1805aff263e92bfc1a611e - Content Negotiation Completed

2fed25ba187652e29e69e00e2945e73417164e9a - Merge pull request #8 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.2.5.RELEASE

fb370d0d90eeb1eb4691b10ec0cf54999cb1a481 - Merge pull request #7 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.2.4.RELEASE

39e8df5357e93b8b1dfaad611b5f0d5f77057b3b - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

b3f0c54644fbca2aafa8ced11e9555acb41c101d - ADDED Dockerfile

312c81b79a7cfcb4211e51fe491713148d56bc79 - RENAMED package

5d8eda7faf76bfd5017c8aac8f0990bcbd0fdd4c - ADDED App Log

c7178ad39472e6646ba342992b9c9e4e9d743bc1 - Merge branch 'master' of https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template

f171e71a60acd22ee261c4f1aa0e398cc6751b51 - ADDED Flyway

7245996747056fdc9458be64805b80124d3a54b8 - Update README.md

90f5c9744ce798b5f77d97ce9a39875f180b5e95 - Update README.md

a1594d1a3130a445e3028db8dc9f7f608c2754e4 - UPDATED README.md

0b29898025475e08e307fc2095dd47e65ea4c4bc - README URL's updated

f7c08743b53b0d209a215d16bac9901e2d709fa9 - REMOVED BuiltWith getters, setters removed

844f3f580fd0a69744adeb44b56222ccf8234c19 - ADDED readme security details

aae89801fca1470891aecdcd3ea90f5af29efe6c - REMOVED log files

a9e63736b2b962bc1a44c798d3acdc5b02e41a31 - ADD Spring Security

c499bf3a14296cc493065d024e08849c1b76e3f5 - Content Negotiation Supported

cd504b47c4553e0660658061105e0b0b54c7e9e3 - person controller added

7f0ea988f8092271f1453f21b7c4fe6db4ae647a - Update README.md

a2be7282ea0f35ac6bd0eef7747768d525a452b2 - ADD Lombok Dependency

442e7b51f192881738fd04358f6b7cc2317a21ad - ADD BaseEntity model

b16a8c12c88650bb4be89341b3b4cc6fa44a9262 - UPDATE application.properties

0eececefd83b8c0eecd25af4134eba462625e59a - Update .gitignore

a0055b1a044817df7bc33e2a77f8cbab7d003aab - util added in code block

81f8372528986eadd6b17aa9716f2b68b599492e - Spring Boot Admin todo added

2aa6bfe5c3f0d3e87ce0fea3b42ced91bf9133ba - Content Negotiation todo added

2b61af7ab8ff395cd5958a36648a67527411016f - readme updated

f51483c34ae73cc8c022487606cac4bb5018aeb7 - bootstrap pagination added

ca9fb6ca62f762054d90fd2aa10705016f01281e - readme layout improved

0226bb03dcacb7b9ab84ab80f326a87c2cdf5a83 - Read.me package details added

55588cfce4f4b36272eabadd2d702bbccecd8cb4 - README.md package details added

39bba846e1e0466fe95dca80d443e895d92f4409 - prometheus added

7303b4e799b4f8f8ad3bd3c51026be893f611ea9 - Swagger Readme updated

9876e304ba572aeeb3c574088e0aa7861d8123d2 - swagger added

08bb0a76940038bb7486796d19fbbdac4a065f7f - Bootstrap CSS JS added

b4e37f8cbc2d1c0f622d8ed233109edc10fc08cb - README.md main.css added

2f1bf953ec5c0216add6f52263b11847f5ef4956 - README.md minor updates

66652403097d65955dbdadac8cf7a5d65ed22de6 - README.md reporting issues added

e0b5663aa82d8f411f1f7fc4f9ca0c0aedead68f - README Collection checklist

a8326f65b6a2b91d5a97700e02f8ec8350f81a74 - postman offline collection link added

fff1134e909a12a156d12324a8197cec02ed2aa8 - postman online collection added

55fa5740cbd6b61e9529a6b8744bcf92277ae176 - checklist added

06c74a5a3780c3649c02ca8e8b3f4fb5adcc0479 - Postman added

404d10811611091f80751e26a68ea22e3ae461e3 - DELETE added

107a4e7a545f0dc84ce8cf5a8c2c6f7cfa46db0e - GET POST PUT added

4432ac6be4aa5746bbd677d3ea50a45078f36850 - README.md modified

fb61707fe2b1ee664d4e92610d8ebf75a2288395 - project directoy expanded

e59cc0f974e447b3a46a1d775483fe69e233e162 - actator definition added

b51164ee29906a2da76a32ec988e183e51e030a7 - readme trivial removed

5b1f04a4103c49ffab1ff57e7b7ae0a8e9d4a55d - Readme running file added

3fc15abc18b6635aac3331b63f7c9f3040779e40 - Readme.md major pdate

e178593a84a3eb1f1a8dd6ede8f6d3572b5e7211 - actuator config java removed

3b296e5404f160b43d3fef2c5c9266562be02981 - actuator properties, css added

941159bedd3c09de818eec3d01be2d5b1dcac068 - README details added

57967d33f5f6eec651fa52c6f28685305cc5d4b8 - README Updated

35c324e78cf98f8ba1de3aa15ea0a9424adaa305 - README.md added

28ba64710d04b1e8cb2a8b81bba1b8f1d456410c - logger added

4e085f55712775c2eda9c52dd2559c157a0a95f2 - response headers person model added

6868d49e7fb61a60fb8d8e4f7b4c2bb739322f70 - index.html added

58d52bfde890c6276fd0c6325a2e6fb0d4139cdb - parameterized controller added

f97a1579abefdb3394de3e56d05390fc6bd697fc - actuator added

3344753b7e9293b30f16dbbcc8264fadab5127e2 - basic get controller added

62eb14a32f59d97784b4afc1ea827be27c9885e2 - favicon added

be6a0e856a2427134d5baf59c87fc000b8f4fa8d - banner added

d5d6cde5200b14f58c912bc0a1cbc0688bd1cb70 - database properties added

d5d1ca2e39a614636d702edee418ff5a8222a024 - initial commit

6a7def1fde94398222fcf070a86f8927d2c4ca1a - Merge pull request #1 from fossabot/master

1fa3ecc45ca5fefd224df889d9c304b0d73af70e - Add license scan report and status

5726eacfdf46b17b5fb19d074dd93ef60c4e9f7d - Merge pull request #4 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.2.1.RELEASE

513ffae3ef47005accebe7995852387c67995ada - Merge pull request #2 from Spring-Boot-Framework/dependabot/maven/io.springfox-springfox-swagger2-2.9.2

046b5417810914ecfa120ad2dc963d091dfafbf8 - Merge pull request #3 from Spring-Boot-Framework/dependabot/maven/io.springfox-springfox-swagger-ui-2.9.2

6644c4aff00fcd1b5db3a8b7e1b9030c1c09d69f - Bump springfox-swagger-ui from 2.7.0 to 2.9.2

55746d8bbeea8198e8d440d6652aa42367704755 - Bump springfox-swagger2 from 2.7.0 to 2.9.2

a441a716e399050562922788e738ff17455e650d - Bump spring-boot-starter-parent from 2.0.4.RELEASE to 2.2.1.RELEASE

0e8eae2b83daf4feebf1ef27fde3620b9f69dd76 - Bump spring-boot-starter-parent from 2.2.1.RELEASE to 2.2.4.RELEASE

a6e474b371aea69aa259fcc2f57116e6a7992025 - Bump spring-boot-starter-parent from 2.2.4.RELEASE to 2.2.5.RELEASE

4077ae38f4eadf384ddc1599f1809f8df5fb2274 - Merge pull request #12 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.3.0.RELEASE

acf934ff6f34914eb06b173537c12d55307104fe - Merge pull request #11 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.2.7.RELEASE

c78f7e9fb70c1b738c178e02e7ea5fdecee19d79 - Merge pull request #10 from Spring-Boot-Framework/dependabot/maven/com.google.guava-guava-29.0-jre

8c489469ac6aefbbb6322fec9c71944de12b5c4b - Merge pull request #9 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.2.6.RELEASE

47e763f06c8d722e2fc228abe5f0133446ee3f72 - Bump spring-boot-starter-parent from 2.2.5.RELEASE to 2.2.6.RELEASE

668af298d4ecb4c80ceeb6d1f2826682ed410824 - Bump guava from 28.2-jre to 29.0-jre

a84511312207ef5adda589df91663746cf19d267 - Bump spring-boot-starter-parent from 2.2.6.RELEASE to 2.2.7.RELEASE

e4dd6fa7b1f282a582f9bce2d31f3ba6a37f451c - Bump spring-boot-starter-parent from 2.2.7.RELEASE to 2.3.0.RELEASE

9b6797766dffef0ee896a8acb7a330c837e3d65d - Bump springfox-swagger-ui from 2.9.2 to 2.10.5

2cdb819331c87ccdd33a0f3faf7760c5b5c9fae6 - Bump springfox-swagger2 from 2.9.2 to 2.10.5

d415245a774f218f1ae16c915de60d51f104acb0 - Merge pull request #21 from Spring-Boot-Framework/dependabot/maven/org.json-json-20200518

ea6021461ef71b6e656c2d65fb5451749c424c03 - Bump json from 20190722 to 20200518

352c53b856c9099cae5085a7a5e4852cadc7d487 - Bump maven-surefire-plugin from 2.19.1 to 2.22.2

abc3561cb1b0db9e62106b01a8a53f907580d51b - Merge pull request #24 from Spring-Boot-Framework/dependabot/maven/com.squareup.okhttp3-okhttp-4.8.0

08752340e47b08c6e9c2f2f8d6fe85cac55cd351 - Bump okhttp from 4.7.2 to 4.8.0

c46fabae978cf3104ff0198a39704c5d08411d0d - Merge pull request #31 from Spring-Boot-Framework/circleci-project-setup

22b1c12a7cee7bdfbb37cea2fc35eefb1c5008e9 - Add .circleci/config.yml

019bd42b8be5f768714625192f8195747c91c937 - ADDED I18NConfig

ef75cb515d283cc5f264bf0982bbd760df5eceb2 - Commit before merge

3e8bc4644e50b052f0f43aea53e743ebce4fcf59 - Merge pull request #40 from Spring-Boot-Framework/add-license-1

cc5b472a64a146880099f78115e332b9a4551f85 - Update issue templates

a72f2276d832a9059836538d202f04bbb168a928 - Create LICENSE.md

63a477dfe41d8aa03104de3876d27b2db88956e5 - Bump okhttp from 4.8.0 to 4.9.0

dc39b0455a197c0c97c2338838fadcd8a0c40a59 - Bump bootstrap from 4.5.0 to 4.5.2

8ab0001dc2a2ffa435928713d7c3abb2267cdf7f - Bump thymeleaf-layout-dialect from 2.4.1 to 2.5.1

10d3949b0679a2403611ea6ee69e75a1d2db27fd - Merge pull request #45 from Spring-Boot-Framework/snyk-upgrade-528d8b8784cbfc2c884bb8d11544bae5

8d3b67625c58585bc2964300438d78ef2ca59f46 - Merge pull request #47 from Spring-Boot-Framework/dependabot/maven/org.apache.maven.plugins-maven-javadoc-plugin-3.2.0

d4ffaf619547eda4d131a6afdb345eba4a85a918 - Bump maven-javadoc-plugin from 3.0.0 to 3.2.0

8110c0c5a8ba07fc87df636385125d76b4252aa2 - ADDED API Resource Util, Renamed Packages

ef605cf1f4bbb52fa102b003c9dbe7f306c13fc4 - Bump bootstrap from 4.5.2 to 4.5.3

72aad23bd3f7ace891da36b1751469ec09b34fe3 - Bump dockerfile-maven-plugin from 1.4.0 to 1.4.13

3378c99b837ccf41497c302d9b43fa9c3220bf60 - Merge pull request #58 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.3.5.RELEASE

777c3898d23538a800f14f37fe22db1ce8f60c17 - Bump spring-boot-starter-parent from 2.3.4.RELEASE to 2.3.5.RELEASE

64bf5758a5a05ad19951049f6272283dfc5c68aa - Merge pull request #61 from Spring-Boot-Framework/dependabot/maven/org.json-json-20201115

829406b23229baa256315912baad806ef2aceb3a - Merge pull request #60 from Spring-Boot-Framework/dependabot/maven/org.springframework.boot-spring-boot-starter-parent-2.4.0

cf5570cfcececd643aaf4ad722f465bc5ca4d266 - Bump spring-boot-starter-parent from 2.3.5.RELEASE to 2.4.0

d9af1087745529cb9918f1929f37da6d207d6da0 - Bump json from 20200518 to 20201115

505ef9e7e2f63ae7523b2ece9b4c2d99adc19516 - Bump spring-boot-starter-parent from 2.3.5.RELEASE to 2.4.1

033d1a62709c56bada33084bc78ec8523ffbf290 - Bump hibernate-validator-annotation-processor

b7f8ae678239fe54a9a53c1c1fd50a442a64ca32 - Merge pull request #71 from Spring-Boot-Framework/snyk-upgrade-258cc6cde767eba0fa2725d0a84fcfb4

ccdde84d4b0ff93839fd21080a9bfeaeb156f150 - Merge pull request #69 from Spring-Boot-Framework/dependabot/maven/com.github.vladimir-bukhtoyarov-bucket4j-core-6.0.0

3358f8d1974281c283a6a03da6dabf9d410dd3e3 - Merge pull request #70 from Spring-Boot-Framework/dependabot/maven/org.hibernate-hibernate-validator-annotation-processor-7.0.0.Final

ae0117de89e0a60b04c20b5c8c63369bfba5023b - Bump hibernate-validator-annotation-processor

b4c6b37340f54d716faea27dbfcbb98f881463cf - Bump bucket4j-core from 4.10.0 to 6.0.0

fa28397c69812a637f66f76f32eb5c743f78c5c3 - Update README.md

27ea4bb28bff961e0048097a3cc5e55a89507a0f - Bump bootstrap from 4.5.3 to 4.6.0

69a36dfac4c3bcb8d88ad89f93a0c754e270b41b - Bump bucket4j-core from 6.0.0 to 6.0.1

f49d30b6cc8463e7ecd51e1830ca1d1a20b4693e - Bump spring-boot-starter-parent from 2.4.1 to 2.4.2

40996a97cd9cfcc2549e45e1f614d06aea4d91bb - Bump hibernate-validator-annotation-processor

567ede8908ca397481a184b19cb96b626a525b0a - Bump jquery from 3.5.1 to 3.6.0

dbecffc58f127d5abbead1371af7e704384d4f13 - Bump spring-boot-starter-parent from 2.4.2 to 2.4.3