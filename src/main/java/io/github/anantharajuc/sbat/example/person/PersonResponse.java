package io.github.anantharajuc.sbat.example.person;

import java.time.Instant;
import java.time.LocalDate;
import java.time.Period;

import org.springframework.hateoas.server.core.Relation;

/**
 * A person as the API returns it.
 *
 * @param owner the user who created the record
 */
@Relation(collectionRelation="persons", itemRelation="person")
public record PersonResponse(
		Long id,
		String name,
		String username,
		Long phone,
		String emailPrimary,
		String emailSecondary,
		Gender gender,
		LocalDate dob,
		Integer age,
		boolean adult,
		AddressResponse address,
		String owner,
		Instant createdDate,
		Instant lastModifiedDate)
{
	public record AddressResponse(String street, String suite, String city, String zipcode, GeoResponse geo)
	{
	}

	public record GeoResponse(String lat, String lng)
	{
	}

	static PersonResponse from(Person person)
	{
		Integer age = person.getDob() == null ? null : Period.between(person.getDob(), LocalDate.now()).getYears();

		return new PersonResponse(person.getId(), person.getName(), person.getUsername(), person.getPhone(),
				person.getEmailPrimary(), person.getEmailSecondary(), person.getGender(), person.getDob(), age,
				age != null && age >= PersonRequest.ADULT_AGE, from(person.getAddress()), person.getCreatedBy(),
				person.getCreatedDate(), person.getLastModifiedDate());
	}

	private static AddressResponse from(Address address)
	{
		if (address == null)
		{
			return null;
		}

		Geo geo = address.getGeo();

		return new AddressResponse(address.getStreet(), address.getSuite(), address.getCity(), address.getZipcode(),
				geo == null ? null : new GeoResponse(geo.getLat(), geo.getLng()));
	}
}
