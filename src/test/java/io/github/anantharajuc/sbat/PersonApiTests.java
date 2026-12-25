package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.jayway.jsonpath.JsonPath;

/**
 * The sample person feature: validation, ownership, caching and both of its front ends.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PersonApiTests
{
	private static final String PERSONS = "/api/v1/persons";

	@Autowired
	private MockMvc mockMvc;

	@Test
	void createsAndReturnsAPersonWithoutAcceptingAPassword() throws Exception
	{
		Client john = loginAs("johndoe");
		Sample sample = new Sample();

		String body = john.send(post(PERSONS), sample.json().replaceFirst("\\{", "{\"password\":\"should-be-ignored\","))
			.andExpect(status().isCreated())
			.andExpect(header().string(HttpHeaders.LOCATION, containsString(PERSONS + "/")))
			.andExpect(jsonPath("$.username").value(sample.username))
			.andExpect(jsonPath("$.owner").value("johndoe"))
			.andExpect(jsonPath("$.age").value(LocalDate.now().getYear() - 1990 - (LocalDate.now().getDayOfYear() < 2 ? 1 : 0)))
			.andExpect(jsonPath("$.adult").value(true))
			.andExpect(jsonPath("$.address.geo.lat").value("12.97"))
			.andExpect(jsonPath("$._links.self.href").exists())
			.andReturn().getResponse().getContentAsString();

		assertThat(body).doesNotContain("password", "should-be-ignored");

		john.send(delete(PERSONS + "/" + JsonPath.<Integer>read(body, "$.id"))).andExpect(status().isNoContent());
	}

	@Test
	void listsReflectEveryWrite() throws Exception
	{
		Client john = loginAs("johndoe");
		Client admin = loginAs("Admin1");
		Sample sample = new Sample();

		assertThat(john.usernames()).doesNotContain(sample.username);
		assertThat(admin.usernames()).doesNotContain(sample.username);

		int id = john.create(sample);

		assertThat(john.usernames()).contains(sample.username);
		assertThat(admin.namesOf(sample.username)).containsExactly("Sample Person");

		admin.send(put(PERSONS + "/" + id), sample.json("Renamed Person"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.owner").value("johndoe"));

		assertThat(john.namesOf(sample.username)).containsExactly("Renamed Person");

		admin.send(delete(PERSONS + "/" + id)).andExpect(status().isNoContent());

		assertThat(john.usernames()).doesNotContain(sample.username);
		assertThat(admin.usernames()).doesNotContain(sample.username);
	}

	@Test
	void usersCannotSeeOrChangeRecordsOfOthers() throws Exception
	{
		Client john = loginAs("johndoe");
		Client jane = loginAs("janedoe");
		Sample sample = new Sample();
		int id = john.create(sample);

		jane.send(get(PERSONS + "/" + id)).andExpect(status().isNotFound());
		jane.send(put(PERSONS + "/" + id), sample.json("Taken Over")).andExpect(status().isNotFound());
		jane.send(delete(PERSONS + "/" + id)).andExpect(status().isNotFound());
		assertThat(jane.usernames()).isNotEmpty().doesNotContain(sample.username);
		assertThat(jane.owners()).containsOnly("janedoe");

		john.send(get(PERSONS + "/" + id)).andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Sample Person"));
		john.send(delete(PERSONS + "/" + id)).andExpect(status().isNoContent());
	}

	@Test
	void traineesReadEverythingButChangeNothing() throws Exception
	{
		Client trainee = loginAs("AdminTrainee1");

		assertThat(trainee.owners()).contains("johndoe", "janedoe");
		trainee.send(get(PERSONS + "/1")).andExpect(status().isOk());

		trainee.send(post(PERSONS), new Sample().json()).andExpect(status().isForbidden());
		trainee.send(put(PERSONS + "/1"), new Sample().json()).andExpect(status().isForbidden());
		trainee.send(delete(PERSONS + "/1")).andExpect(status().isForbidden());
	}

	@Test
	void updateReplacesAndRemovesTheAddress() throws Exception
	{
		Client john = loginAs("johndoe");
		Sample sample = new Sample();
		int id = john.create(sample);

		john.send(put(PERSONS + "/" + id), sample.json().replace("Bengaluru", "Mysuru"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.address.city").value("Mysuru"));

		john.send(put(PERSONS + "/" + id), sample.json().replaceFirst(",\"address\":.*", "}"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.address").doesNotExist());

		john.send(get(PERSONS + "/" + id)).andExpect(jsonPath("$.address").doesNotExist());
		john.send(delete(PERSONS + "/" + id)).andExpect(status().isNoContent());
	}

	@Test
	void rejectsBadInputDuplicatesAndUnknownRecords() throws Exception
	{
		Client john = loginAs("johndoe");
		Sample first = new Sample();
		Sample second = new Sample();
		int firstId = john.create(first);
		int secondId = john.create(second);

		john.send(post(PERSONS), "{}").andExpect(status().isBadRequest());
		john.send(post(PERSONS), new Sample().json().replace("Bengaluru", "x".repeat(101)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.errors[0].field").value("address.city"));
		john.send(post(PERSONS), new Sample().json().replace("1990-01-01", "2999-01-01")).andExpect(status().isBadRequest());
		john.send(post(PERSONS), first.json()).andExpect(status().isConflict());
		john.send(put(PERSONS + "/" + secondId), first.json()).andExpect(status().isConflict());
		john.send(get(PERSONS + "?sort=nonsense")).andExpect(status().isBadRequest());
		john.send(get(PERSONS + "/999999")).andExpect(status().isNotFound());

		john.send(delete(PERSONS + "/" + firstId)).andExpect(status().isNoContent());
		john.send(delete(PERSONS + "/" + secondId)).andExpect(status().isNoContent());
	}

	@Test
	void listIsPaged() throws Exception
	{
		loginAs("Admin1").send(get(PERSONS + "?size=4&page=1"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$._embedded.persons.length()").value(4))
			.andExpect(jsonPath("$._embedded.persons[0].id").value(5))
			.andExpect(jsonPath("$.page.size").value(4))
			.andExpect(jsonPath("$._links.next.href").exists());
	}

	@Test
	void apiDocumentationListsThePagingParameters() throws Exception
	{
		mockMvc.perform(get("/v3/api-docs"))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.paths['/api/v1/persons'].get.parameters[*].name").value(Matchers.containsInAnyOrder("page", "size", "sort")));
	}

	@Test
	void webPagesFollowTheSameVisibilityRules() throws Exception
	{
		for (String page : new String[] {"/sbat/listPersons", "/sbat/listPersonsByUsers"})
		{
			mockMvc.perform(get(page).param("size", "100").with(user("johndoe").roles("PERSON")))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("johndoe@t-online.de")))
				.andExpect(content().string(not(containsString("tpenk2@microsoft.com"))));
		}

		mockMvc.perform(get("/sbat/listPersons").param("size", "100").with(user("Admin1").roles("ADMIN")))
			.andExpect(status().isOk())
			.andExpect(content().string(containsString("tpenk2@microsoft.com")));
	}

	// ---------------------------------------------------------------------------------------------------- Helpers

	Client loginAs(String username) throws Exception
	{
		String response = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"" + username + "\",\"password\":\"password\"}"))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();

		return new Client(JsonPath.read(response, "$.authenticationToken"), "BX001-" + UUID.randomUUID());
	}

	/** A logged in user with its own rate limit bucket. */
	class Client
	{
		private final String token;
		private final String apiKey;

		Client(String token, String apiKey)
		{
			this.token = token;
			this.apiKey = apiKey;
		}

		ResultActions send(MockHttpServletRequestBuilder request) throws Exception
		{
			return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token).header("X-api-key", apiKey));
		}

		ResultActions send(MockHttpServletRequestBuilder request, String json) throws Exception
		{
			return send(request.contentType(MediaType.APPLICATION_JSON).content(json));
		}

		int create(Sample sample) throws Exception
		{
			String body = send(post(PERSONS), sample.json()).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

			return JsonPath.read(body, "$.id");
		}

		List<String> usernames() throws Exception
		{
			return read("$..persons[*].username");
		}

		List<String> owners() throws Exception
		{
			return read("$..persons[*].owner");
		}

		List<String> namesOf(String username) throws Exception
		{
			return read("$..persons[?(@.username == '" + username + "')].name");
		}

		private List<String> read(String path) throws Exception
		{
			return JsonPath.read(send(get(PERSONS + "?size=500")).andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), path);
		}
	}

	/** Values that do not collide with other records. */
	static class Sample
	{
		final String username = "p-" + UUID.randomUUID().toString().substring(0, 8);
		private final long phone = ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_000_000_000L);

		String json()
		{
			return json("Sample Person");
		}

		String json(String name)
		{
			return """
					{"name":"%s","username":"%s","phone":%d,"emailPrimary":"%s@example.com","gender":"FEMALE","dob":"1990-01-01",\
					"address":{"street":"MG Road","city":"Bengaluru","zipcode":"560001","geo":{"lat":"12.97","lng":"77.59"}}}"""
					.formatted(name, username, phone, username);
		}
	}
}
