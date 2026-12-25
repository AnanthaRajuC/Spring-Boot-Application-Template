package io.github.anantharajuc.sbat.core_backend.security.user.password;

import java.time.Instant;

import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import io.github.anantharajuc.sbat.core_backend.persistence.auditing.AuditEntity;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name="sbat_auth_password_reset_token")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
public class PasswordResetToken extends AuditEntity
{
	private static final long serialVersionUID = 1L;

	/** SHA-256 of the token, so that reading the database is not enough to take over an account. */
	@Column(name="token_hash", nullable=false, unique=true)
	private String tokenHash;

	@Column(name="expiry_date", nullable=false)
	private Instant expiryDate;

	@ManyToOne(fetch=FetchType.LAZY, optional=false)
	@JoinColumn(name="user_id", nullable=false)
	private User user;
}
