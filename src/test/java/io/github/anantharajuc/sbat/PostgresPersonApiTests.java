package io.github.anantharajuc.sbat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

/** Every test of {@link PersonApiTests}, on PostgreSQL, and what only its schema has to make sure of. */
@OnPostgres
class PostgresPersonApiTests extends PersonApiTests
{
	/** MySQL does this by itself, PostgreSQL needs the indexes on lower(...). H2 does not have them. */
	@Test
	void usernamesDifferingOnlyInCaseAreDuplicates() throws Exception
	{
		Client john = loginAs("johndoe");
		Sample first = new Sample();
		int id = john.create(first);

		john.send(post("/api/v1/persons"), new Sample().json().replaceFirst("\"username\":\"[^\"]+\"", "\"username\":\"" + first.username.toUpperCase() + "\""))
			.andExpect(status().isConflict());

		john.send(delete("/api/v1/persons/" + id)).andExpect(status().isNoContent());
	}
}
