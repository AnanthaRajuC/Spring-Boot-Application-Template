package io.github.anantharajuc.sbat.core_backend.security.user.model;

import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** A username that may not be registered (again). Stored in lower case. */
@Entity
@Table(name="sbat_auth_retired_username")
@Getter
@NoArgsConstructor(access=AccessLevel.PROTECTED)
public class RetiredUsername
{
	@Id
	@Column(name="username")
	private String username;

	public RetiredUsername(String username)
	{
		this.username = key(username);
	}

	public static String key(String username)
	{
		return username.toLowerCase(Locale.ROOT);
	}
}
