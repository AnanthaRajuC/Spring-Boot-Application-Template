package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.jayway.jsonpath.JsonPath;

/**
 * Walks every endpoint the application has, so that a new one is protected unless somebody decides otherwise: to open
 * one to visitors, add it to {@link #PUBLIC} as well.
 */
@SpringBootTest
@AutoConfigureMockMvc
class EndpointAccessTests
{
	/** What anyone may call without signing in. */
	private static final Set<String> PUBLIC = Set.of(
			"/api/generic-hello",
			"/api/personalized-hello",
			"/api/v1/auth/signup",
			"/api/v1/auth/verification/{token}",
			"/api/v1/auth/verification/resend",
			"/api/v1/auth/login",
			"/api/v1/auth/refresh/token",
			"/api/v1/auth/logout",
			"/api/v1/auth/password/forgot",
			"/api/v1/auth/password/reset",
			"/error",
			"/sbat/index",
			"/sbat/login",
			"/sbat/forgot-password",
			"/sbat/reset-password",
			"/v3/api-docs",
			"/v3/api-docs.yaml",
			"/v3/api-docs/swagger-config",
			"/swagger-ui.html");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping handlerMapping;

	private record Endpoint(HttpMethod method, String pattern)
	{
		String path()
		{
			return pattern.replaceAll("\\{[^}]+}", "1");
		}
	}

	private List<Endpoint> endpoints()
	{
		List<Endpoint> endpoints = new ArrayList<>();

		handlerMapping.getHandlerMethods().keySet().forEach(mapping -> {
			var methods = mapping.getMethodsCondition().getMethods();

			for (String pattern : mapping.getPatternValues())
			{
				if (methods.isEmpty())
				{
					endpoints.add(new Endpoint(HttpMethod.GET, pattern));
				}
				methods.forEach(method -> endpoints.add(new Endpoint(method.asHttpMethod(), pattern)));
			}
		});

		return endpoints;
	}

	@Test
	void everyEndpointThatIsNotPublicAsksForASignIn() throws Exception
	{
		Set<String> open = new TreeSet<>();
		List<Endpoint> endpoints = endpoints();

		for (Endpoint endpoint : endpoints)
		{
			if (!PUBLIC.contains(endpoint.pattern()))
			{
				MockHttpServletResponse response = mockMvc.perform(request(endpoint.method(), endpoint.path()).with(csrf()))
						.andReturn().getResponse();
				String location = response.getHeader(HttpHeaders.LOCATION);

				if (response.getStatus() != 401 && !(response.getStatus() == 302 && location != null && location.endsWith("/sbat/login")))
				{
					open.add(endpoint.method() + " " + endpoint.pattern() + " answered " + response.getStatus());
				}
			}
		}

		assertThat(open).isEmpty();
		// An entry left behind would open a later endpoint of the same path without anyone deciding to.
		assertThat(endpoints).extracting(Endpoint::pattern).containsAll(PUBLIC);
	}

	@Test
	void administrationEndpointsRefuseOtherUsers() throws Exception
	{
		List<Endpoint> administration = new ArrayList<>(endpoints().stream()
				.filter(endpoint -> endpoint.pattern().startsWith("/rbac/"))
				.toList());
		assertThat(administration).isNotEmpty();
		administration.add(new Endpoint(HttpMethod.GET, "/sbat/close"));
		administration.add(new Endpoint(HttpMethod.GET, "/sbat/settings"));

		for (Endpoint endpoint : administration)
		{
			mockMvc.perform(request(endpoint.method(), endpoint.path()).with(csrf()).with(user("someone").roles("PERSON")))
					.andExpect(status().isForbidden());
		}
	}

	@Test
	void onlyHealthAndInfoOfTheActuatorArePublic() throws Exception
	{
		String index = mockMvc.perform(get("/actuator").with(httpBasic("Admin1", "password")))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		Map<String, Map<String, Object>> links = JsonPath.read(index, "$._links");

		List<String> restricted = links.keySet().stream()
				.filter(name -> !name.equals("self") && !name.startsWith("health") && !name.equals("info"))
				.map(name -> "/actuator/" + name.split("-")[0])
				.distinct()
				.toList();
		assertThat(restricted).isNotEmpty();

		for (String path : restricted)
		{
			mockMvc.perform(get(path)).andExpect(status().isUnauthorized());
			mockMvc.perform(get(path).with(user("someone").roles("PERSON"))).andExpect(status().isForbidden());
		}
	}
}
