package io.github.anantharajuc.sbat.core_backend.security.jwt.service;

import java.time.Instant;
import java.util.UUID;

import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.anantharajuc.sbat.core_backend.security.SecurityProperties;
import io.github.anantharajuc.sbat.core_backend.security.TokenHash;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.RefreshToken;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.RefreshTokenRepository;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

@Service
@AllArgsConstructor
@Log4j2
@Transactional
public class RefreshTokenServiceImpl implements RefreshTokenService
{
	private final RefreshTokenRepository refreshTokenRepository;
	private final SecurityProperties securityProperties;

	@Override
	public Issued generateRefreshToken(String username, int tokenVersion)
	{
		RefreshToken refreshToken = new RefreshToken();
		String token = UUID.randomUUID().toString();
		refreshToken.setToken(TokenHash.of(token));
		refreshToken.setUsername(username);
		refreshToken.setTokenVersion(tokenVersion);
		refreshTokenRepository.save(refreshToken);

		return new Issued(token, username, tokenVersion);
	}

	@Override
	// Keep the deletion of an expired token when rejecting it.
	@Transactional(noRollbackFor=BadCredentialsException.class)
	public Issued rotateRefreshToken(String token, String expectedUsername)
	{
		RefreshToken refreshToken = find(token);

		if (expectedUsername != null && !expectedUsername.equals(refreshToken.getUsername()))
		{
			log.warn("Refresh token presented for a different username");

			throw new BadCredentialsException("Invalid Refresh Token");
		}

		consume(refreshToken);

		if (isExpired(refreshToken))
		{
			throw new BadCredentialsException("Refresh Token expired, please login again");
		}

		return generateRefreshToken(refreshToken.getUsername(), refreshToken.getTokenVersion());
	}

	@Override
	public void deleteByToken(String token, String username)
	{
		RefreshToken refreshToken = find(token);

		if (!refreshToken.getUsername().equals(username))
		{
			throw new BadCredentialsException("Token, Username mismatch!");
		}

		consume(refreshToken);
	}

	private RefreshToken find(String token)
	{
		return refreshTokenRepository.findByToken(TokenHash.of(token))
				.orElseThrow(() -> new BadCredentialsException("Invalid Refresh Token"));
	}

	private void consume(RefreshToken refreshToken)
	{
		if (refreshTokenRepository.consume(refreshToken.getId()) == 0)
		{
			// Another request used it between the lookup and now.
			throw new BadCredentialsException("Invalid Refresh Token");
		}
	}

	private boolean isExpired(RefreshToken refreshToken)
	{
		Instant createdDate = refreshToken.getCreatedDate();

		return createdDate == null || createdDate.plus(securityProperties.refreshTokenValidity()).isBefore(Instant.now());
	}
}
