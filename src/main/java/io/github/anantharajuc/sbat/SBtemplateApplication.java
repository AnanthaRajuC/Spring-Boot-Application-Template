package io.github.anantharajuc.sbat;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Properties;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.core.Ordered;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

import io.github.anantharajuc.sbat.core_backend.service.impl.OtherServicesImpl;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

/**
 * Spring Boot Application Template.
 *
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 *
 */
@SpringBootApplication
@ConfigurationPropertiesScan
// Outside of the transaction, so that entries are evicted after the commit.
@EnableCaching(order=Ordered.LOWEST_PRECEDENCE - 1)
@EnableAsync
@EnableScheduling
@Log4j2
@AllArgsConstructor
public class SBtemplateApplication implements CommandLineRunner
{
	private final OtherServicesImpl otherServicesImpl;

	public static void main(String[] args)
	{
		SpringApplication application = new SpringApplication(SBtemplateApplication.class);
		application.setDefaultProperties(profilesFromEnvFile(Path.of(".env")));
		application.run(args);
	}

	/**
	 * The .env file is imported as configuration (see application.properties), but Spring understands the
	 * SPRING_PROFILES_ACTIVE spelling only in real environment variables, so it is translated here. As a default
	 * property it gives way to the environment variable and to the command line. Tests do not run main, so the .env
	 * file cannot change the profile they run with.
	 */
	static Map<String, Object> profilesFromEnvFile(Path file)
	{
		if (!Files.isRegularFile(file))
		{
			return Map.of();
		}

		Properties properties = new Properties();

		try (InputStream in = Files.newInputStream(file))
		{
			properties.load(in);
		}
		catch (IOException e)
		{
			throw new UncheckedIOException(e);
		}

		String profiles = properties.getProperty("SPRING_PROFILES_ACTIVE", "").strip();

		return profiles.isEmpty() ? Map.of() : Map.of("spring.profiles.active", profiles);
	}

	@Override
	public void run(String... args) throws Exception
	{
		log.info("Spring Boot Application Template started at {}", LocalDateTime.now());

		log.info("-----> Initial Application Settings Key Value Load.");

		otherServicesImpl.loadApplicationSettings();

		log.info("-----> Application Name    : {}", otherServicesImpl.getApplicationName());
		log.info("-----> Application Version : {}", otherServicesImpl.getApplicationVersion());
	}
}
