package io.github.anantharajuc.sbat.core_backend.security.user;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

/**
 * User Principal Service
 *
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 *
 */
@Log4j2
@Service
@AllArgsConstructor
public class UserPrincipalService implements UserDetailsService
{
	private final UserRepository appUserRepository;

	/**
	 * Used for password based authentication (form login, HTTP Basic, API login, remember-me). Rejects clients
	 * whose IP address is blocked after too many failed login attempts.
	 */
	@Override
	public UserDetails loadUserByUsername(String username)
	{
		return loadUserForToken(username);
	}

	public UserDetails loadUserForToken(String username)
	{
		User user = appUserRepository.findByUsername(username)
				.orElseThrow(() -> new UsernameNotFoundException(String.format("Username %s not found", username)));

		return new UserPrincipal(user);
	}
}
