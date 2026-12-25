package io.github.anantharajuc.sbat.core_backend.security.user.password;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.anantharajuc.sbat.core_backend.security.user.model.User;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long>
{
	Optional<PasswordResetToken> findByTokenHash(String tokenHash);

	boolean existsByUserAndCreatedDateAfter(User user, Instant after);

	void deleteByUser(User user);

	void deleteByExpiryDateBefore(Instant moment);
}
