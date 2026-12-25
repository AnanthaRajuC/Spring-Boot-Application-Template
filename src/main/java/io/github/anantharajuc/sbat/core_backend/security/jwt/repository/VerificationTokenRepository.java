package io.github.anantharajuc.sbat.core_backend.security.jwt.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationToken;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationTokenEnum;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;

/**
 * Repository class for <code>VerificationToken</code> domain object. 
 */
@Repository
public interface VerificationTokenRepository extends JpaRepository<VerificationToken, Long> 
{
	Optional<VerificationToken> findByToken(String token);

	Optional<VerificationToken> findByUserUsername(String username);

	void deleteByUser(User user);

	Optional<VerificationToken> findFirstByUserAndStatus(User user, VerificationTokenEnum status);

	List<VerificationToken> findByStatusAndExpiryDateBefore(VerificationTokenEnum status, Instant moment);
}
