package io.github.anantharajuc.sbat.core_backend.security.user.model;

import java.time.Instant;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A username that may not be registered, for good or until a date. Stored in lower case. */
@Entity
@Table(name="sbat_auth_reserved_username")
@Getter
@NoArgsConstructor(access=AccessLevel.PROTECTED)
public class ReservedUsername
{
	@Id
	@Column(name="username")
	private String username;

	/** Null: reserved for good. */
	@Column(name="expiry_date")
	private Instant expiryDate;

	/** Of a name held for a sign-up: a hash of the address it was asked for with. */
	@Column(name="email_hash")
	private String emailHash;

	private ReservedUsername(String username, Instant expiryDate, String emailHash)
	{
		this.username = key(username);
		this.expiryDate = expiryDate;
		this.emailHash = emailHash;
	}

	public static ReservedUsername forGood(String username)
	{
		return new ReservedUsername(username, null, null);
	}

	public static ReservedUsername until(String username, Instant expiryDate, String emailHash)
	{
		return new ReservedUsername(username, expiryDate, emailHash);
	}

	public void extendTo(Instant date)
	{
		this.expiryDate = date;
	}

	public static String key(String username)
	{
		return username.toLowerCase(Locale.ROOT);
	}
}
