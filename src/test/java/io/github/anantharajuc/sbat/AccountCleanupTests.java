package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.jayway.jsonpath.JsonPath;

import io.github.anantharajuc.sbat.core_backend.email.EmailServiceImpl;
import io.github.anantharajuc.sbat.core_backend.security.TokenHash;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationToken;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.RefreshTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.AccountCleanup;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;

@SpringBootTest(properties="sbat.account.email-cooldown=1s")
@AutoConfigureMockMvc
class AccountCleanupTests
{
	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private VerificationTokenRepository verificationTokenRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private AccountCleanup accountCleanup;

	@Autowired
	private JdbcTemplate jdbc;

	@MockitoBean
	private EmailServiceImpl emailService;

	@Test
	void theVerificationEmailCanBeSentAgain() throws Exception
	{
		String username = signup();
		String first = Tokens.verificationToken(verificationTokenRepository, username);
		clearInvocations(emailService);

		// Too soon after the first e-mail.
		resend(username + "@example.com");
		verify(emailService, never()).sendMail(any());

		Thread.sleep(1500);
		resend("nobody@example.com");
		verify(emailService, never()).sendMail(any());
		resend(username.toUpperCase() + "@example.com");
		verify(emailService).sendMail(any());

		String second = Tokens.verificationToken(verificationTokenRepository, username);
		assertThat(second).isNotEqualTo(first);
		verifyLink(first, "invalid verification token");
		verifyLink(second, "Account Activated");

		// Nothing to resend once confirmed.
		Thread.sleep(1500);
		clearInvocations(emailService);
		resend(username + "@example.com");
		verify(emailService, never()).sendMail(any());
	}

	@Test
	void cleanUpRemovesOnlyWhatCanNoLongerBeUsed() throws Exception
	{
		String abandoned = signup();
		expire(tokenOf(abandoned), Duration.ofDays(2));
		String recent = signup();
		expire(tokenOf(recent), Duration.ofMinutes(5));
		String active = signup();
		expire(tokenOf(active), Duration.ofDays(-1));
		verifyLink(Tokens.verificationToken(verificationTokenRepository, active), "Account Activated");

		String oldToken = refreshTokenOf(active);
		String newToken = refreshTokenOf(active);
		jdbc.update("update sbat_auth_refresh_token set created_date = ? where token = ?",
				Timestamp.from(Instant.now().minus(Duration.ofDays(30))), TokenHash.of(oldToken));

		accountCleanup.run();

		assertThat(userRepository.findByUsername(abandoned)).isEmpty();
		assertThat(userRepository.findByUsername(recent)).isPresent();
		assertThat(userRepository.findByUsername(active)).isPresent();
		assertThat(refreshTokenRepository.findByToken(TokenHash.of(oldToken))).isEmpty();
		assertThat(refreshTokenRepository.findByToken(TokenHash.of(newToken))).isPresent();

		// The name and address are free again.
		signup(abandoned);
	}

	// ---------------------------------------------------------------------------------------------------- Helpers

	private String signup() throws Exception
	{
		return signup("clean-" + UUID.randomUUID().toString().substring(0, 8));
	}

	private String signup(String username) throws Exception
	{
		json("/api/v1/auth/signup", "{\"username\":\"" + username + "\",\"email\":\"" + username + "@example.com\",\"password\":\"long-enough-password\"}");

		return username;
	}

	private VerificationToken tokenOf(String username)
	{
		return verificationTokenRepository.findByUserUsername(username).orElseThrow();
	}

	private void expire(VerificationToken token, Duration ago)
	{
		token.setExpiryDate(Instant.now().minus(ago));
		verificationTokenRepository.save(token);
	}

	private void verifyLink(String token, String answer) throws Exception
	{
		mockMvc.perform(get("/api/v1/auth/verification/" + token))
			.andExpect(content().string(org.hamcrest.Matchers.containsString(answer)));
	}

	private void resend(String email) throws Exception
	{
		json("/api/v1/auth/verification/resend", "{\"email\":\"" + email + "\"}");
	}

	private String refreshTokenOf(String username) throws Exception
	{
		return JsonPath.read(json("/api/v1/auth/login", "{\"username\":\"" + username + "\",\"password\":\"long-enough-password\"}"), "$.refreshToken");
	}

	private String json(String path, String body) throws Exception
	{
		return mockMvc.perform(post(path).contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
	}
}
