package io.github.anantharajuc.sbat.core_backend.security.user.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import io.github.anantharajuc.sbat.core_backend.security.user.model.RetiredUsername;

public interface RetiredUsernameRepository extends JpaRepository<RetiredUsername, String>
{
}
