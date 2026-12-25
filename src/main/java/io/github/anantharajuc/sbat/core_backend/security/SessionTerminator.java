package io.github.anantharajuc.sbat.core_backend.security;

import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import lombok.AllArgsConstructor;

/** Ends the web sessions of a user, after their password changed or their account was removed. */
@Component
@AllArgsConstructor
public class SessionTerminator
{
	private final SessionRegistry sessionRegistry;

	/**
	 * Ends the sessions once the current transaction is committed. A sign in that is still under way then either shows up
	 * here, or finds the change when it looks, see CurrentPasswordSuccessHandler.
	 *
	 * @param sessionToKeep the id of a session that stays signed in, or null
	 */
	public void terminateAfterCommit(String username, String sessionToKeep)
	{
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization()
		{
			@Override
			public void afterCommit()
			{
				terminate(username, sessionToKeep);
			}
		});
	}

	private void terminate(String username, String sessionToKeep)
	{
		sessionRegistry.getAllPrincipals().stream()
				.filter(principal -> principal instanceof UserDetails details && details.getUsername().equals(username))
				.flatMap(principal -> sessionRegistry.getAllSessions(principal, false).stream())
				.filter(session -> !session.getSessionId().equals(sessionToKeep))
				.forEach(SessionInformation::expireNow);
	}
}
