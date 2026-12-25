package io.github.anantharajuc.sbat.core_backend.security.user.password;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.anantharajuc.sbat.core_backend.email.Email;
import io.github.anantharajuc.sbat.core_backend.email.EmailServiceImpl;
import io.github.anantharajuc.sbat.core_backend.infra.exception.FailedLoginAttemptException;
import io.github.anantharajuc.sbat.core_backend.infra.exception.OtherExceptions;
import io.github.anantharajuc.sbat.core_backend.security.SessionTerminator;
import io.github.anantharajuc.sbat.core_backend.security.TokenHash;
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
	private static final String INVALID_LINK = "The reset link is invalid or has expired.";

	private final UserRepository userRepository;
	private final PasswordResetTokenRepository tokenRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final EmailServiceImpl emailService;
	private final OtherServicesImpl otherServices;
	private final LoginAttemptService loginAttemptService;
	private final SessionTerminator sessionTerminator;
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
		PasswordResetToken resetToken = tokenRepository.findByTokenHash(TokenHash.of(token))
				.filter(found -> found.getExpiryDate().isAfter(Instant.now()) && found.getUser().isEnabled())
				.orElseThrow(() -> new OtherExceptions(INVALID_LINK));

		if (tokenRepository.consume(resetToken.getId()) == 0)
		{
			throw new OtherExceptions(INVALID_LINK);
		}

		replacePassword(resetToken.getUser(), newPassword, null);
	}

	/**
	 * @param sessionToKeep id of the web session the change was made in, {@code null} outside of the web UI
	 */
	public void change(String username, String currentPassword, String newPassword, String sessionToKeep)
	{
		// Guessing the current password with a stolen session or token is throttled like a login, per account.
		if (loginAttemptService.isPasswordGuessBlocked(username))
		{
			throw new FailedLoginAttemptException();
		}

		User user = userRepository.findByUsername(username).orElseThrow(() -> new OtherExceptions("User does not exist"));

		if (!passwordEncoder.matches(currentPassword, user.getPassword()))
		{
			loginAttemptService.passwordGuessFailed(username);

			throw new OtherExceptions("The current password is wrong.");
		}

		loginAttemptService.passwordGuessSucceeded(username);
		replacePassword(user, newPassword, sessionToKeep);
	}

	private void sendResetLink(User user)
	{
		byte[] bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

		tokenRepository.deleteByUser(user);

		PasswordResetToken resetToken = new PasswordResetToken();
		resetToken.setTokenHash(TokenHash.of(token));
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
		// Access tokens issued until now stop working.
		user.setTokenVersion(user.getTokenVersion() + 1);
		userRepository.save(user);

		tokenRepository.deleteByUser(user);
		refreshTokenRepository.deleteByUsername(user.getUsername());

		sessionTerminator.terminate(user.getUsername(), sessionToKeep);
	}
}
