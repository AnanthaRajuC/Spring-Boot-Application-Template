## Authentication

Spring Boot Application Template is built on top of Spring Security and adds e-mail verification, JWT access tokens with rotating refresh tokens, and login throttling.

* [Web UI vs. REST API](#web-ui-vs-rest-api)
* [Default accounts](#default-accounts)
* [Registration](#registration)
* [Email Verification](#email-verification)
* [Login](#login)
* [Forgotten and changed passwords](#forgotten-and-changed-passwords)
* [Refreshing the access token](#refreshing-the-access-token)
* [Logout](#logout)
* [Login throttling](#login-throttling)

### Web UI vs. REST API

There are two separate security setups:

| | Web UI (`/sbat/**` and the rest) | REST API (`/api/**`, `/rbac/**`, `/actuator/**`) |
|---|---|---|
| Login | Form login at `/sbat/login`, optional "remember me" (21 days) | `POST /api/v1/auth/login` returns a JWT, or HTTP Basic |
| State | HTTP session (10 minute timeout, one session per user: a new sign-in ends the earlier one) | Stateless: send `Authorization: Bearer <token>` on every request |
| CSRF protection | Enabled, Thymeleaf forms include the token automatically | Not needed: requests are authenticated by a header, not a cookie |
| Failure response | Redirect to the login page, or the `/403` page | `401 Unauthorized` / `403 Forbidden` |

### Default accounts

The Flyway migrations seed these accounts. They exist for local development: they can be used only when `sbat.security.demo-users-enabled` is `true`, which the `test` and `dev` profiles set. In every other profile, each of them that still has the password `password` is disabled at startup.

To create a real administrator, set `ADMIN_PASSWORD` (at least 12 characters) and optionally `ADMIN_USERNAME` and `ADMIN_EMAIL`. The account is created at startup if the username is not taken. An existing account is never changed, so changing `ADMIN_PASSWORD` later does not reset the password.

|     Username     | Password |     Role     |
|------------------|----------|--------------|
|`johndoe`         |`password`|`PERSON`      |
|`janedoe`         |`password`|`PERSON`      |
|`Admin1`          |`password`|`ADMIN`       |
|`Admin2`          |`password`|`ADMIN`       |
|`AdminTrainee1`   |`password`|`ADMINTRAINEE`|
|`AdminTrainee2`   |`password`|`ADMINTRAINEE`|

### Registration

Users register with a username, an e-mail address and a password. The account starts **disabled** and gets the `PERSON` role.

|                       URL                       | Method | Sample request body |
|-------------------------------------------------|--------|---------------------|
|`http://localhost:8080/api/v1/auth/signup`       | POST   | [JSON](#signup)     |

Validation: a valid e-mail address of plain ASCII characters, at most 255 (write an international domain in its `xn--` form), a username of 3 to 50 letters a-z, digits or `. _ @ + -`, and a password of at least 8 characters and at most 72 bytes, otherwise `400 Bad Request`. A username that is taken, reserved or belonged to a deleted user also gives `400`.

An e-mail address that already has an account is **not** reported: the answer is the same as for a successful sign-up, no account is created, and the owner of the address gets an e-mail saying so. Each client address may sign up, ask for a reset link or ask for the verification e-mail 10 times an hour in total.

##### <a id="signup">Signup -> /api/v1/auth/signup</a>
```json
{
    "username":"janesmith",
    "email":"jane.smith@example.com",
    "password":"a-strong-password"
}
```

### Email Verification

After sign-up an e-mail with a verification link is sent (see [SMTP](GETTING_STARTED.MD#smtp-for-account-verification-e-mails); [Mailtrap](https://mailtrap.io/) is the simplest way to test it). Opening the link enables the account. The link is valid for the number of minutes stored in the `verificationTokenValidity` application setting (10 by default). If it has expired, the unverified account is removed so the user can register again.

|                                          URL                        | Method |
|---------------------------------------------------------------------|--------|
|`http://localhost:8080/api/v1/auth/verification/{verification-token}`| GET    |

If the e-mail did not arrive, ask for a new link. It replaces the previous one. The answer is the same whether or not anything was sent, and one account gets at most one e-mail a minute (`sbat.account.email-cooldown`).

|                              URL                                 | Method | Body                        |
|------------------------------------------------------------------|--------|-----------------------------|
|`http://localhost:8080/api/v1/auth/verification/resend`           | POST   | `{"email":"jane@example.com"}` |

An hourly job removes accounts that were never verified, 24 hours after their link expired (`sbat.account.unverified-retention`), so the username and address can be registered again. It also deletes expired refresh and password reset tokens.

### Login

|                       URL                       | Method | Sample request body |
|-------------------------------------------------|--------|---------------------|
|`http://localhost:8080/api/v1/auth/login`        | POST   | [JSON](#login)      |

##### <a id="login">Login -> /api/v1/auth/login</a>
```json
{
    "username":"johndoe",
    "password":"password"
}
```

Response:

```json
{
    "authenticationToken": "eyJhbGciOiJSUzI1NiJ9...",
    "refreshToken": "3d0ca7a8-04c5-4bb2-8fe4-0e26b06c6ef1",
    "expiresAt": "2026-10-01T10:24:59Z",
    "username": "johndoe"
}
```

*	`authenticationToken` is an RS256 signed JWT. Send it as `Authorization: Bearer <authenticationToken>`. It is valid for the number of seconds stored in the `jwtExpirationTime` application setting (300 by default); `expiresAt` is that moment. Only tokens issued under `sbat.security.jwt.issuer` (the application name by default) are accepted.
*	`refreshToken` is used to get a new access token without sending the password again.

Wrong credentials, a disabled (unverified) account or a blocked client all give `401 Unauthorized`. A disabled account answers exactly like a wrong password.

### Forgotten and changed passwords

In the web UI, "Forgot your password?" on the login page sends the link, and the profile page changes the password. The API has the same:

| URL | Method | Body | Who |
|-----|--------|------|-----|
|`/api/v1/auth/password/forgot` | POST | `{"email":"..."}` | anyone |
|`/api/v1/auth/password/reset`  | POST | `{"token":"...","newPassword":"..."}` | holder of the mailed token |
|`/api/v1/user/password`        | POST | `{"currentPassword":"...","newPassword":"..."}` | the signed in user |

*	`forgot` always answers the same, so it does not reveal which addresses are registered. Only active accounts get an e-mail.
*	A reset link works once, for 30 minutes (`sbat.account.password-reset-validity`). Only a hash of its token is stored.
*	A wrong current password is throttled like a failed login, per account.
*	A new password removes the account's refresh tokens and remember-me cookies, ends its other web sessions and makes access tokens issued before it invalid, so API clients sign in again.

### Refreshing the access token

|                       URL                       | Method | Sample request body     |
|-------------------------------------------------|--------|-------------------------|
|`http://localhost:8080/api/v1/auth/refresh/token`| POST   | [JSON](#refresh-token)  |

##### <a id="refresh-token">Refresh Token -> /api/v1/auth/refresh/token</a>
```json
{
    "token":"3d0ca7a8-04c5-4bb2-8fe4-0e26b06c6ef1"
}
```

The response has the same shape as the login response.

*	The new access token is always issued for the user the refresh token belongs to. `username` may be sent as well; if it doesn't match the token's owner the request is rejected.
*	Refresh tokens are **single use**: every refresh returns a new refresh token and the old one stops working, also when several requests use it at once.
*	The database holds only a hash of each refresh and verification token.
*	Refresh tokens expire after `sbat.security.refresh-token-validity` (7 days by default). After that the user has to log in again.

### Logout

Deletes a refresh token so it can no longer be used. The access token stays valid until it expires (5 minutes by default), so keep its lifetime short. Disabling or deleting an account, changing its roles and changing its password take effect on the next request.

|                       URL                       | Method |
|-------------------------------------------------|--------|
|`http://localhost:8080/api/v1/auth/logout`       | POST   |

```json
{
    "token":"3d0ca7a8-04c5-4bb2-8fe4-0e26b06c6ef1",
    "username":"johndoe"
}
```

In the web UI, the logout button in the user menu ends the session and removes the remember-me cookie.

### Login throttling

Failed logins are counted for the web form, HTTP Basic and the API login, in two ways:

*	per client address **and username**: after 5 failures (`sbat.security.max-login-attempts`) that address can no longer try that username;
*	per client address over all usernames: after 25 failures (`sbat.security.max-login-attempts-per-address`) the address is blocked altogether.

A block lasts 15 minutes from the last failure (`sbat.security.login-block-duration`); even correct credentials are refused meanwhile. A successful login clears only the count for its own username, so signing in to one account gives no new guesses at another. Accounts are never locked for everyone, which would let a stranger lock you out.

Requests sent all at once get no more password checks than requests sent one by one: a check is reserved before it starts. A password that proved right in the last 5 minutes does not wait for a free check, so a busy HTTP Basic client is not slowed down.

The counts are kept in memory, see [running more than one instance](DEPLOYMENT.md#running-more-than-one-instance).

The client IP is the connection's remote address. Behind a reverse proxy, set `FORWARD_HEADERS_STRATEGY` so the address from `X-Forwarded-For` is used; without it the header is ignored, so clients cannot spoof it.

Refer to `io.github.anantharajuc.sbat.core_backend.security.user.authentication.LoginAttemptService`.
