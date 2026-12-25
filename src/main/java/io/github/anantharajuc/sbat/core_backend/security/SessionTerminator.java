package io.github.anantharajuc.sbat.core_backend.security;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import lombok.AllArgsConstructor;

/** Ends the web sessions of a user, after their password changed or their account was removed. */
@Component
@AllArgsConstructor
public class SessionTerminator
{
	private final SessionRegistry sessionRegistry;

	/** @param sessionToKeep the id of a session that stays signed in, or null */
	public void terminate(String username, String sessionToKeep)
	{
		sessionRegistry.getAllPrincipals().stream()
				.filter(principal -> principal instanceof UserDetails details && details.getUsername().equals(username))
				.flatMap(principal -> sessionRegistry.getAllSessions(principal, false).stream())
				.filter(session -> !session.getSessionId().equals(sessionToKeep))
				.forEach(SessionInformation::expireNow);
	}
}
