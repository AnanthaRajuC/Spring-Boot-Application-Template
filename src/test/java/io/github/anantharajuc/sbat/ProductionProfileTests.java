package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.config.ConfigDataEnvironmentPostProcessor;
import org.springframework.core.env.StandardEnvironment;

/** What the production profile asks for that the others do not. */
class ProductionProfileTests
{
	@Test
	void theDatabaseConnectionIsVerified()
	{
		assertThat(url("production")).contains("sslMode=VERIFY_IDENTITY").contains("allowPublicKeyRetrieval=false").doesNotContain("useSSL=false");
		assertThat(url("production", "postgres")).contains("sslmode=verify-full");
		assertThat(url("dev")).contains("sslMode=PREFERRED");
		assertThat(url("dev", "postgres")).contains("sslmode=prefer");
	}

	@Test
	void startupFailsWithoutSigningKeys()
	{
		SpringApplication application = new SpringApplication(SBtemplateApplication.class);

		assertThatThrownBy(() -> application.run("--server.port=0", "--sbat.security.require-persistent-keys=true",
				"--sbat.security.remember-me-key=set", "--sbat.security.jwt.key-store=",
				"--spring.datasource.url=jdbc:h2:mem:keys;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=USER,VALUE"))
			.hasStackTraceContaining("No JWT key store configured");
	}

	private static String url(String... profiles)
	{
		StandardEnvironment environment = new StandardEnvironment();
		ConfigDataEnvironmentPostProcessor.applyTo(environment, null, null, profiles);
		return environment.getProperty("spring.datasource.url");
	}
}
