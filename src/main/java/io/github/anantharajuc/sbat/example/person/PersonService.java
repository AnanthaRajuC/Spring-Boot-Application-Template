package io.github.anantharajuc.sbat.example.person;

import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.anantharajuc.sbat.core_backend.infra.exception.ResourceNotFoundException;
import lombok.AllArgsConstructor;

/**
 * In every method, {@code owner} restricts the request to the records that user created. {@code null} means no
 * restriction, see {@code PersonScope}. A record outside of the scope is reported as not found, which does not reveal
 * that it exists.
 */
@Service
@AllArgsConstructor
@Transactional(readOnly=true)
public class PersonService
{
	/** Cached pages of persons, cleared by every write. */
	private static final String CACHE = "persons";

	private final PersonRepository personRepository;

	@Cacheable(cacheNames=CACHE, key="{#owner, #pageable}")
	public Page<PersonResponse> findAll(String owner, Pageable pageable)
	{
		Page<Person> persons = owner == null ? personRepository.findAll(pageable) : personRepository.findByCreatedBy(owner, pageable);

		return persons.map(PersonResponse::from);
	}

	public PersonResponse findById(Long id, String owner)
	{
		return PersonResponse.from(require(id, owner));
	}

	@Transactional
	@CacheEvict(cacheNames=CACHE, allEntries=true)
	public PersonResponse create(PersonRequest request)
	{
		Person person = new Person();
		request.applyTo(person);

		return PersonResponse.from(personRepository.saveAndFlush(person));
	}

	@Transactional
	@CacheEvict(cacheNames=CACHE, allEntries=true)
	public PersonResponse update(Long id, PersonRequest request, String owner)
	{
		Person person = require(id, owner);
		request.applyTo(person);

		// Flush now, so that the response carries the new modification date and a duplicate value fails here.
		return PersonResponse.from(personRepository.saveAndFlush(person));
	}

	@Transactional
	@CacheEvict(cacheNames=CACHE, allEntries=true)
	public void delete(Long id, String owner)
	{
		personRepository.delete(require(id, owner));
	}

	private Person require(Long id, String owner)
	{
		return (owner == null ? personRepository.findById(id) : personRepository.findByIdAndCreatedBy(id, owner))
				.orElseThrow(() -> new ResourceNotFoundException("Person", "id", id));
	}
}
