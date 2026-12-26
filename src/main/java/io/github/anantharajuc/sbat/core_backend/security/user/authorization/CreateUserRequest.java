package io.github.anantharajuc.sbat.core_backend.security.user.authorization;

import java.util.List;

import io.github.anantharajuc.sbat.core_backend.security.user.password.ValidPassword;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** What an administrator sends to create a user. Account flags that are left out are false. */
public record CreateUserRequest(
		@NotBlank @Size(max=255) @Pattern(regexp="[A-Za-z0-9._@+-]*", message="may hold letters a-z, digits and . _ @ + - only") String username,
		@NotBlank @Email @Size(max=255) @Pattern(regexp="[\\x21-\\x7E]*", message="may hold plain characters only, write an international domain in its xn-- form") String email,
		@NotBlank @ValidPassword String password,
		Boolean enabled,
		Boolean accountNonExpired,
		Boolean accountNonLocked,
		Boolean credentialsNonExpired,
		List<@Valid RoleRequest> roles)
{
	public record RoleRequest(@NotBlank @Size(max=255) String name, List<@Valid PermissionRequest> permissions)
	{
	}

	public record PermissionRequest(@NotBlank @Size(max=255) String name)
	{
	}

	@Override
	public String toString()
	{
		// The password must not end up in a log.
		return "CreateUserRequest[username=" + username + "]";
	}
}
