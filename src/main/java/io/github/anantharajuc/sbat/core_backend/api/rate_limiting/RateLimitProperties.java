package io.github.anantharajuc.sbat.core_backend.api.rate_limiting;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Requests a user of each tier may make within one window. */
@ConfigurationProperties("sbat.rate-limit")
public record RateLimitProperties(
		@DefaultValue("25") long free,
		@DefaultValue("50") long basic,
		@DefaultValue("75") long professional,
		@DefaultValue("20m") Duration window)
{
	long capacity(APIUsageTiersEnum tier)
	{
		return switch (tier)
		{
			case FREE -> free;
			case BASIC -> basic;
			case PROFESSIONAL -> professional;
		};
	}
}
