package io.github.anantharajuc.sbat.core_backend.security.user.authentication;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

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
 * A password that proved right a moment ago is not a guess: it is checked without waiting, so that a busy client, such
 * as one using HTTP Basic, is not held to a handful of requests at a time. A block still applies to it.
 * <p>
 * The counters are in memory: a restart clears them, and several instances count separately. Behind a load balancer
 * with more than one instance, limit login requests at the load balancer as well.
 */
@Log4j2
@Service
public class LoginAttemptService
{
	private static final Duration LONGEST_WAIT = Duration.ofSeconds(10);
	private static final Duration PROOF_LASTS = Duration.ofMinutes(5);

	private final int maxAttempts;
	private final int maxAttemptsPerAddress;
	private final Cache<String, AtomicInteger> failures;
	/** Checks under way, by the same keys as the failures. Guarded by this. */
	private final Map<String, Integer> running = new HashMap<>();
	private final MeterRegistry meterRegistry;
	/** Keyed hashes of the address, username and password of recent successful logins, never the password itself. */
	private final Cache<String, Boolean> proven = Caffeine.newBuilder()
			.expireAfterWrite(PROOF_LASTS)
			.maximumSize(100_000)
			.build();
	private final SecretKeySpec proofKey = new SecretKeySpec(randomBytes(), "HmacSHA256");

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
	public Attempt login(String address, String username, String password)
	{
		String pair = address + " " + lower(username);
		Map<String, Integer> limits = new LinkedHashMap<>();
		limits.put(pair, maxAttempts);
		limits.put(address, maxAttemptsPerAddress);

		return reserve(limits, pair, proof(address, username, password));
	}

	/** Like login, for the current password given by someone already signed in. Counted per account. */
	public Attempt passwordCheck(String username)
	{
		String key = "password " + lower(username);

		return reserve(Map.of(key, maxAttempts), key, null);
	}

	private synchronized Attempt reserve(Map<String, Integer> limits, String clearedOnSuccess, String proof)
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

			if (proof != null && proven.getIfPresent(proof) != null)
			{
				return new Attempt(limits, clearedOnSuccess, proof, false);
			}

			if (free)
			{
				limits.keySet().forEach(key -> running.merge(key, 1, Integer::sum));
				return new Attempt(limits, clearedOnSuccess, proof, true);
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

	private String proof(String address, String username, String password)
	{
		try
		{
			Mac mac = Mac.getInstance(proofKey.getAlgorithm());
			mac.init(proofKey);
			return HexFormat.of().formatHex(mac.doFinal(String.join("\0", address, username, password).getBytes(StandardCharsets.UTF_8)));
		}
		catch (GeneralSecurityException e)
		{
			throw new IllegalStateException(e);
		}
	}

	private static byte[] randomBytes()
	{
		byte[] bytes = new byte[32];
		new SecureRandom().nextBytes(bytes);
		return bytes;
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

		private final String proof;
		private final boolean reserved;

		private Attempt(Map<String, Integer> limits, String clearedOnSuccess, String proof, boolean reserved)
		{
			this.limits = limits;
			this.clearedOnSuccess = clearedOnSuccess;
			this.proof = proof;
			this.reserved = reserved;
		}

		public void succeeded()
		{
			failures.invalidate(clearedOnSuccess);

			if (proof != null)
			{
				proven.put(proof, Boolean.TRUE);
			}
		}

		public void failed()
		{
			boolean withdrawn = proof != null && proven.asMap().remove(proof) != null;

			// Without a reservation this password had proved right, and a change of password or account since made it
			// wrong. Requests already under way with it repeat one guess, which only the first of them counts, or a busy
			// client with an old password would block its whole address.
			if (!reserved && !withdrawn)
			{
				return;
			}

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
			if (!reserved)
			{
				return;
			}

			synchronized (LoginAttemptService.this)
			{
				limits.keySet().forEach(key -> running.computeIfPresent(key, (k, count) -> count == 1 ? null : count - 1));
				LoginAttemptService.this.notifyAll();
			}
		}
	}
}
