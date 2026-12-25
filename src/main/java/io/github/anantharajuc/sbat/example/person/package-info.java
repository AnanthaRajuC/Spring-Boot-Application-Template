/**
 * Sample feature: people and their addresses. Use it as the pattern for your own features, then delete this package.
 * <ul>
 * <li>{@code PersonController} (REST) and {@code PersonPageController} (web pages) handle HTTP only.</li>
 * <li>{@code PersonService} holds the transactions, the caching and the ownership rules.</li>
 * <li>{@code PersonRequest} and {@code PersonResponse} are what goes over the wire. The entities never leave the
 * service, so a client cannot set or read a column that is not listed there.</li>
 * </ul>
 * Outside this package the example consists of the {@code example_*} tables, the {@code PERSON_*} permissions, the
 * {@code listPersons*} templates with their navigation links, and the rate limiting path.
 */
package io.github.anantharajuc.sbat.example.person;
