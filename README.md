<!--
*** Thanks for checking out Spring Boot Application Template. If you have a suggestion
*** that would make this better, please fork the repo and create a pull request
*** or simply open an issue with the tag "enhancement".
*** Thanks again!
-->
# Spring Boot Application Template/Starter-Project [![Build](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/actions/workflows/build.yml/badge.svg)](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/actions/workflows/build.yml)

The only thing better than a Maven archetype is a repo you can fork with everything already setup to speed up the creation of new Spring Boot based Web applications, just fork-and-code.

This repository contains a **recipe/scaffolding** for bootstrapping a **Monolithic Web Application** with the features & Technology stack listed below. Delete the sample code (or keep it.) and add your own, you’re good to go.

Essentially it's a simple on-demand application backend for rapid prototyping.

**Documentation:** [anantharajuc.github.io/Spring_Boot_Starter_Template](https://anantharajuc.github.io/Spring_Boot_Starter_Template/) · [documents/](documents/) · Swagger UI at `/swagger-ui.html` when running.

Features include but not limited to:

- **Spring Boot 4.1 on Java 21** with Spring Security 7, Spring Data JPA, Flyway (H2 and MySQL) and Thymeleaf with Bootstrap 5
- [Authentication](documents/AUTHENTICATION.MD): form login with remember-me and CSRF protection for the web UI; RS256 JWT access tokens with rotating, single-use refresh tokens for the REST API; sign-up with e-mail verification; login throttling
- [User Roles](documents/USER_ROLES.MD): role and permission based access control, RBAC user management API
- [API](documents/API.md): rate limiting per API key, HATEOAS links, RFC 9457 problem details, OpenAPI 3 / Swagger UI
- [User Profiles](documents/USER_PROFILES.MD)
- [Internationalization (i18n)](documents/INTERNATIONALIZATION.MD), dark mode
- Actuator with Prometheus metrics, [Docker](documents/DOCKER.md) image and Compose setup, GitHub Actions CI, integration tests, JaCoCo coverage

<div align="center">

[![Gitter](https://badges.gitter.im/spring-boot-application-template/community.svg)](https://gitter.im/spring-boot-application-template/community?utm_source=badge&utm_medium=badge&utm_campaign=pr-badge)
</div>

<div align="center">

[![contributions welcome](https://img.shields.io/badge/contributions-welcome-brightgreen?logo=github)](CODE_OF_CONDUCT.md) [![Tweet](https://img.shields.io/twitter/url/http/shields.io.svg?style=social)](https://twitter.com/intent/tweet?text=Checkout+this+recipe+for+bootstrapping+a+%40springboot+based+monolithic+web+application&url=https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template&hashtags=SpringBoot) [![Twitter Follow](https://img.shields.io/twitter/follow/anantharajuc?label=follow%20me&style=social)](https://twitter.com/anantharajuc)
</div>

<div align="center">
  <sub>Built with ❤︎ by <a href="https://twitter.com/anantharajuc">Anantha Raju C</a> and <a href="https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/graphs/contributors">contributors</a>
</div>

</br>

<p align="center">
	<a href="https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/blob/master/README.md#spring-boot-application-templatestarter-project-"><strong>Explore the docs »</strong></a>
	<br />
	<br />
	<a href="https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/issues">Report Bug</a>
	·
	<a href="https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/issues">Request Feature</a>
</p>

<!-- PROJECT SHIELDS -->
<!--
*** I'm using markdown "reference style" links for readability.
*** Reference links are enclosed in brackets [ ] instead of parentheses ( ).
-->

|     Service     | Badge | Badge | Badge | Badge | Badge |
|-----------------|-------|-------|-------|-------|-------|
|  **GitHub**     |[![GitHub last commit](https://img.shields.io/github/last-commit/anantharajuc/Spring-Boot-Application-Template)](https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/commits/master)|[![GitHub pull requests](https://img.shields.io/github/issues-pr-raw/Spring-Boot-Framework/Spring-Boot-Application-Template)](https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/pulls)|[![GitHub issues](https://img.shields.io/github/issues/Spring-Boot-Framework/Spring-Boot-Application-Template)](https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/issues)|[![GitHub forks](https://img.shields.io/github/forks/Spring-Boot-Framework/Spring-Boot-Application-Template)](https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/network)|[![GitHub stars](https://img.shields.io/github/stars/Spring-Boot-Framework/Spring-Boot-Application-Template)](https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template/stargazers)|
|  **GitHub**     |![GitHub repo size](https://img.shields.io/github/repo-size/Spring-Boot-Framework/Spring-Boot-Application-Template)|![GitHub top language](https://img.shields.io/github/languages/top/Spring-Boot-Framework/Spring-Boot-Application-Template.svg)|![GitHub code size in bytes](https://img.shields.io/github/languages/code-size/Spring-Boot-Framework/Spring-Boot-Application-Template)|![GitHub tag (latest SemVer)](https://img.shields.io/github/tag/Spring-Boot-Framework/Spring-Boot-Application-Template.svg)|![GitHub language count](https://img.shields.io/github/languages/count/Spring-Boot-Framework/Spring-Boot-Application-Template)|
|**Build/Quality**|[![Spring-Boot-Framework](https://circleci.com/gh/AnanthaRajuC/Spring-Boot-Application-Template.svg?style=svg)](https://circleci.com/gh/Spring-Boot-Framework/Spring-Boot-Application-Template)|[![Build](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/actions/workflows/build.yml/badge.svg)](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/actions/workflows/build.yml)|[![Codacy Badge](https://app.codacy.com/project/badge/Grade/4bc5385252064f0e908f445b1eba184b)](https://www.codacy.com/gh/Spring-Boot-Framework/Spring-Boot-Application-Template?utm_source=github.com&amp;utm_medium=referral&amp;utm_content=Spring-Boot-Framework/Spring-Boot-Application-Template&amp;utm_campaign=Badge_Grade)|[![codecov](https://codecov.io/gh/Spring-Boot-Framework/Spring-Boot-Application-Template/branch/master/graph/badge.svg)](https://codecov.io/gh/Spring-Boot-Framework/Spring-Boot-Application-Template)|[![Quality Gate Status](https://sonarcloud.io/api/project_badges/measure?project=Spring-Boot-Framework_Spring-Boot-Application-Template&metric=alert_status)](https://sonarcloud.io/dashboard?id=Spring-Boot-Framework_Spring-Boot-Application-Template)|
|  **Others**     |[![Open Source Helpers](https://www.codetriage.com/spring-boot-framework/spring-boot-application-template/badges/users.svg)](https://www.codetriage.com/spring-boot-framework/spring-boot-application-template)|[![Run in Postman](https://run.pstmn.io/button.svg)](https://app.getpostman.com/run-collection/485bb945b088c6fd471e)|[![Gitpod ready-to-code](https://img.shields.io/badge/Gitpod-ready--to--code-blue?logo=gitpod)](https://gitpod.io/#https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template)|[![FOSSA Status](https://app.fossa.io/api/projects/git%2Bgithub.com%2FSpring-Boot-Framework%2FSpring-Boot-Application-Template.svg?type=shield)](https://app.fossa.io/projects/git%2Bgithub.com%2FSpring-Boot-Framework%2FSpring-Boot-Application-Template?ref=badge_shield)|[![Contributor Covenant](https://img.shields.io/badge/Contributor%20Covenant-v2.0%20adopted-ff69b4.svg)](CODE_OF_CONDUCT.md)|
|    **Tech**     |![License](https://img.shields.io/badge/license-MIT-blue.svg)|![Material](https://img.shields.io/badge/Material%20Design-UI-orange.svg)|![Bootstrap](https://img.shields.io/badge/Bootstrap-v5.3-yellowgreen.svg)|![Java](https://img.shields.io/badge/Java-21-orange.svg) ![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.1-brightgreen.svg)|[![Average time to resolve an issue](http://isitmaintained.com/badge/resolution/Spring-Boot-Framework/Spring-Boot-Application-Template.svg)](http://isitmaintained.com/project/Spring-Boot-Framework/Spring-Boot-Application-Template "Average time to resolve an issue")|
| **Docker**      |![Docker](https://img.shields.io/badge/Docker-multi--stage-blue.svg)|![Docker Compose](https://img.shields.io/badge/Compose-MySQL%208.4-blue.svg)|
| **Security**    |[![Known Vulnerabilities](https://snyk.io/test/github/Spring-Boot-Framework/Spring-Boot-Application-Template/badge.svg)](https://snyk.io/test/github/Spring-Boot-Framework/Spring-Boot-Application-Template)|

## Important Note: This project's new milestone is to release version 1, so stay tuned.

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

### Using the API

```bash
# 1. Login: returns a short lived access token and a single use refresh token
curl -s -X POST localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
     -d '{"username":"Admin1","password":"password"}'

# 2. Call the API with the access token (the person APIs are also rate limited per X-api-key)
curl -s localhost:8080/api/v1/persons -H "Authorization: Bearer $ACCESS_TOKEN" -H 'X-api-key: FX001-demo'

# 3. Exchange the refresh token for a new pair; the old refresh token stops working
curl -s -X POST localhost:8080/api/v1/auth/refresh/token -H 'Content-Type: application/json' \
     -d "{\"token\":\"$REFRESH_TOKEN\"}"
```

### Configuration

Common settings live in `src/main/resources/application.properties`; the `dev`, `qa`, `staging` and `production`
profiles use MySQL and only override what differs. Everything environment specific is read from environment
variables, or from a git-ignored `.env` file (see [`.env.example`](.env.example)).

| Variable | Purpose |
|----------|---------|
| `SPRING_PROFILES_ACTIVE` | `test` (default, H2), `dev`, `qa`, `staging`, `production` |
| `DB_HOST`, `DB_PORT`, `DB_DATABASE`, `DB_USERNAME`, `DB_PASSWORD` | MySQL connection |
| `JWT_KEY_STORE`, `JWT_KEY_STORE_PASSWORD`, `JWT_KEY_ALIAS` | RSA key used to sign access tokens. **Required in production**: without it a throw-away key is generated at startup and tokens stop working on restart |
| `REMEMBER_ME_KEY` | Secret for remember-me cookies, random per start when unset |
| `ADMIN_PASSWORD`, `ADMIN_USERNAME`, `ADMIN_EMAIL` | Administrator created at startup if it does not exist yet. Password of at least 12 characters; username defaults to `admin` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP server for sign-up verification e-mails |
| `BASE_URL` | Public URL used in verification links |
| `FORWARD_HEADERS_STRATEGY` | Set to `native` or `framework` when running behind a reverse proxy |

Create a JWT signing key store (keep it out of the repository):

```bash
mkdir -p secrets
keytool -genkeypair -alias sbat -keyalg RSA -keysize 2048 -validity 3650 \
        -storetype PKCS12 -keystore secrets/jwt.p12 -dname "CN=sbat"
```

> **Security note:** earlier versions of this repository committed a JWT key store (`redditclone.jks`) and an SSL key store, with their passwords. Both have been removed, but they remain in the Git history: if you deployed an earlier version, generate new keys as shown above and never reuse those files.

### Docker

To try the application, use `compose.local.yml` as in [Quick start](#quick-start). To deploy it, `docker-compose.yml` runs the production profile and needs your own secrets, plus the key store described above:

```bash
export DB_PASSWORD=... DB_ROOT_PASSWORD=... JWT_KEY_STORE_PASSWORD=... REMEMBER_ME_KEY=$(openssl rand -base64 32)
export ADMIN_PASSWORD=...   # at least 12 characters, log in as "admin"
docker compose up --build     # MySQL 8.4 + the application in the production profile
```

<!-- APPLICATION SCREENSHOTS -->
## Application screenshots

[![Home](documents/images/app-ui/home.PNG)](documents/images/app-ui/home.PNG)

**More [Screenshots](documents/SCREENSHOTS.md)**

## Details

- [Technology stack & other Open-source libraries](documents/TECHNOLOGY_STACK.MD)  
- [Technical Functionalities and To-Do](documents/TECHNICAL_FUNCTIONALITIES.MD)  
- [Online documentation](https://anantharajuc.github.io/Spring_Boot_Starter_Template/)  
- [Getting Started](documents/GETTING_STARTED.MD)  
- [Architecture](documents/ARCHITECTURE.md) 
- [Installation](documents/INSTALLATION.MD)  
- [Deployment](documents/DEPLOYMENT.md)  
- [Authentication & Security](documents/AUTHENTICATION.MD)  
- [User Roles](documents/USER_ROLES.MD)  
- [Docker](documents/DOCKER.md)  
- [Testing API](documents/TESTING.MD)  
- [Changelog](documents/CHANGELOG.md) 
- [Code Coverage](documents/CODE_COVERAGE.MD) 
- [Documentation](documents/DOCUMENTATION.MD) 

## Reporting Issues/Suggest Improvements

This Project uses GitHub's integrated issue tracking system to record bugs and feature requests. If you want to raise an issue, please follow the recommendations below:

* 	Before you log a bug, please [search the issue tracker](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/search?type=Issues) to see if someone has already reported the problem.
* 	If the issue doesn't already exist, [create a new issue](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/issues/new)
* 	Please provide as much information as possible with the issue report.
* 	If you need to paste code, or include a stack trace use Markdown +++```+++ escapes before and after your text.

<!-- CONTRIBUTING -->
## Contributing

Contributions are what make the open source community such an amazing place to be learn, inspire, and create. Any contributions you make are **greatly appreciated**.

Kindly refer to [CONTRIBUTING.md](/CONTRIBUTING.md) for important **Pull Request Process** details

1. In the top-right corner of this page, click **Fork**.

2. Clone a copy of your fork on your local, replacing *YOUR-USERNAME* with your Github username.

   `git clone https://github.com/YOUR-USERNAME/Spring-Boot-Application-Template.git`

3. **Create a branch**: 

   `git checkout -b <my-new-feature-or-fix>`

4. **Make necessary changes and commit those changes**:

   `git add .`

   `git commit -m "new feature or fix"`

5. **Push changes**, replacing `<add-your-branch-name>` with the name of the branch you created earlier at step #3. :

   `git push origin <add-your-branch-name>`

6. Submit your changes for review. Go to your repository on GitHub, you'll see a **Compare & pull request** button. Click on that button. Now submit the pull request.

That's it! Soon I'll be merging your changes into the master branch of this project. You will get a notification email once the changes have been merged. Thank you for your contribution.

Kindly follow [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) to create an explicit commit history. Kindly prefix the commit message with one of the following type's.

**build**   : Changes that affect the build system or external dependencies (example scopes: gulp, broccoli, npm)  
**ci**      : Changes to our CI configuration files and scripts (example scopes: GitHub Actions, Dependabot)  
**docs**    : Documentation only changes  
**feat**    : A new feature  
**fix**     : A bug fix  
**perf**    : A code change that improves performance  
**refactor**: A code change that neither fixes a bug nor adds a feature  
**style**   : Changes that do not affect the meaning of the code (white-space, formatting, missing semi-colons, etc)  
**test**    : Adding missing tests or correcting existing tests  

## License

Distributed under the MIT License. See [LICENSE.md](/LICENSE.md) for more information.

## FOSSA third-party code, license compliance and vulnerabilities

[![FOSSA Status](https://app.fossa.io/api/projects/git%2Bgithub.com%2FSpring-Boot-Framework%2FSpring-Boot-Application-Template.svg?type=large)](https://app.fossa.io/projects/git%2Bgithub.com%2FSpring-Boot-Framework%2FSpring-Boot-Application-Template?ref=badge_large)

## The End

In the end, I hope you enjoyed the application and find it useful, as I did when I was developing it to create a Spring Boot web application template with good/convenient practices for rapid prototyping. 

If you would like to enhance, please: 

* 	**Open PRs**, 
* 	Give **feedback**, 
* 	Add **new suggestions**, and
*	Finally, give it a 🌟.

* Happy Coding ...* 🙂

<!-- CONTACT -->
## Contact

Anantha Raju C - [@anantharajuc](https://twitter.com/anantharajuc) - arcswdev@gmail.com

Project Link: [https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template](https://github.com/Spring-Boot-Framework/Spring-Boot-Application-Template)
