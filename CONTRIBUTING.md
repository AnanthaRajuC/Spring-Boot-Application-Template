# Contributing

Thank you for helping. Bug reports, fixes, documentation and small features are all welcome, and so is telling us where
you got stuck while using the template.

## Where to start

* Issues labelled [good first issue](https://github.com/AnanthaRajuC/Spring-Boot-Application-Template/labels/good%20first%20issue) are small and self-contained.
* For anything bigger, open an issue first, so that we can agree on the approach before you write it.

This is a template that people copy and then own. A change that most of them would have to delete is unlikely to be
accepted, however good it is.

## Working on the code

You need Java 21, or the [dev container](.devcontainer/devcontainer.json).

```bash
./mvnw spring-boot:run   # http://localhost:8080
./mvnw verify            # all tests and the coverage report
```

[Architecture](documents/ARCHITECTURE.md) explains the layout. The
[person example](src/main/java/io/github/anantharajuc/sbat/example/person/) shows the style to follow.

## Pull requests

1. Fork the repository and branch from `master`.
2. Add a test for the behaviour you change.
3. Update the documentation and [changelog](documents/CHANGELOG.md) when users will notice the change.
4. Never edit a database migration that is already on `master`, add a new one. Add it for H2, MySQL and PostgreSQL, with the same version number. [Add your own feature](documents/ADD_A_FEATURE.md) shows the whole pattern.
5. Use [Conventional Commits](https://www.conventionalcommits.org/en/v1.0.0/) messages, such as `fix:`, `feat:` or `docs:`.

Please follow the [code of conduct](CODE_OF_CONDUCT.md). Report security problems privately by e-mail to
arcswdev@gmail.com, not in a public issue.
