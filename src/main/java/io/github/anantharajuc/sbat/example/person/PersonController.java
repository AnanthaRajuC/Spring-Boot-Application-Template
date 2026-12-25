package io.github.anantharajuc.sbat.example.person;

import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedResourcesAssembler;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.IanaLinkRelations;
import org.springframework.hateoas.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.anantharajuc.sbat.core_backend.api.ResourcePaths;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;

@RestController
@RequestMapping(ResourcePaths.Person.V1.ROOT)
@Tag(name="Persons")
@AllArgsConstructor
public class PersonController
{
	private final PersonService personService;
	private final PersonModelAssembler assembler;

	@GetMapping
	@PreAuthorize("hasAuthority('PERSON_READ')")
	@Operation(summary="List persons", description="Paged. Administrators and trainees see every person, other users the ones they created.")
	public PagedModel<EntityModel<PersonResponse>> findAll(@ParameterObject @PageableDefault(sort="id") Pageable pageable,
			@Parameter(hidden=true) PagedResourcesAssembler<PersonResponse> pagedAssembler, Authentication authentication)
	{
		return pagedAssembler.toModel(personService.findAll(PersonScope.readableBy(authentication), pageable), assembler);
	}

	@GetMapping(ResourcePaths.ID)
	@PreAuthorize("hasAuthority('PERSON_READ')")
	@Operation(summary="Find a person")
	public EntityModel<PersonResponse> findById(@PathVariable Long id, Authentication authentication)
	{
		return assembler.toModel(personService.findById(id, PersonScope.readableBy(authentication)));
	}

	@PostMapping
	@PreAuthorize("hasAuthority('PERSON_CREATE')")
	@Operation(summary="Add a person")
	public ResponseEntity<EntityModel<PersonResponse>> create(@Valid @RequestBody PersonRequest request)
	{
		EntityModel<PersonResponse> person = assembler.toModel(personService.create(request));

		return ResponseEntity.created(person.getRequiredLink(IanaLinkRelations.SELF).toUri()).body(person);
	}

	@PutMapping(ResourcePaths.ID)
	@PreAuthorize("hasAuthority('PERSON_UPDATE')")
	@Operation(summary="Replace a person")
	public EntityModel<PersonResponse> update(@PathVariable Long id, @Valid @RequestBody PersonRequest request, Authentication authentication)
	{
		return assembler.toModel(personService.update(id, request, PersonScope.writableBy(authentication)));
	}

	@DeleteMapping(ResourcePaths.ID)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@PreAuthorize("hasAuthority('PERSON_DELETE')")
	@Operation(summary="Delete a person")
	public void delete(@PathVariable Long id, Authentication authentication)
	{
		personService.delete(id, PersonScope.writableBy(authentication));
	}
}
