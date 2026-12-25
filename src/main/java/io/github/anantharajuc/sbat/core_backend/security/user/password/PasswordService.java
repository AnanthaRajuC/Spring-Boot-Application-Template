package io.github.anantharajuc.sbat.core_backend.security.user.password;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.session.SessionInformation;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.anantharajuc.sbat.core_backend.email.Email;
import io.github.anantharajuc.sbat.core_backend.email.EmailServiceImpl;
import io.github.anantharajuc.sbat.core_backend.infra.exception.FailedLoginAttemptException;
import io.github.anantharajuc.sbat.core_backend.infra.exception.OtherExceptions;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.RefreshTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.authentication.LoginAttemptService;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import io.github.anantharajuc.sbat.core_backend.service.impl.OtherServicesImpl;
import lombok.RequiredArgsConstructor;

/**
 * Forgotten and changed passwords. A new password ends the other ways into the account: reset links, refresh tokens,
 * web sessions and remember-me cookies (which are signed with the password hash). An access token that was already
 * issued stays valid until it expires.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class PasswordService
{
	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository userRepository;
	private final PasswordResetTokenRepository tokenRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final EmailServiceImpl emailService;
	private final OtherServicesImpl otherServices;
	private final LoginAttemptService loginAttemptService;
	private final SessionRegistry sessionRegistry;
	private final AccountProperties properties;

	@Value("${sbat.base-url}")
	private String baseUrl;

	/**
	 * Sends a reset link if the address belongs to an active account. Callers must answer the same either way, so
	 * that they do not reveal which addresses are registered.
	 */
	public void requestReset(String email)
	{
		userRepository.findFirstByEmailIgnoreCase(email)
				.filter(User::isEnabled)
				.filter(user -> !tokenRepository.existsByUserAndCreatedDateAfter(user, Instant.now().minus(properties.emailCooldown())))
				.ifPresent(this::sendResetLink);
	}

	public void reset(String token, String newPassword)
	{
		PasswordResetToken resetToken = tokenRepository.findByTokenHash(hash(token))
				.filter(found -> found.getExpiryDate().isAfter(Instant.now()) && found.getUser().isEnabled())
				.orElseThrow(() -> new OtherExceptions("The reset link is invalid or has expired."));

		replacePassword(resetToken.getUser(), newPassword, null);
	}

	/**
	 * @param sessionToKeep id of the web session the change was made in, {@code null} outside of the web UI
	 */
	public void change(String username, String currentPassword, String newPassword, String sessionToKeep)
	{
		// Guessing the current password with a stolen session or token is throttled like a login, per account.
		String attempts = "password:" + username;

		if (loginAttemptService.isBlocked(attempts))
		{
			throw new FailedLoginAttemptException();
		}

		User user = userRepository.findByUsername(username).orElseThrow(() -> new OtherExceptions("User does not exist"));

		if (!passwordEncoder.matches(currentPassword, user.getPassword()))
		{
			loginAttemptService.loginFailed(attempts);

			throw new OtherExceptions("The current password is wrong.");
		}

		loginAttemptService.loginSucceeded(attempts);
		replacePassword(user, newPassword, sessionToKeep);
	}

	private void sendResetLink(User user)
	{
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

		tokenRepository.deleteByUser(user);

		PasswordResetToken resetToken = new PasswordResetToken();
		resetToken.setTokenHash(hash(token));
		resetToken.setUser(user);
		resetToken.setExpiryDate(Instant.now().plus(properties.passwordResetValidity()));
		tokenRepository.save(resetToken);

		String body = "Someone asked to reset the password of your account. To choose a new one, open:\n\n"
				+ baseUrl + "/sbat/reset-password?token=" + token + "\n\n"
				+ "The link works once, for " + properties.passwordResetValidity().toMinutes() + " minutes. "
				+ "If it was not you, ignore this e-mail.";

		emailService.sendMail(new Email("Reset your password", user.getEmail(), body, otherServices.getMailReplyTo()));
	}

	private void replacePassword(User user, String newPassword, String sessionToKeep)
	{
		user.setPassword(passwordEncoder.encode(newPassword));
		userRepository.save(user);

		tokenRepository.deleteByUser(user);
		refreshTokenRepository.deleteByUsername(user.getUsername());

		sessionRegistry.getAllPrincipals().stream()
				.filter(principal -> principal instanceof UserDetails details && details.getUsername().equals(user.getUsername()))
				.flatMap(principal -> sessionRegistry.getAllSessions(principal, false).stream())
				.filter(session -> !session.getSessionId().equals(sessionToKeep))
				.forEach(SessionInformation::expireNow);
	}

	private static String hash(String token)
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
