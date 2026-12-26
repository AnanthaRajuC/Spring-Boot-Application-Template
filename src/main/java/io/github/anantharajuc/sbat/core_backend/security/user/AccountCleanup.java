package io.github.anantharajuc.sbat.core_backend.security.user;

import java.time.Instant;
import java.util.List;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import io.github.anantharajuc.sbat.core_backend.security.SecurityProperties;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationToken;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationTokenEnum;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.RefreshTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.model.ReservedUsername;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.password.AccountProperties;
import io.github.anantharajuc.sbat.core_backend.security.user.password.PasswordResetTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.ReservedUsernameRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

/**
 * Removes what nobody can use any more: expired tokens, and accounts whose e-mail address was never confirmed, which
 * would otherwise keep their username and address taken for good.
 */
@Log4j2
@Component
@AllArgsConstructor
public class AccountCleanup
{
	private final UserRepository userRepository;
	private final VerificationTokenRepository verificationTokenRepository;
	private final PasswordResetTokenRepository passwordResetTokenRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final ReservedUsernameRepository reservedUsernameRepository;
	private final AccountProperties accountProperties;
	private final SecurityProperties securityProperties;

	@Scheduled(initialDelayString="${sbat.cleanup.interval:1h}", fixedDelayString="${sbat.cleanup.interval:1h}")
	@Transactional
	public void run()
	{
		Instant now = Instant.now();

		List<VerificationToken> abandoned = verificationTokenRepository.findByStatusAndExpiryDateBefore(
				VerificationTokenEnum.UNVERIFIED, now.minus(accountProperties.unverifiedRetention()));

		for (VerificationToken token : abandoned)
		{
			User user = token.getUser();
			verificationTokenRepository.delete(token);

			if (user != null && !user.isEnabled())
			{
				log.info("Removing the never confirmed account {}", user.getUsername());
				userRepository.delete(user);
				reservedUsernameRepository.deleteByUsernameAndExpiryDateIsNotNull(ReservedUsername.key(user.getUsername()));
			}
		}

		// In the same run as the accounts, so that a held name and a real one become free together.
		reservedUsernameRepository.deleteByExpiryDateBefore(now);
		passwordResetTokenRepository.deleteByExpiryDateBefore(now);
		refreshTokenRepository.deleteByCreatedDateBefore(now.minus(securityProperties.refreshTokenValidity()));
	}
}
