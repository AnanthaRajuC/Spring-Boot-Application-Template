package io.github.anantharajuc.sbat.core_backend.security.user.password;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Settings of account e-mails and clean up, bound from the {@code sbat.account.*} properties.
 *
 * @param passwordResetValidity how long the link of a password reset e-mail works
 * @param emailCooldown         shortest time between two e-mails of the same kind to one account
 * @param unverifiedRetention   how long an account whose e-mail address was never confirmed is kept after its
 *                              verification link has expired
 */
@ConfigurationProperties("sbat.account")
public record AccountProperties(
		@DefaultValue("30m") Duration passwordResetValidity,
		@DefaultValue("1m") Duration emailCooldown,
		@DefaultValue("24h") Duration unverifiedRetention,
		@DefaultValue("10") long mailRequestsPerHour)
{
}
