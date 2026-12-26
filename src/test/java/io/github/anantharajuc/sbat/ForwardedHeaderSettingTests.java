package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Map;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.web.server.autoconfigure.ForwardedHeaderStrategy;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.support.ResourcePropertySource;

/** An existing FORWARD_HEADERS_STRATEGY value must not stop the application from starting after an upgrade. */
class ForwardedHeaderSettingTests
{
	@ParameterizedTest
	@CsvSource({
			"native, WEB_SERVER",
			"NATIVE, WEB_SERVER",
			"web-server, WEB_SERVER",
			"framework, FRAMEWORK",
			"none, NONE",
			", NONE"})
	void forwardHeadersStrategyIsUnderstood(String value, ForwardedHeaderStrategy expected) throws IOException
	{
		var environment = new StandardEnvironment();
		environment.getPropertySources().remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
		environment.getPropertySources().addLast(new ResourcePropertySource("classpath:application.properties"));
		if (value != null)
		{
			environment.getPropertySources().addFirst(new MapPropertySource("test", Map.of("FORWARD_HEADERS_STRATEGY", value)));
		}

		assertThat(Binder.get(environment).bind("server.request.header.forwarded.strategy", ForwardedHeaderStrategy.class).get())
				.isEqualTo(expected);
	}
}
