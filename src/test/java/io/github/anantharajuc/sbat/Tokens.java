package io.github.anantharajuc.sbat;

import java.util.UUID;

import io.github.anantharajuc.sbat.core_backend.security.TokenHash;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;

/** Only hashes are stored, so a test that needs a verification token without reading the e-mail puts its own in place. */
final class Tokens
{
	private Tokens()
	{
	}

	static String verificationToken(VerificationTokenRepository repository, String username)
	{
		String raw = UUID.randomUUID().toString();
		var token = repository.findByUserUsername(username).orElseThrow();
		token.setToken(TokenHash.of(raw));
		repository.save(token);
		return raw;
	}
}
