package io.github.anantharajuc.sbat.core_backend.security.user.authorization;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import io.github.anantharajuc.sbat.core_backend.security.SessionTerminator;
import io.github.anantharajuc.sbat.core_backend.security.user.model.ReservedUsername;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.ReservedUsernameRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.anantharajuc.sbat.core_backend.infra.exception.OtherExceptions;
import io.github.anantharajuc.sbat.core_backend.infra.exception.ResourceNotFoundException;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.RefreshTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.model.Permission;
import io.github.anantharajuc.sbat.core_backend.security.user.model.Role;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.PermissionRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.RoleRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import io.github.anantharajuc.sbat.core_backend.user.model.dto.UserDTO;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

/**
 * Spring Security - User Service Implementation
 *
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 *
 */
@Log4j2
@Service
@AllArgsConstructor
public class RBACuserServiceImpl implements RBACuserService
{
	private static final String[] DEFAULT_PERMISSIONS = {"_CREATE", "_READ", "_UPDATE", "_DELETE"};

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PermissionRepository permissionRepository;
	private final VerificationTokenRepository verificationTokenRepository;
	private final RefreshTokenRepository refreshTokenRepository;
	private final PasswordEncoder passwordEncoder;
	private final ReservedUsernameRepository reservedUsernameRepository;
	private final SessionTerminator sessionTerminator;

	@Override
	@Transactional
	public UserDTO createUser(CreateUserRequest request)
	{
		if (userRepository.existsByUsernameIgnoreCaseOrEmailIgnoreCase(request.username(), request.email()))
		{
			throw new OtherExceptions("Username or email is already registered.");
		}

		if (reservedUsernameRepository.existsById(ReservedUsername.key(request.username())))
		{
			throw new OtherExceptions("That username is not available.");
		}

		List<Role> roles = new ArrayList<>();

		for (CreateUserRequest.RoleRequest requested : request.roles() == null ? List.<CreateUserRequest.RoleRequest>of() : request.roles())
		{
			roles.add(roleRepository.findByName(requested.name()).orElseGet(() -> createRole(requested)));
		}

		User user = new User();
		user.setUsername(request.username());
		user.setEmail(request.email());
		user.setPassword(passwordEncoder.encode(request.password()));
		user.setEnabled(Boolean.TRUE.equals(request.enabled()));
		user.setAccountNonExpired(Boolean.TRUE.equals(request.accountNonExpired()));
		user.setAccountNonLocked(Boolean.TRUE.equals(request.accountNonLocked()));
		user.setCredentialsNonExpired(Boolean.TRUE.equals(request.credentialsNonExpired()));
		user.setRoles(roles);

		return UserDTO.from(userRepository.save(user));
	}

	@Override
	public Optional<UserDTO> getUserByUsername(String username)
	{
		return userRepository.findByUsername(username).map(UserDTO::from);
	}

	@Override
	@Transactional
	public ResponseEntity<?> deleteUser(String username)
	{
		User user = userRepository
				.findByUsername(username)
				.orElseThrow(() -> new ResourceNotFoundException("User", "username", username));

		// Anyone who signed up has a verification token pointing at them.
		verificationTokenRepository.deleteByUser(user);
		// Refresh tokens are tied to the username, which may be registered again.
		refreshTokenRepository.deleteByUsername(user.getUsername());
		userRepository.delete(user);

		// Whatever the user created is filed under the name, so nobody else gets it.
		reservedUsernameRepository.findById(ReservedUsername.key(user.getUsername())).ifPresentOrElse(
				ReservedUsername::keepForGood,
				() -> reservedUsernameRepository.save(ReservedUsername.forGood(user.getUsername())));
		sessionTerminator.terminateAfterCommit(user.getUsername(), null);

		return ResponseEntity
				.ok()
				.build();
	}

	@Override
	@Transactional(readOnly=true)
	public Page<UserDTO> getAllUsers(Pageable pageable)
	{
		return userRepository.findAll(pageable).map(UserDTO::from);
	}

	private Role createRole(CreateUserRequest.RoleRequest requested)
	{
		List<String> permissionNames = new ArrayList<>();

		if (requested.permissions() == null || requested.permissions().isEmpty())
		{
			log.info("-----> Role {} doesn't have permissions explicitly defined, using the defaults.", requested.name());

			String resource = requested.name().replace("ROLE_", "");

			for (String suffix : DEFAULT_PERMISSIONS)
			{
				permissionNames.add(resource + suffix);
			}
		}
		else
		{
			requested.permissions().forEach(permission -> permissionNames.add(permission.name()));
		}

		List<Permission> permissions = permissionNames.stream()
				.map(name -> permissionRepository.findByName(name).orElseGet(() -> permissionRepository.save(new Permission(name))))
				.toList();

		Role role = new Role();
		role.setName(requested.name());
		role.setPermissions(new ArrayList<>(permissions));

		return roleRepository.save(role);
	}
}
