package io.github.anantharajuc.sbat;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties="CORS_ALLOWED_ORIGINS=https://app.example.com,http://localhost:5173")
@AutoConfigureMockMvc
class CorsTests
{
	@Autowired
	private MockMvc mockMvc;

	@Test
	void aBrowserMayCallTheApiFromAConfiguredOriginOnly() throws Exception
	{
		for (String origin : new String[] {"https://app.example.com", "http://localhost:5173"})
		{
			// The preflight request carries neither credentials nor the rate limiting key.
			preflight(origin)
				.andExpect(status().isOk())
				.andExpect(header().string("Access-Control-Allow-Origin", origin));
		}

		preflight("https://elsewhere.example.com")
			.andExpect(status().isForbidden())
			.andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
	}

	private ResultActions preflight(String origin) throws Exception
	{
		return mockMvc.perform(options("/api/v1/persons")
				.header("Origin", origin)
				.header("Access-Control-Request-Method", "POST")
				.header("Access-Control-Request-Headers", "authorization,content-type,x-api-key"));
	}
}
