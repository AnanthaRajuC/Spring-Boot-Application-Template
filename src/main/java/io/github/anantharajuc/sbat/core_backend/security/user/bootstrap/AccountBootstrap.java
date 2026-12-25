package io.github.anantharajuc.sbat.core_backend.security.user.bootstrap;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;

import io.github.anantharajuc.sbat.core_backend.security.SecurityProperties;
import io.github.anantharajuc.sbat.core_backend.security.user.model.Role;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.RoleRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

/**
 * Prepares the user accounts at startup, before the application accepts requests.
 * <p>
 * The database migrations seed demo accounts with a publicly known password. Unless
 * {@code sbat.security.demo-users-enabled} is set, every one of them that still has that password is disabled. A demo
 * account whose password was changed is left alone. Then the administrator configured through
 * {@code sbat.security.admin.*} is created, if there is one and it does not exist yet.
 *
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 */
@Log4j2
@Component
@AllArgsConstructor
public class AccountBootstrap implements SmartInitializingSingleton
{
	private static final List<String> DEMO_USERNAMES = List.of("johndoe", "janedoe", "Admin1", "Admin2", "AdminTrainee1", "AdminTrainee2");
	private static final String DEMO_PASSWORD = "password";
	private static final String ADMIN_ROLE = "ROLE_ADMIN";
	private static final int MIN_ADMIN_PASSWORD_LENGTH = 12;

	private final SecurityProperties securityProperties;
	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;
	private final TransactionTemplate transactionTemplate;

	@Override
	public void afterSingletonsInstantiated()
	{
		transactionTemplate.executeWithoutResult(status -> {
			if (!securityProperties.demoUsersEnabled())
			{
				disableDemoUsers();
			}

			createAdmin();

			if (!userRepository.existsEnabledUserWithRole(ADMIN_ROLE))
			{
				log.warn("No administrator can log in. Set ADMIN_PASSWORD (sbat.security.admin.password) and restart to create one.");
			}
		});
	}

	private void disableDemoUsers()
	{
		for (String username : DEMO_USERNAMES)
		{
			userRepository.findByUsername(username)
					.filter(User::isEnabled)
					.filter(user -> user.getPassword() != null && passwordEncoder.matches(DEMO_PASSWORD, user.getPassword()))
					.ifPresent(user -> {
						user.setEnabled(false);
						log.warn("Disabled the demo account '{}', it has a publicly known password.", user.getUsername());
					});
		}
	}

	private void createAdmin()
	{
		SecurityProperties.Admin admin = securityProperties.admin();

		if (!StringUtils.hasText(admin.password()))
		{
			return;
		}

		if (userRepository.findByUsername(admin.username()).isPresent())
		{
			log.info("The account '{}' already exists, leaving it unchanged.", admin.username());
			return;
		}

		if (admin.password().length() < MIN_ADMIN_PASSWORD_LENGTH)
		{
			throw new IllegalStateException("sbat.security.admin.password (ADMIN_PASSWORD) needs at least " + MIN_ADMIN_PASSWORD_LENGTH + " characters");
		}

		if (userRepository.existsByUsernameIgnoreCaseOrEmailIgnoreCase(admin.username(), admin.email()))
		{
			throw new IllegalStateException("Cannot create the administrator '" + admin.username() + "': the e-mail address in "
					+ "sbat.security.admin.email (ADMIN_EMAIL) belongs to another account");
		}

		Role role = roleRepository.findByName(ADMIN_ROLE)
				.orElseThrow(() -> new IllegalStateException(ADMIN_ROLE + " is not configured"));

		User user = new User();
		user.setUsername(admin.username());
		user.setEmail(admin.email());
		user.setPassword(passwordEncoder.encode(admin.password()));
		user.setEnabled(true);
		user.setAccountNonExpired(true);
		user.setAccountNonLocked(true);
		user.setCredentialsNonExpired(true);
		user.setRoles(new ArrayList<>(List.of(role)));

		userRepository.save(user);

		log.info("Created the administrator '{}'.", admin.username());
	}
}
