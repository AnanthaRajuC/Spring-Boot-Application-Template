package io.github.anantharajuc.sbat.example.person;

import java.time.LocalDate;
import java.time.Period;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * What a client may set when creating or replacing a person. Fields left out of an update are cleared.
 */
public record PersonRequest(
		@Schema(example="John Doe") @NotBlank @Size(min=3, max=100) String name,
		@Schema(example="john-doe") @NotBlank @Size(min=3, max=50) String username,
		@Schema(example="9874563210") @NotNull @Positive Long phone,
		@Schema(example="john@example.com") @NotBlank @Email @Size(max=255) String emailPrimary,
		@Schema(example="john@example.org") @Email @Size(max=255) String emailSecondary,
		@NotNull Gender gender,
		@Schema(example="1990-01-31") @NotNull @Past LocalDate dob,
		@Valid AddressRequest address)
{
	static final int ADULT_AGE = 18;

	public record AddressRequest(
			@Size(max=100) String street,
			@Size(max=100) String suite,
			@Size(max=100) String city,
			@Size(max=20) String zipcode,
			@Valid GeoRequest geo)
	{
	}

	public record GeoRequest(@Size(max=20) String lat, @Size(max=20) String lng)
	{
	}

	void applyTo(Person person)
	{
		person.setName(name);
		person.setUsername(username);
		person.setPhone(phone);
		person.setEmailPrimary(emailPrimary);
		person.setEmailSecondary(emailSecondary);
		person.setGender(gender);
		person.setDob(dob);
		person.setAdult(Period.between(dob, LocalDate.now()).getYears() >= ADULT_AGE);

		if (address == null)
		{
			person.setAddress(null);
			return;
		}

		if (person.getAddress() == null)
		{
			person.setAddress(new Address());
		}

		apply(address, person.getAddress());
	}

	private static void applyGeo(GeoRequest request, Address address)
	{
		if (request == null)
		{
			address.setGeo(null);
			return;
		}

		if (address.getGeo() == null)
		{
			address.setGeo(new Geo());
		}

		address.getGeo().setLat(request.lat());
		address.getGeo().setLng(request.lng());
	}

	private static void apply(AddressRequest request, Address address)
	{
		address.setStreet(request.street());
		address.setSuite(request.suite());
		address.setCity(request.city());
		address.setZipcode(request.zipcode());
		applyGeo(request.geo(), address);
	}
}
