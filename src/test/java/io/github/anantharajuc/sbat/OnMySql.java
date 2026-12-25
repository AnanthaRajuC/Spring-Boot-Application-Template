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
import org.testcontainers.mysql.MySQLContainer;

/**
 * Runs a test class against a real MySQL in a container instead of H2, with the configuration of the dev profile, and
 * checks that the migrations create the schema the entities expect. Skipped where Docker is not available.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Inherited
@Testcontainers(disabledWithoutDocker = true)
@ActiveProfiles("dev")
@TestPropertySource(properties = {"spring.jpa.hibernate.ddl-auto=validate", "spring.jpa.show-sql=false"})
@Import(OnMySql.Database.class)
@interface OnMySql
{
	@TestConfiguration(proxyBeanMethods = false)
	class Database
	{
		@Bean
		@ServiceConnection
		MySQLContainer mysql()
		{
			return new MySQLContainer("mysql:8.4");
		}
	}
}
