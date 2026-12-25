package io.github.anantharajuc.sbat.example.person;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.server.RepresentationModelAssembler;
import org.springframework.stereotype.Component;

/**
 * Adds the HATEOAS links to a person.
 */
@Component
public class PersonModelAssembler implements RepresentationModelAssembler<PersonResponse, EntityModel<PersonResponse>>
{
	@Override
	public EntityModel<PersonResponse> toModel(PersonResponse person)
	{
		return EntityModel.of(person,
				linkTo(methodOn(PersonController.class).findById(person.id(), null)).withSelfRel(),
				linkTo(PersonController.class).withRel("persons"));
	}
}
