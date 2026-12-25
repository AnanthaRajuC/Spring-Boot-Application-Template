package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** The sample feature is meant to be deleted, so the reusable part of the application must not depend on it. */
class ArchitectureTests
{
	@Test
	void theCoreDoesNotDependOnTheExample() throws IOException
	{
		Path core;
		try (Stream<Path> paths = Files.walk(Path.of("src/main/java")))
		{
			core = paths.filter(path -> path.endsWith("core_backend")).findFirst().orElseThrow();
		}

		try (Stream<Path> paths = Files.walk(core))
		{
			List<Path> dependent = paths.filter(path -> path.toString().endsWith(".java"))
					// Built from this package, so that it still holds after the project is renamed.
					.filter(path -> read(path).contains(getClass().getPackageName() + ".example."))
					.toList();

			assertThat(dependent).isEmpty();
		}
	}

	private static String read(Path path)
	{
		try
		{
			return Files.readString(path);
		}
		catch (IOException e)
		{
			throw new java.io.UncheckedIOException(e);
		}
	}
}
