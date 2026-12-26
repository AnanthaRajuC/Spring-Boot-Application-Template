package io.github.anantharajuc.sbat.core_backend.security.jwt.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import io.github.anantharajuc.sbat.core_backend.security.jwt.model.RefreshToken;

import java.time.Instant;
import java.util.Optional;

/**
 * Repository class for <code>RefreshToken</code> domain object. 
 */
@Repository
public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> 
{
    Optional<RefreshToken> findByToken(String token);
    
    Optional<RefreshToken> findByUsername(String username);

    /** Deletes the token and says how many rows went, so that of two simultaneous requests only one gets 1. */
    @Modifying
    @Query("delete from RefreshToken t where t.id = :id")
    int consume(@Param("id") Long id);

    void deleteByUsername(String username);

    void deleteByCreatedDateBefore(Instant moment);
}