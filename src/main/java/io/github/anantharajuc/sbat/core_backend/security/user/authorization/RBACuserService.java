package io.github.anantharajuc.sbat.core_backend.security.user.authorization;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;

import io.github.anantharajuc.sbat.core_backend.user.model.dto.UserDTO;

/**
 * Spring Security - User Service
 *
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 *
 */
public interface RBACuserService
{
	UserDTO createUser(CreateUserRequest request);

	Optional<UserDTO> getUserByUsername(String username);

	ResponseEntity<?> deleteUser(String username);

	Page<UserDTO> getAllUsers(Pageable pageable);
}
