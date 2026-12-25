package io.github.anantharajuc.sbat.core_backend.api.rate_limiting;

import java.time.Duration;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.stereotype.Component;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.servlet.HandlerInterceptor;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.anantharajuc.sbat.core_backend.security.user.password.AccountProperties;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Signing up, asking for a password reset and asking for the verification e-mail again are open to anyone and send
 * mail, so each client address may only do so a few times an hour.
 */
@Component
public class MailRequestLimitInterceptor implements HandlerInterceptor
{
	private static final Duration WINDOW = Duration.ofHours(1);

	private final long capacity;
	private final Cache<String, Bucket> cache = Caffeine.newBuilder()
			.maximumSize(100_000)
			.expireAfterAccess(WINDOW)
			.build();
	private final MeterRegistry meterRegistry;

	public MailRequestLimitInterceptor(AccountProperties accountProperties, MeterRegistry meterRegistry)
	{
		this.capacity = accountProperties.mailRequestsPerHour();
		this.meterRegistry = meterRegistry;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
	{
		if (!HttpMethod.POST.matches(request.getMethod()))
		{
			return true;
		}

		ConsumptionProbe probe = cache
				.get(request.getRemoteAddr(), address -> Bucket.builder()
						.addLimit(Bandwidth.builder().capacity(capacity).refillGreedy(capacity, WINDOW).build())
						.build())
				.tryConsumeAndReturnRemaining(1);

		if (probe.isConsumed())
		{
			return true;
		}

		meterRegistry.counter("sbat.mail_requests.throttled").increment();

		ErrorResponseException refused = new ErrorResponseException(HttpStatus.TOO_MANY_REQUESTS,
				ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS, "Too many requests from this address, try again later."), null);
		refused.getHeaders().set(HttpHeaders.RETRY_AFTER, String.valueOf(probe.getNanosToWaitForRefill() / 1_000_000_000 + 1));
		throw refused;
	}
}
