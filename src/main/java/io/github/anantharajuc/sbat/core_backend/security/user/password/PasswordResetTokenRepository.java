package io.github.anantharajuc.sbat.core_backend.security.user.password;

import java.time.Instant;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import io.github.anantharajuc.sbat.core_backend.security.user.model.User;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long>
{
	Optional<PasswordResetToken> findByTokenHash(String tokenHash);

	boolean existsByUserAndCreatedDateAfter(User user, Instant after);

	void deleteByUser(User user);

	void deleteByExpiryDateBefore(Instant moment);

	@Modifying
	@Query("delete from PasswordResetToken t where t.id = :id")
	int consume(@Param("id") Long id);
}
