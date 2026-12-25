package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class RequestIdTests
{
	@Autowired
	private MockMvc mockMvc;

	@Test
	void errorsAndResponsesCarryTheRequestId() throws Exception
	{
		mockMvc.perform(post("/api/v1/auth/login").header("X-Request-Id", "trace-42").contentType(MediaType.APPLICATION_JSON).content("{}"))
			.andExpect(header().string("X-Request-Id", "trace-42"))
			.andExpect(jsonPath("$.requestId").value("trace-42"));

		String generated = mockMvc.perform(get("/sbat/index")).andReturn().getResponse().getHeader("X-Request-Id");
		assertThat(generated).hasSize(36);
	}

	@Test
	void anIdThatCouldForgeALogLineIsReplaced() throws Exception
	{
		for (String bad : new String[] {"a\nERROR forged", "x".repeat(65), "<script>"})
		{
			String id = mockMvc.perform(get("/sbat/index").header("X-Request-Id", bad)).andReturn().getResponse().getHeader("X-Request-Id");
			assertThat(id).hasSize(36);
		}
	}
}
