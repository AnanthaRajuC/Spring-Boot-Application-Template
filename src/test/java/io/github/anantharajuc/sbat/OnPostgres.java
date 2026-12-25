package io.github.anantharajuc.sbat;

import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Runs a test class against a real PostgreSQL in a container instead of H2, and checks that the migrations create the
 * schema the entities expect. Skipped where Docker is not available.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles({"test", "postgres"})
@TestPropertySource(properties = "spring.jpa.hibernate.ddl-auto=validate")
@Import(OnPostgres.Database.class)
@interface OnPostgres
{
	@TestConfiguration(proxyBeanMethods = false)
	class Database
	{
		@Bean
		@ServiceConnection
		PostgreSQLContainer postgres()
		{
			return new PostgreSQLContainer("postgres:17");
		}
	}
}
