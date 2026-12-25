package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.jayway.jsonpath.JsonPath;

import io.github.anantharajuc.sbat.core_backend.email.Email;
import io.github.anantharajuc.sbat.core_backend.email.EmailServiceImpl;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.password.PasswordResetToken;
import io.github.anantharajuc.sbat.core_backend.security.user.password.PasswordResetTokenRepository;

@SpringBootTest
@AutoConfigureMockMvc
class PasswordTests
{
	private static final String OLD = "the-first-password";
	private static final String NEW = "the-second-password";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private VerificationTokenRepository verificationTokenRepository;

	@Autowired
	private PasswordResetTokenRepository resetTokenRepository;

	@MockitoBean
	private EmailServiceImpl emailService;

	@Test
	void aForgottenPasswordIsResetOnceThroughTheMailedLink() throws Exception
	{
		String username = activeUser();
		String session = body(apiLogin(username, OLD).andExpect(status().isOk()));
		clearInvocations(emailService);

		// Unknown addresses get the same answer as known ones.
		String unknown = body(forgot("nobody@example.com").andExpect(status().isOk()));
		verify(emailService, never()).sendMail(any());
		assertThat(body(forgot(username.toUpperCase() + "@example.com").andExpect(status().isOk()))).isEqualTo(unknown);
		// A second request right away does not send a second e-mail.
		forgot(username + "@example.com").andExpect(status().isOk());

		String token = mailedResetToken(username);

		reset("not-the-token", NEW).andExpect(status().isBadRequest());
		reset(token, "short").andExpect(status().isBadRequest());
		reset(token, NEW).andExpect(status().isOk());
		reset(token, "the-third-password").andExpect(status().isBadRequest());

		apiLogin(username, OLD).andExpect(status().isUnauthorized());
		apiLogin(username, NEW).andExpect(status().isOk());
		refresh(session).andExpect(status().isUnauthorized());
	}

	@Test
	void expiredLinksAndUnconfirmedAccountsCannotResetAPassword() throws Exception
	{
		String pending = signedUpUser();
		clearInvocations(emailService);
		forgot(pending + "@example.com").andExpect(status().isOk());
		verify(emailService, never()).sendMail(any());

		String username = activeUser();
		clearInvocations(emailService);
		forgot(username + "@example.com").andExpect(status().isOk());
		String token = mailedResetToken(username);

		PasswordResetToken stored = resetTokenRepository.findAll().stream()
				.max((a, b) -> a.getId().compareTo(b.getId()))
				.orElseThrow();
		assertThat(stored.getTokenHash()).hasSize(64).isNotEqualTo(token);
		stored.setExpiryDate(Instant.now().minusSeconds(1));
		resetTokenRepository.save(stored);

		reset(token, NEW).andExpect(status().isBadRequest());
	}

	@Test
	void aSignedInUserChangesTheirPasswordAndGuessingIsThrottled() throws Exception
	{
		String username = activeUser();
		String login = body(apiLogin(username, OLD).andExpect(status().isOk()));
		String token = JsonPath.read(login, "$.authenticationToken");

		change(token, "wrong-password", NEW).andExpect(status().isBadRequest());
		change(token, OLD, "short").andExpect(status().isBadRequest());
		change(token, OLD, NEW).andExpect(status().isNoContent());

		refresh(login).andExpect(status().isUnauthorized());
		// The access token issued before the change no longer works either.
		change(token, NEW, OLD).andExpect(status().isUnauthorized());
		token = JsonPath.read(body(apiLogin(username, NEW).andExpect(status().isOk())), "$.authenticationToken");

		for (int i = 0; i < 5; i++)
		{
			change(token, "wrong-password", OLD).andExpect(status().isBadRequest());
		}

		// Blocked now, even with the right password.
		change(token, NEW, OLD).andExpect(status().isUnauthorized());
	}

	@Test
	void theWebPagesResetAPassword() throws Exception
	{
		String username = activeUser();
		clearInvocations(emailService);

		mockMvc.perform(get("/sbat/login")).andExpect(content().string(containsString("/sbat/forgot-password")));
		mockMvc.perform(get("/sbat/forgot-password")).andExpect(status().isOk());
		mockMvc.perform(post("/sbat/forgot-password").with(csrf()).param("email", username + "@example.com"))
			.andExpect(redirectedUrl("/sbat/forgot-password?sent"));

		String token = mailedResetToken(username);

		mockMvc.perform(get("/sbat/reset-password").param("token", token)).andExpect(content().string(containsString(token)));
		mockMvc.perform(post("/sbat/reset-password").with(csrf()).param("token", token).param("newPassword", NEW).param("confirmation", OLD))
			.andExpect(content().string(containsString("do not match")));
		mockMvc.perform(post("/sbat/reset-password").with(csrf()).param("token", token).param("newPassword", NEW).param("confirmation", NEW))
			.andExpect(redirectedUrl("/sbat/login?passwordReset"));

		apiLogin(username, NEW).andExpect(status().isOk());
	}

	@Test
	void theProfilePageChangesThePasswordAndKeepsTheSession() throws Exception
	{
		String username = activeUser();
		MockHttpSession session = webLogin(username);

		mockMvc.perform(post("/sbat/profile/password").session(session).with(csrf())
				.param("currentPassword", "wrong-password").param("newPassword", NEW).param("confirmation", NEW))
			.andExpect(redirectedUrl("/sbat/profile?passwordProblem=password.error.current"));
		mockMvc.perform(post("/sbat/profile/password").session(session).with(csrf())
				.param("currentPassword", OLD).param("newPassword", NEW).param("confirmation", NEW))
			.andExpect(redirectedUrl("/sbat/profile?passwordChanged"));

		mockMvc.perform(get("/sbat/profile").session(session).param("passwordChanged", ""))
			.andExpect(content().string(containsString("Your password was changed.")));
	}

	@Test
	void aPasswordResetEndsTheOpenWebSession() throws Exception
	{
		String username = activeUser();
		MockHttpSession session = webLogin(username);
		mockMvc.perform(get("/sbat/profile").session(session)).andExpect(content().string(containsString(username + "@example.com")));
		clearInvocations(emailService);
		forgot(username + "@example.com").andExpect(status().isOk());

		reset(mailedResetToken(username), NEW).andExpect(status().isOk());

		mockMvc.perform(get("/sbat/profile").session(session)).andExpect(redirectedUrl("/sbat/login?expired"));
	}

	@Test
	void aNewSignInEndsTheEarlierOneOfTheSameUserOnly() throws Exception
	{
		String username = activeUser();
		MockHttpSession someoneElse = webLogin(activeUser());
		MockHttpSession first = webLogin(username);
		MockHttpSession second = webLogin(username);

		mockMvc.perform(get("/sbat/profile").session(first)).andExpect(redirectedUrl("/sbat/login?expired"));
		mockMvc.perform(get("/sbat/login").param("expired", "")).andExpect(content().string(containsString("You were signed out")));
		mockMvc.perform(get("/sbat/profile").session(someoneElse)).andExpect(status().isOk());

		// API calls have no session, so they end none.
		mockMvc.perform(get("/api/v1/persons").with(httpBasic(username, OLD)).header("X-api-key", "FX001-test")).andExpect(status().isOk());
		apiLogin(username, OLD).andExpect(status().isOk());
		mockMvc.perform(get("/sbat/profile").session(second)).andExpect(content().string(containsString(username + "@example.com")));
	}

	// ---------------------------------------------------------------------------------------------------- Helpers

	private String signedUpUser() throws Exception
	{
		String username = "pw-" + UUID.randomUUID().toString().substring(0, 8);

		json("/api/v1/auth/signup", "{\"username\":\"" + username + "\",\"email\":\"" + username + "@example.com\",\"password\":\"" + OLD + "\"}")
			.andExpect(status().isOk());

		return username;
	}

	private String activeUser() throws Exception
	{
		String username = signedUpUser();
		String token = Tokens.verificationToken(verificationTokenRepository, username);

		mockMvc.perform(get("/api/v1/auth/verification/" + token)).andExpect(status().isOk());

		return username;
	}

	private String mailedResetToken(String username)
	{
		ArgumentCaptor<Email> mail = ArgumentCaptor.forClass(Email.class);
		verify(emailService, times(1)).sendMail(mail.capture());
		assertThat(mail.getValue().getRecipient()).isEqualTo(username + "@example.com");

		Matcher link = Pattern.compile("/sbat/reset-password\\?token=([\\w-]+)").matcher(mail.getValue().getBody());
		assertThat(link.find()).isTrue();

		return link.group(1);
	}

	private MockHttpSession webLogin(String username) throws Exception
	{
		return (MockHttpSession) mockMvc.perform(formLogin("/sbat/login").userParameter("sbat-username").passwordParam("sbat-password")
					.user(username).password(OLD))
				.andExpect(redirectedUrl("/sbat/index"))
				.andReturn().getRequest().getSession(false);
	}

	private ResultActions json(String path, String body) throws Exception
	{
		return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions apiLogin(String username, String password) throws Exception
	{
		return json("/api/v1/auth/login", "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}");
	}

	private ResultActions forgot(String email) throws Exception
	{
		return json("/api/v1/auth/password/forgot", "{\"email\":\"" + email + "\"}");
	}

	private ResultActions reset(String token, String password) throws Exception
	{
		return json("/api/v1/auth/password/reset", "{\"token\":\"" + token + "\",\"newPassword\":\"" + password + "\"}");
	}

	private ResultActions refresh(String login) throws Exception
	{
		return json("/api/v1/auth/refresh/token", "{\"token\":\"" + JsonPath.read(login, "$.refreshToken") + "\"}");
	}

	private ResultActions change(String accessToken, String current, String replacement) throws Exception
	{
		return mockMvc.perform(post("/api/v1/user/password").header("Authorization", "Bearer " + accessToken)
				.contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"" + current + "\",\"newPassword\":\"" + replacement + "\"}"));
	}

	private static String body(ResultActions result) throws Exception
	{
		return result.andReturn().getResponse().getContentAsString();
	}
}
