package io.github.anantharajuc.sbat.core_backend.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Tokens are stored as their SHA-256 hash, so that someone who reads the database cannot use them. They are long random
 * values, which is why a plain hash is enough and no salt or slow function is needed.
 */
public final class TokenHash
{
	private TokenHash()
	{
	}

	public static String of(String token)
	{
		try
		{
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException e)
		{
			throw new IllegalStateException(e);
		}
	}
}
