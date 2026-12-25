package io.github.anantharajuc.sbat.core_backend.api.rate_limiting;

import io.github.bucket4j.Bucket;

public interface APIUsageTiersService
{
	Bucket resolveBucket(String username, APIUsageTiersEnum tier);
}
