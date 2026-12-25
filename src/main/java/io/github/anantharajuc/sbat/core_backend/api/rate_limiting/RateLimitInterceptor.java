package io.github.anantharajuc.sbat.core_backend.api.rate_limiting;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import io.github.anantharajuc.sbat.core_backend.api.APIutil;
import io.micrometer.core.instrument.MeterRegistry;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import lombok.extern.log4j.Log4j2;

/**
 * API Rate Limit Interceptor
 * 
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 */
/** Limits how often each signed in user may call the APIs it is registered for, see RateLimitingConfiguration. */
@Component
public class RateLimitInterceptor implements HandlerInterceptor
{
	private final APIUsageTiersService pricingPlanService;
	private final MeterRegistry meterRegistry;

	public RateLimitInterceptor(APIUsageTiersService pricingPlanService, MeterRegistry meterRegistry)
	{
		this.pricingPlanService = pricingPlanService;
		this.meterRegistry = meterRegistry;
	}

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception
	{
		// The security filter chain has authenticated the caller of /api/** by now.
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

		ConsumptionProbe probe = pricingPlanService
				.resolveBucket(authentication.getName(), APIUsageTiersEnum.of(authentication.getAuthorities()))
				.tryConsumeAndReturnRemaining(1);

		meterRegistry.counter("sbat.rate_limit.requests", "outcome", probe.isConsumed() ? "allowed" : "throttled").increment();

		if (probe.isConsumed())
		{
			response.addHeader(APIutil.HEADER_LIMIT_REMAINING, String.valueOf(probe.getRemainingTokens()));
			return true;
		}

		// Rounded up: coming back a moment too early would be refused again.
		String wait = String.valueOf((probe.getNanosToWaitForRefill() + 999_999_999) / 1_000_000_000);
		response.addHeader(APIutil.HEADER_RETRY_AFTER, wait);
		response.addHeader(HttpHeaders.RETRY_AFTER, wait);
		response.sendError(HttpStatus.TOO_MANY_REQUESTS.value(), "You have exhausted your API Request Quota. Check Rate Limiting details in response headers.");
		return false;
	}
}
