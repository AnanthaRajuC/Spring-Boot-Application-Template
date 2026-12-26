## User Roles

Each user has one or more **roles**, and every role grants **permissions**. Endpoints check either or both, using Spring Security's `@PreAuthorize` and the URL rules in `ApplicationSecurityConfiguration`. Permissions follow a CRUD (create, read, update, delete) scheme per resource.

Roles and permissions are read from the database on every request, also for JWT authenticated requests, so a change takes effect immediately without issuing new tokens.

### Seeded users, roles and permissions

They work only in the local `test` (default) and `dev` profiles. Everywhere else they are disabled at startup. See [default accounts](AUTHENTICATION.MD).

|     Username     | Password |     Role       |                      Permissions                                          |
|------------------|----------|----------------|---------------------------------------------------------------------------|
|`johndoe`         |`password`|`ROLE_PERSON`   |`PERSON_CREATE`, `PERSON_READ`, `PERSON_UPDATE`, `PERSON_DELETE`           |
|`janedoe`         |`password`|`ROLE_PERSON`   |`PERSON_CREATE`, `PERSON_READ`, `PERSON_UPDATE`, `PERSON_DELETE`           |
|`Admin1`          |`password`|`ROLE_ADMIN`    |`PERSON_CREATE`, `PERSON_READ`, `PERSON_UPDATE`, `PERSON_DELETE`, `RBAC_USER_CREATE`, `RBAC_USER_READ`|
|`Admin2`          |`password`|`ROLE_ADMIN`    |`PERSON_CREATE`, `PERSON_READ`, `PERSON_UPDATE`, `PERSON_DELETE`, `RBAC_USER_CREATE`, `RBAC_USER_READ`|
|`AdminTrainee1`   |`password`|`ROLE_ADMINTRAINEE`|`PERSON_READ`, `RBAC_USER_CREATE`                                       |
|`AdminTrainee2`   |`password`|`ROLE_ADMINTRAINEE`|`PERSON_READ`, `RBAC_USER_CREATE`                                       |

Self-registered users get `ROLE_PERSON`.

### Person URLs

Every request to `/api/v1/persons/**` needs the permission shown, and is [rate limited](API.md#api-rate-limiting).

|                    URL                        |  Method |  Requires        | Remarks |
|-----------------------------------------------|---------|------------------|---------|
|`http://localhost:8080/api/v1/persons`         | GET     | `PERSON_READ`    | Paged: `?page=0&size=10&sort=createdDate,desc` |
|`http://localhost:8080/api/v1/persons`         | POST    | `PERSON_CREATE`  | [JSON](#personcreate), returns `201 Created` |
|`http://localhost:8080/api/v1/persons/{id}`    | GET     | `PERSON_READ`    |         |
|`http://localhost:8080/api/v1/persons/{id}`    | PUT     | `PERSON_UPDATE`  | [JSON](#personcreate), replaces the person: omitted fields are cleared |
|`http://localhost:8080/api/v1/persons/{id}`    | DELETE  | `PERSON_DELETE`  | returns `204 No Content` |

The permission decides what a user may do, the role decides to which records:

|        Role          |       Reads          |      Changes       |
|----------------------|----------------------|--------------------|
| `ROLE_ADMIN`         | every person         | every person       |
| `ROLE_ADMINTRAINEE`  | every person         | only their own     |
| any other            | only their own       | only their own     |

"Their own" means the records the user created. A record outside of that scope is answered with `404 Not Found`. With the seeded permissions, trainees can only read.

Responses use [HATEOAS](https://en.wikipedia.org/wiki/HATEOAS) links (`self`, `persons`).

### User URLs

|                          URL                                     |  Method |  Requires                              |
|------------------------------------------------------------------|---------|----------------------------------------|
|`http://localhost:8080/api/v1/user/username/{username}`           | GET     | Only the user's own `{username}`       |

### RBAC user management URLs

For users with the **ADMIN** role only. Responses never include password hashes.

|                          URL                                     |  Method |  Remarks                               | Sample request body |
|------------------------------------------------------------------|---------|----------------------------------------|---------------------|
|`http://localhost:8080/rbac/user`                                 | GET     | List users with their roles, 100 a page (`page`, `size`), total in `X-Total-Count` | |
|`http://localhost:8080/rbac/user/{username}`                      | GET     | Get one user                           |                     |
|`http://localhost:8080/rbac/user`                                 | POST    | Create a user, returns `201 Created`   | [JSON](#rbacusercreate) |
|`http://localhost:8080/rbac/user/{username}`                      | DELETE  | Delete a user                          |                     |

When creating a user, roles are referenced by name. A role that doesn't exist yet is created: with the permissions listed in the request, or, when none are listed, with `<RESOURCE>_CREATE`, `_READ`, `_UPDATE` and `_DELETE` derived from the role name (`ROLE_COURSE` gets `COURSE_CREATE`, ...). The password needs at least 8 characters and is stored as a BCrypt hash. Deleting a user ends their sessions, and their username cannot be used again.

### Sample request bodies

##### <a id="personcreate">Create or update a person -> /api/v1/persons</a>
```json
{
	"name": "Jane Howell",
	"username": "janejane",
	"phone": 9191919191,
	"emailPrimary": "jane1.howell@gmail.com",
	"emailSecondary": "jane2.howell@gmail.com",
	"gender": "FEMALE",
	"dob": "1990-12-25",
	"address": {
		"street": "Jane Plains",
		"suite": "Suite 779",
		"city": "Wisokyburghh",
		"zipcode": "90565-7771",
		"geo": {
			"lat": "-43.9589",
			"lng": "-34.4628"
		}
	}
}
```

`name`, `username`, `phone`, `emailPrimary`, `gender` and `dob` are required. A `username`, `phone` or `emailPrimary` that another person already has is answered with `409 Conflict`. The response adds `id`, `age`, `adult`, `owner` and the timestamps.

##### <a id="rbacusercreate">Create a user -> /rbac/user</a>
```json
{
	"username": "trainer1",
	"email": "trainer1@example.com",
	"password": "a-strong-password",
	"enabled": true,
	"accountNonExpired": true,
	"accountNonLocked": true,
	"credentialsNonExpired": true,
	"roles": [
		{ "name": "ROLE_PERSON" },
		{ "name": "ROLE_COURSE" }
	]
}
```
