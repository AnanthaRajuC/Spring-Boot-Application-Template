package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EnvFileProfileTests
{
	@TempDir
	Path directory;

	@Test
	void readsTheProfilesNamedInTheEnvFile() throws IOException
	{
		Path file = Files.writeString(directory.resolve(".env"), "DB_PASSWORD=secret\nSPRING_PROFILES_ACTIVE=dev,postgres \n");

		assertThat(SBtemplateApplication.profilesFromEnvFile(file)).isEqualTo(Map.of("spring.profiles.active", "dev,postgres"));
	}

	@Test
	void changesNothingWithoutAProfileOrWithoutAFile() throws IOException
	{
		Path file = Files.writeString(directory.resolve(".env"), "# SPRING_PROFILES_ACTIVE=dev\nSPRING_PROFILES_ACTIVE=\n");

		assertThat(SBtemplateApplication.profilesFromEnvFile(file)).isEmpty();
		assertThat(SBtemplateApplication.profilesFromEnvFile(directory.resolve("missing"))).isEmpty();
	}
}
