package io.github.anantharajuc.sbat.core_backend.api.rate_limiting;

import java.time.Duration;

import org.springframework.stereotype.Service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;

/**
 * One bucket per user, in memory. A restart refills every bucket and each instance counts on its own; for a limit that
 * holds across instances, keep the buckets in a shared store (Bucket4j supports several) or limit at the gateway.
 */
@Service
public class APIUsageTiersServiceImpl implements APIUsageTiersService
{
	private final RateLimitProperties properties;
	private final Cache<String, Bucket> cache;

	public APIUsageTiersServiceImpl(RateLimitProperties properties)
	{
		this.properties = properties;
		// A bucket is full again after one window, so forgetting an idle one after that changes nothing.
		this.cache = Caffeine.newBuilder()
				.maximumSize(100_000)
				.expireAfterAccess(properties.window().plus(Duration.ofMinutes(1)))
				.build();
	}

	@Override
	public Bucket resolveBucket(String username, APIUsageTiersEnum tier)
	{
		return cache.get(tier + " " + username, key -> {
			long capacity = properties.capacity(tier);

			return Bucket.builder()
					.addLimit(Bandwidth.builder().capacity(capacity).refillIntervally(capacity, properties.window()).build())
					.build();
		});
	}
}
