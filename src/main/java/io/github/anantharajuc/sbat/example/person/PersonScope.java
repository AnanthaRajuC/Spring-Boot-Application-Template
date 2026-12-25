package io.github.anantharajuc.sbat.example.person;

import java.util.Arrays;

import org.springframework.security.core.Authentication;

/**
 * Who may see and change which records. The methods return the owner a request is restricted to, or {@code null}
 * when it covers every record. What a user may do at all is decided by the {@code PERSON_*} permissions.
 */
final class PersonScope
{
	private PersonScope()
	{
	}

	/** Administrators and trainees read everything, everyone else only their own records. */
	static String readableBy(Authentication authentication)
	{
		return ownerUnlessHasRole(authentication, "ROLE_ADMIN", "ROLE_ADMINTRAINEE");
	}

	/** Administrators change everything, everyone else only their own records. */
	static String writableBy(Authentication authentication)
	{
		return ownerUnlessHasRole(authentication, "ROLE_ADMIN");
	}

	private static String ownerUnlessHasRole(Authentication authentication, String... roles)
	{
		boolean unrestricted = authentication.getAuthorities().stream()
				.anyMatch(authority -> Arrays.asList(roles).contains(authority.getAuthority()));

		return unrestricted ? null : authentication.getName();
	}
}
