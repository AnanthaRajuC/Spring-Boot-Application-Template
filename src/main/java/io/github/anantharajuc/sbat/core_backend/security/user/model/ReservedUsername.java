package io.github.anantharajuc.sbat.core_backend.security.user.model;

import java.time.Instant;
import java.util.Locale;

import org.springframework.data.domain.Persistable;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A username that may not be registered, for good or until a date. Stored in lower case. */
@Entity
@Table(name="sbat_auth_reserved_username")
@Getter
@NoArgsConstructor(access=AccessLevel.PROTECTED)
public class ReservedUsername implements Persistable<String>
{
	/** Saving a new one must insert, never update, so that of two claims to a name the second fails. */
	@Transient
	private boolean stored;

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

	@Override
	public String getId()
	{
		return username;
	}

	@Override
	public boolean isNew()
	{
		return !stored;
	}

	@PostLoad
	@PostPersist
	void stored()
	{
		this.stored = true;
	}

	public void keepForGood()
	{
		this.expiryDate = null;
		this.emailHash = null;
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
