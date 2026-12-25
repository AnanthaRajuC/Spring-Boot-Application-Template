import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryNotEmptyException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Turns a fresh copy of the template into your own project. Run it once, from the project root:
 *
 * <pre>
 * java scripts/Rename.java --package com.acme.shop --name shop-service [--title "Shop Service"] [--group com.acme]
 * </pre>
 *
 * It renames the Java package and application class, the Maven coordinates, the jar, image and application names and
 * the titles, removes the template author's metadata and then deletes itself. It leaves the licence, the database
 * migrations, links to the template and the documentation alone, except the guide to adding a feature.
 */
public class Rename
{
	private static final String OLD_PACKAGE = "io.github.anantharajuc.sbat";

	/** Text files are handled byte for byte, so that only the ASCII names being replaced change. */
	private static final java.nio.charset.Charset BYTES = StandardCharsets.ISO_8859_1;

	private static final Pattern URL = Pattern.compile("(?:https?://|git@)[^\\s\"'<>)\\]]+");

	private static final List<String> EXTENSIONS = List.of(".java", ".properties", ".xml", ".yml", ".yaml", ".html", ".json");

	private static final List<String> ROOT_FILES =
			List.of("pom.xml", "Dockerfile", "docker-compose.yml", "docker-compose.postgres.yml", "compose.local.yml",
			"compose.local.postgres.yml", ".env.example",
			// Its code is meant to be copied, so it has to use the new package.
			"documents/ADD_A_FEATURE.md");

	public static void main(String[] args) throws IOException
	{
		Map<String, String> options = parse(args);

		String newPackage = require(options, "package", "[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)+", "lower case, such as com.acme.shop");
		String name = require(options, "name", "[a-z][a-z0-9]*(-[a-z0-9]+)*", "lower case with hyphens, such as shop-service");

		options.putIfAbsent("title", Arrays.stream(name.split("-")).map(Rename::capitalize).collect(Collectors.joining(" ")));
		options.putIfAbsent("group", newPackage.indexOf('.') < newPackage.lastIndexOf('.')
				? newPackage.substring(0, newPackage.lastIndexOf('.')) : newPackage);

		String title = require(options, "title", "[A-Za-z0-9][A-Za-z0-9 .-]*", "letters, digits, spaces, dots and hyphens");
		String group = require(options, "group", "[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*", "lower case, such as com.acme");

		for (String segment : newPackage.split("\\."))
		{
			if (javax.lang.model.SourceVersion.isKeyword(segment))
			{
				fail("--package contains the Java keyword '" + segment + "'");
			}
		}

		Path oldMain = Path.of("src/main/java", OLD_PACKAGE.split("\\."));

		if (!Files.isDirectory(oldMain))
		{
			fail("Run this from the root of a project that has not been renamed yet, " + oldMain + " was not found.");
		}

		String application = Arrays.stream(name.split("-")).map(Rename::capitalize).collect(Collectors.joining())
				.replaceFirst("(?<=.)Application$", "") + "Application";

		String initials = name.contains("-")
				? Arrays.stream(name.split("-")).map(word -> word.substring(0, 1)).collect(Collectors.joining()).toUpperCase()
				: name.substring(0, Math.min(4, name.length())).toUpperCase();

		// Longer names come first, so that a shorter one cannot break them up.
		Map<String, String> replacements = new LinkedHashMap<>();
		replacements.put(OLD_PACKAGE, newPackage);
		replacements.put(OLD_PACKAGE.replace('.', '/'), newPackage.replace('.', '/'));
		replacements.put("TestSBtemplateApplication", application + "Tests");
		replacements.put("SBtemplateApplication", application);
		replacements.put("SBtemplate", name);
		replacements.put("Spring-Boot-Application-Template", name);
		replacements.put("spring-boot-application-template", name);
		replacements.put("A repo you can fork with everything already set up to speed up the creation of new Spring Boot based web applications, just fork-and-code.", title);
		replacements.put("${spring.application.name} is a skeleton of a typical spring boot app that can be used to bootstrap a simple app quickly.", title);
		replacements.put("Spring Boot Application Template", title);
		replacements.put("SITE_INITIALS:SBAT}", "SITE_INITIALS:" + initials + "}");
		replacements.put("SITE_INITIALS=SBAT", "SITE_INITIALS=" + initials);
		replacements.put("signing up to SBAT", "signing up to " + title);

		List<Path> files = files();
		List<String> stillMentionTheAuthor = new ArrayList<>();

		for (Path file : files)
		{
			String original = Files.readString(file, BYTES);
			String updated = replaceOutsideUrls(removeAuthorMetadata(file, original, group, title), replacements);
			Path target = target(file, newPackage, application);

			if (!target.equals(file))
			{
				Files.createDirectories(target.getParent());
				Files.delete(file);
				deleteEmptyDirectories(file.getParent());
			}

			if (!target.equals(file) || !updated.equals(original))
			{
				Files.writeString(target, updated, BYTES);
			}

			if (updated.toLowerCase().contains("anantharaju"))
			{
				stillMentionTheAuthor.add(target.toString());
			}
		}

		// Only meaningful for the template itself.
		Files.deleteIfExists(Path.of(".github/FUNDING.yml"));
		Files.deleteIfExists(Path.of(".github/workflows/template-rename.yml"));
		Files.deleteIfExists(Path.of("scripts/Rename.java"));
		deleteEmptyDirectories(Path.of("scripts"));

		System.out.println("""
				Renamed to %s
				  package       %s
				  Maven         %s:%s
				  main class    %s

				Check the build with:  ./mvnw verify

				Left for you to decide:
				  * LICENSE.md, README.md and documents/ still describe the template. Keep the licence notice of the
				    template code, the MIT licence requires it.
				  * The short name "sbat" is still used for the /sbat/* pages, the sbat.* settings and table names.
				  * The verification mail subject is the value of mailSubject in the sbat_settings table.
				""".formatted(title, newPackage, group, name, application));

		if (!stillMentionTheAuthor.isEmpty())
		{
			System.out.println("These files still link to the template or its author:\n  " + String.join("\n  ", stillMentionTheAuthor));
		}
	}

	private static Map<String, String> parse(String[] args)
	{
		Map<String, String> options = new LinkedHashMap<>();

		for (int i = 0; i < args.length; i += 2)
		{
			if (!args[i].matches("--(package|name|title|group)") || i + 1 == args.length)
			{
				fail("Usage: java scripts/Rename.java --package com.acme.shop --name shop-service [--title \"Shop Service\"] [--group com.acme]");
			}

			options.put(args[i].substring(2), args[i + 1]);
		}

		return options;
	}

	private static String require(Map<String, String> options, String key, String pattern, String description)
	{
		String value = options.get(key);

		if (value == null || !value.matches(pattern))
		{
			fail("--" + key + " is required: " + description);
		}

		return value;
	}

	private static List<Path> files() throws IOException
	{
		List<Path> files = new ArrayList<>(ROOT_FILES.stream().map(Path::of).filter(Files::isRegularFile).toList());

		for (String root : List.of("src", ".github/workflows", ".devcontainer"))
		{
			if (!Files.isDirectory(Path.of(root)))
			{
				continue;
			}

			try (Stream<Path> paths = Files.walk(Path.of(root)))
			{
				paths.filter(Files::isRegularFile)
					// Flyway refuses to start when an applied migration has changed.
					.filter(path -> !path.startsWith("src/main/resources/data"))
					.filter(path -> EXTENSIONS.stream().anyMatch(path.toString()::endsWith))
					.forEach(files::add);
			}
		}

		return files;
	}

	private static String removeAuthorMetadata(Path file, String text, String group, String title)
	{
		return switch (file.getFileName().toString())
		{
			case "pom.xml" -> text
					.replaceFirst("(?s)[ \\t]*<url>https://github\\.com/AnanthaRajuC/[^<]*</url>\\R", "")
					.replaceFirst("(?s)[ \\t]*<!-- Start - [^\\n]*Project Owner -->.*<!-- End - [^\\n]*issue management -->\\R\\R?", "")
					.replaceFirst("(?s)<description>.*?</description>", Matcher.quoteReplacement("<description>" + title + "</description>"))
					.replace("<groupId>com.arc</groupId>", "<groupId>" + group + "</groupId>");
			case "Dockerfile" -> text.replaceFirst("(?s)LABEL org\\.opencontainers\\.image\\.title=.*?authors=\"[^\"]*\"",
					Matcher.quoteReplacement("LABEL org.opencontainers.image.title=\"" + title + "\""));
			case "OpenApiConfiguration.java" -> text
					.replaceFirst("\\.description\\(\"Spring Boot Template for Web Application\\. ", ".description(\"")
					// The last parenthesis closes info(...).
					.replaceFirst("(?s)\\R[ \\t]*\\.contact\\(new Contact\\(\\).*?\\.url\\(\"[^\"]*\"\\)\\)\\)", ")")
					.replaceAll("import io\\.swagger\\.v3\\.oas\\.models\\.info\\.(Contact|License);\\R", "");
			default -> text;
		};
	}

	private static String replaceOutsideUrls(String text, Map<String, String> replacements)
	{
		StringBuilder result = new StringBuilder();
		Matcher url = URL.matcher(text);
		int end = 0;

		while (url.find())
		{
			result.append(replace(text.substring(end, url.start()), replacements)).append(url.group());
			end = url.end();
		}

		return result.append(replace(text.substring(end), replacements)).toString();
	}

	private static String replace(String text, Map<String, String> replacements)
	{
		for (Map.Entry<String, String> replacement : replacements.entrySet())
		{
			text = text.replace(replacement.getKey(), replacement.getValue());
		}

		return text;
	}

	private static Path target(Path file, String newPackage, String application)
	{
		for (String sources : List.of("src/main/java", "src/test/java"))
		{
			Path oldDirectory = Path.of(sources, OLD_PACKAGE.split("\\."));

			if (file.startsWith(oldDirectory))
			{
				Path target = Path.of(sources, newPackage.split("\\.")).resolve(oldDirectory.relativize(file));
				String fileName = target.getFileName().toString()
						.replace("TestSBtemplateApplication", application + "Tests")
						.replace("SBtemplateApplication", application);

				return target.resolveSibling(fileName);
			}
		}

		return file;
	}

	private static void deleteEmptyDirectories(Path directory) throws IOException
	{
		for (Path current = directory; current != null && Files.isDirectory(current); current = current.getParent())
		{
			try
			{
				Files.delete(current);
			}
			catch (DirectoryNotEmptyException e)
			{
				return;
			}
		}
	}

	private static String capitalize(String word)
	{
		return Character.toUpperCase(word.charAt(0)) + word.substring(1);
	}

	private static void fail(String message)
	{
		System.err.println(message);
		System.exit(1);
	}
}
