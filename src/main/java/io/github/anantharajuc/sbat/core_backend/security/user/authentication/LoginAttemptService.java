package io.github.anantharajuc.sbat.core_backend.security.user.authentication;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.anantharajuc.sbat.core_backend.security.SecurityProperties;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.log4j.Log4j2;

/**
 * Login Attempt Service
 *
 * Counts failed login attempts per client IP address. Once {@code sbat.security.max-login-attempts} is reached
 * the IP address is blocked until {@code sbat.security.login-block-duration} has passed since the last failure.
 *
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 *
 */
/**
 * Slows down password guessing. Failures are counted for each client address and username, and for each address over
 * all usernames. A successful login only clears its own pair, so signing in to one account gives no new guesses at
 * another.
 * <p>
 * The counters are in memory: a restart clears them, and several instances count separately. Behind a load balancer
 * with more than one instance, limit login requests at the load balancer as well.
 */
@Log4j2
@Service
public class LoginAttemptService
{
	private final int maxAttempts;
	private final int maxAttemptsPerAddress;
	private final Cache<String, AtomicInteger> attemptsCache;
	private final MeterRegistry meterRegistry;

	public LoginAttemptService(SecurityProperties securityProperties, MeterRegistry meterRegistry)
	{
		this.maxAttempts = securityProperties.maxLoginAttempts();
		this.maxAttemptsPerAddress = securityProperties.maxLoginAttemptsPerAddress();
		this.meterRegistry = meterRegistry;
		this.attemptsCache = Caffeine.newBuilder()
				.expireAfterWrite(securityProperties.loginBlockDuration())
				.maximumSize(100_000)
				.build();
	}

	public void loginSucceeded(String address, String username)
	{
		attemptsCache.invalidate(pair(address, username));
	}

	public void loginFailed(String address, String username)
	{
		meterRegistry.counter("sbat.login.failures").increment();
		log.info("Unsuccessful login attempt from {} : {}/{} for this username, {}/{} for this address", address,
				count(pair(address, username)), maxAttempts, count(address), maxAttemptsPerAddress);
	}

	public boolean isBlocked(String address, String username)
	{
		boolean blocked = reached(pair(address, username), maxAttempts) || reached(address, maxAttemptsPerAddress);
		if (blocked)
		{
			meterRegistry.counter("sbat.login.blocked").increment();
		}
		return blocked;
	}

	/** Guesses at the current password by someone already signed in, counted per account. */
	public boolean isPasswordGuessBlocked(String username)
	{
		return reached(account(username), maxAttempts);
	}

	public void passwordGuessFailed(String username)
	{
		count(account(username));
	}

	public void passwordGuessSucceeded(String username)
	{
		attemptsCache.invalidate(account(username));
	}

	private int count(String key)
	{
		return attemptsCache.asMap().compute(key, (k, v) -> v == null ? new AtomicInteger(1) : new AtomicInteger(v.get() + 1)).get();
	}

	private boolean reached(String key, int limit)
	{
		AtomicInteger attempts = attemptsCache.getIfPresent(key);
		return attempts != null && attempts.get() >= limit;
	}

	// Usernames are matched without regard to case, so the counters must not tell Admin from admin.
	private static String pair(String address, String username)
	{
		return address + " " + username.toLowerCase(Locale.ROOT);
	}

	private static String account(String username)
	{
		return "password " + username.toLowerCase(Locale.ROOT);
	}
}
