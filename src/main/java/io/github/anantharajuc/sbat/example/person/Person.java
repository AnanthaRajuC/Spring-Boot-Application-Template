package io.github.anantharajuc.sbat.example.person;

import java.time.LocalDate;

import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalDateJdbcType;

import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import io.github.anantharajuc.sbat.core_backend.persistence.auditing.AuditEntity;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;

/**
 * A person. The user who created the record, {@code createdBy}, owns it.
 */
@Entity
@Table(name="example_person")
@EntityListeners(AuditingEntityListener.class)
@Getter
@Setter
@FieldDefaults(level=AccessLevel.PRIVATE)
public class Person extends AuditEntity
{
	private static final long serialVersionUID = 1L;

	@Column(name="name", nullable=false)
	String name;

	@Column(name="username", unique=true)
	String username;

	@Column(name="phone", unique=true, nullable=false)
	Long phone;

	@Column(name="email_primary", unique=true, nullable=false)
	String emailPrimary;

	@Column(name="email_secondary")
	String emailSecondary;

	@Enumerated(EnumType.STRING)
	@Column(name="gender", nullable=false)
	Gender gender;

	// Handed to the driver as it is: through java.sql.Date, early dates move by a day in some time zones.
	@JdbcType(LocalDateJdbcType.class)
	@Column(name="dob")
	LocalDate dob;

	/** Stored for queries. The API computes it from the date of birth, so that it cannot go stale. */
	@Column(name="is_adult", nullable=false)
	boolean adult;

	@OneToOne(cascade=CascadeType.ALL, orphanRemoval=true, fetch=FetchType.LAZY)
	@JoinColumn(name="address_id")
	Address address;
}
