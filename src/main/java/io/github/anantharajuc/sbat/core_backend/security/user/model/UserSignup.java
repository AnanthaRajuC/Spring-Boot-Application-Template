package io.github.anantharajuc.sbat.core_backend.security.user.model;

import io.github.anantharajuc.sbat.core_backend.security.user.password.ValidPassword;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.experimental.FieldDefaults;

@Data
@AllArgsConstructor
@NoArgsConstructor
@FieldDefaults(level=AccessLevel.PRIVATE)
public class UserSignup
{
	@NotBlank
	@Email
	@Size(max=255)
	// ASCII, so that a database never takes two spellings for one address: that would tell which addresses it knows.
	@Pattern(regexp="[\\x21-\\x7E]*", message="may hold plain characters only, write an international domain in its xn-- form")
	String email;

	@NotBlank
	@Size(min=3, max=50)
	// Plain characters, so that Java and every database agree on which names are the same.
	@Pattern(regexp="[A-Za-z0-9._@+-]*", message="may hold letters a-z, digits and . _ @ + - only")
	String username;

	@ToString.Exclude
	@NotBlank
	@ValidPassword
	String password;
}
