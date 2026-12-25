package io.github.anantharajuc.sbat.core_backend.security.user.authentication;

import java.time.Duration;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.springframework.stereotype.Service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.anantharajuc.sbat.core_backend.infra.exception.FailedLoginAttemptException;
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
 * A password check is reserved before it starts, so that requests sent all at once get no more checks than requests sent
 * one after the other. A request that finds every remaining check taken waits for one to finish.
 * <p>
 * The counters are in memory: a restart clears them, and several instances count separately. Behind a load balancer
 * with more than one instance, limit login requests at the load balancer as well.
 */
@Log4j2
@Service
public class LoginAttemptService
{
	private static final Duration LONGEST_WAIT = Duration.ofSeconds(10);

	private final int maxAttempts;
	private final int maxAttemptsPerAddress;
	private final Cache<String, AtomicInteger> failures;
	/** Checks under way, by the same keys as the failures. Guarded by this. */
	private final Map<String, Integer> running = new HashMap<>();
	private final MeterRegistry meterRegistry;

	public LoginAttemptService(SecurityProperties securityProperties, MeterRegistry meterRegistry)
	{
		this.maxAttempts = securityProperties.maxLoginAttempts();
		this.maxAttemptsPerAddress = securityProperties.maxLoginAttemptsPerAddress();
		this.meterRegistry = meterRegistry;
		this.failures = Caffeine.newBuilder()
				.expireAfterWrite(securityProperties.loginBlockDuration())
				.maximumSize(100_000)
				.build();
	}

	/**
	 * Reserves a check of a password given at login. Close the attempt when done.
	 *
	 * @throws FailedLoginAttemptException if this address may not try
	 */
	public Attempt login(String address, String username)
	{
		String pair = address + " " + lower(username);
		Map<String, Integer> limits = new LinkedHashMap<>();
		limits.put(pair, maxAttempts);
		limits.put(address, maxAttemptsPerAddress);

		return reserve(limits, pair);
	}

	/** Like login, for the current password given by someone already signed in. Counted per account. */
	public Attempt passwordCheck(String username)
	{
		String key = "password " + lower(username);

		return reserve(Map.of(key, maxAttempts), key);
	}

	private synchronized Attempt reserve(Map<String, Integer> limits, String clearedOnSuccess)
	{
		long deadline = System.nanoTime() + LONGEST_WAIT.toNanos();

		while (true)
		{
			boolean free = true;

			for (var limit : limits.entrySet())
			{
				int failed = failed(limit.getKey());

				if (failed >= limit.getValue())
				{
					throw refused();
				}

				free &= failed + running.getOrDefault(limit.getKey(), 0) < limit.getValue();
			}

			if (free)
			{
				limits.keySet().forEach(key -> running.merge(key, 1, Integer::sum));
				return new Attempt(limits, clearedOnSuccess);
			}

			long left = deadline - System.nanoTime();
			if (left <= 0)
			{
				throw refused();
			}

			try
			{
				TimeUnit.NANOSECONDS.timedWait(this, left);
			}
			catch (InterruptedException e)
			{
				Thread.currentThread().interrupt();
				throw refused();
			}
		}
	}

	private FailedLoginAttemptException refused()
	{
		meterRegistry.counter("sbat.login.blocked").increment();
		return new FailedLoginAttemptException();
	}

	private int failed(String key)
	{
		AtomicInteger count = failures.getIfPresent(key);
		return count == null ? 0 : count.get();
	}

	// Usernames are matched without regard to case, so the counters must not tell Admin from admin.
	private static String lower(String username)
	{
		return username.toLowerCase(Locale.ROOT);
	}

	/** One reserved password check. */
	public final class Attempt implements AutoCloseable
	{
		private final Map<String, Integer> limits;
		private final String clearedOnSuccess;

		private Attempt(Map<String, Integer> limits, String clearedOnSuccess)
		{
			this.limits = limits;
			this.clearedOnSuccess = clearedOnSuccess;
		}

		public void succeeded()
		{
			failures.invalidate(clearedOnSuccess);
		}

		public void failed()
		{
			meterRegistry.counter("sbat.login.failures").increment();

			synchronized (LoginAttemptService.this)
			{
				for (var limit : limits.entrySet())
				{
					int count = failures.asMap()
							.compute(limit.getKey(), (key, v) -> v == null ? new AtomicInteger(1) : new AtomicInteger(v.get() + 1))
							.get();
					log.info("Unsuccessful password check, {} of {} for '{}'", count, limit.getValue(), limit.getKey());
				}
			}
		}

		@Override
		public void close()
		{
			synchronized (LoginAttemptService.this)
			{
				limits.keySet().forEach(key -> running.computeIfPresent(key, (k, count) -> count == 1 ? null : count - 1));
				LoginAttemptService.this.notifyAll();
			}
		}
	}
}
