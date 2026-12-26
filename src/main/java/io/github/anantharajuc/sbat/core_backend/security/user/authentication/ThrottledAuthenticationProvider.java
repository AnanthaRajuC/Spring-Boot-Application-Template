package io.github.anantharajuc.sbat.core_backend.security.user.authentication;

import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.AccountStatusUserDetailsChecker;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import io.github.anantharajuc.sbat.core_backend.security.user.UserPrincipalService;

/**
 * Checks a username and password, for the web form, HTTP Basic and the API login alike, within the limits of
 * LoginAttemptService.
 * <p>
 * A wrong password, an unknown name and a disabled account read the same. Telling a disabled account apart would tell whether a sign-up with someone's e-mail
 * address created an account, and so whether that address was already registered.
 */
@Component
public class ThrottledAuthenticationProvider implements AuthenticationProvider
{
	private final DaoAuthenticationProvider passwords;
	private final LoginAttemptService loginAttemptService;

	public ThrottledAuthenticationProvider(UserPrincipalService userPrincipalService, PasswordEncoder passwordEncoder, LoginAttemptService loginAttemptService)
	{
		this.loginAttemptService = loginAttemptService;
		this.passwords = new DaoAuthenticationProvider(userPrincipalService);
		this.passwords.setPasswordEncoder(passwordEncoder);
		// The state of the account is only looked at once the password has proved right.
		this.passwords.setPreAuthenticationChecks(user -> { });
		this.passwords.setPostAuthenticationChecks(user -> {
			try
			{
				new AccountStatusUserDetailsChecker().check(user);
			}
			catch (AccountStatusException e)
			{
				throw new BadCredentialsException("Bad credentials", e);
			}
		});
	}

	@Override
	public Authentication authenticate(Authentication authentication)
	{
		// The remote address honours X-Forwarded-For only when server.request.header.forwarded.strategy is enabled.
		if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes))
		{
			return passwords.authenticate(authentication);
		}

		try (var attempt = loginAttemptService.login(attributes.getRequest().getRemoteAddr(),
				authentication.getName(), String.valueOf(authentication.getCredentials())))
		{
			try
			{
				Authentication result = passwords.authenticate(authentication);
				attempt.succeeded();
				return result;
			}
			catch (BadCredentialsException e)
			{
				attempt.failed();
				throw e;
			}
		}
	}

	@Override
	public boolean supports(Class<?> authentication)
	{
		return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
	}
}
