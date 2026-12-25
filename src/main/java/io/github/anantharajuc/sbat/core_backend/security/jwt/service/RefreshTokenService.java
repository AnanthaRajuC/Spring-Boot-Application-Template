package io.github.anantharajuc.sbat.core_backend.security.jwt.service;


public interface RefreshTokenService
{
	/** Creates a new refresh token for the given user. */
	Issued generateRefreshToken(String username, int tokenVersion);

	/**
	 * Validates a refresh token and replaces it with a new one (rotation), so every refresh token can be used once.
	 *
	 * @param token            refresh token presented by the client
	 * @param expectedUsername username sent by the client, may be {@code null}
	 * @return the new refresh token, whose username is the owner of the presented token
	 */
	Issued rotateRefreshToken(String token, String expectedUsername);

	void deleteByToken(String token, String username);

	/** A new token as the client gets it. The database only keeps its hash. */
	record Issued(String token, String username, int tokenVersion)
	{
	}
}
