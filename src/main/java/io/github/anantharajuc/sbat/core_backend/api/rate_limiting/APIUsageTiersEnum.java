package io.github.anantharajuc.sbat.core_backend.api.rate_limiting;

import java.util.Collection;

import org.springframework.security.core.GrantedAuthority;

/**
 * The usage tiers. A tier follows from what the server knows about the user, never from something the client sends.
 * Replace {@link #of} to base it on a subscription.
 */
public enum APIUsageTiersEnum
{
	FREE, BASIC, PROFESSIONAL;

	public static APIUsageTiersEnum of(Collection<? extends GrantedAuthority> authorities)
	{
		if (has(authorities, "ROLE_ADMIN"))
		{
			return PROFESSIONAL;
		}

		return has(authorities, "ROLE_ADMINTRAINEE") ? BASIC : FREE;
	}

	private static boolean has(Collection<? extends GrantedAuthority> authorities, String role)
	{
		return authorities.stream().anyMatch(authority -> role.equals(authority.getAuthority()));
	}
}
