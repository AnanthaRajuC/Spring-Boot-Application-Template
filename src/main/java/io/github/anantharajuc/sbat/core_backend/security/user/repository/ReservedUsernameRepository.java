package io.github.anantharajuc.sbat.core_backend.security.user.repository;

import java.time.Instant;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.anantharajuc.sbat.core_backend.security.user.model.ReservedUsername;

public interface ReservedUsernameRepository extends JpaRepository<ReservedUsername, String>
{
	List<ReservedUsername> findByEmailHash(String emailHash);

	void deleteByExpiryDateBefore(Instant moment);

	/** Frees a held name, never one reserved for good. */
	void deleteByUsernameAndExpiryDateIsNotNull(String username);
}
