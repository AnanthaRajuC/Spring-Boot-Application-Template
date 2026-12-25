package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import io.github.anantharajuc.sbat.core_backend.email.Email;
import io.github.anantharajuc.sbat.core_backend.email.EmailServiceImpl;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.RefreshTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import jakarta.persistence.EntityManagerFactory;

/** Negative cases: what must be refused, hidden or limited. */
@SpringBootTest(properties = {
		"sbat.rate-limit.free=3",
		"sbat.account.mail-requests-per-hour=3",
		"spring.jpa.properties.hibernate.generate_statistics=true"})
@AutoConfigureMockMvc
class SecurityHardeningTests
{
	private static final String PASSWORD = "long-enough-password";
	private static final RequestPostProcessor ADMIN = httpBasic("Admin1", "password");

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private VerificationTokenRepository verificationTokenRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@MockitoBean
	private EmailServiceImpl emailService;

	// ---------------------------------------------------------------------------------------------------- Login throttling

	@Test
	void signingInToOneAccountGivesNoNewGuessesAtAnother() throws Exception
	{
		String mine = activeUser();
		String victim = activeUser();
		RequestPostProcessor attacker = fromIp(address());

		for (int i = 0; i < 4; i++)
		{
			apiLogin(victim, "guess", attacker).andExpect(status().isUnauthorized());
		}
		apiLogin(mine, PASSWORD, attacker).andExpect(status().isOk());
		apiLogin(victim, "guess", attacker).andExpect(status().isUnauthorized());

		// The fifth failure for this name blocks it, the right password included, whatever its case.
		apiLogin(victim, PASSWORD, attacker).andExpect(status().isUnauthorized());
		apiLogin(victim.toUpperCase(), PASSWORD, attacker).andExpect(status().isUnauthorized());
		apiLogin(mine, PASSWORD, attacker).andExpect(status().isOk());
		apiLogin(victim, PASSWORD, fromIp(address())).andExpect(status().isOk());
	}

	@Test
	void tryingManyUsernamesBlocksTheAddress() throws Exception
	{
		String mine = activeUser();
		RequestPostProcessor attacker = fromIp(address());

		for (int i = 0; i < 25; i++)
		{
			apiLogin("nobody-" + i, "guess", attacker).andExpect(status().isUnauthorized());
		}

		apiLogin(mine, PASSWORD, attacker).andExpect(status().isUnauthorized());
	}

	// ---------------------------------------------------------------------------------------------------- Rate limits

	@Test
	void theApiLimitFollowsTheUserNotAHeader() throws Exception
	{
		String token = accessToken(activeUser());

		for (int i = 0; i < 3; i++)
		{
			persons(token, "PX001-" + i).andExpect(status().isOk())
				.andExpect(header().string("X-Rate-Limit-Remaining", String.valueOf(2 - i)));
		}

		persons(token, "another-new-key").andExpect(status().isTooManyRequests())
			.andExpect(header().exists(HttpHeaders.RETRY_AFTER))
			.andExpect(header().exists("X-Rate-Limit-Retry-After-Seconds"));

		persons(accessToken(activeUser()), "PX001-0").andExpect(status().isOk());
		// Administrators are in a higher tier, and no key is needed.
		mockMvc.perform(get("/api/v1/persons").with(ADMIN)).andExpect(status().isOk());
	}

	@Test
	void requestsThatSendMailAreLimitedPerAddress() throws Exception
	{
		RequestPostProcessor caller = fromIp(address());

		for (int i = 0; i < 3; i++)
		{
			json("/api/v1/auth/password/forgot", "{\"email\":\"nobody@example.com\"}", caller).andExpect(status().isOk());
		}

		json("/api/v1/auth/password/forgot", "{\"email\":\"nobody@example.com\"}", caller)
			.andExpect(status().isTooManyRequests()).andExpect(header().exists(HttpHeaders.RETRY_AFTER));
		json("/api/v1/auth/signup", signup(name(), "limit@example.com"), caller).andExpect(status().isTooManyRequests());
		mockMvc.perform(post("/sbat/forgot-password").with(caller).with(csrf()).param("email", "nobody@example.com"))
			.andExpect(status().isTooManyRequests());

		json("/api/v1/auth/password/forgot", "{\"email\":\"nobody@example.com\"}", fromIp(address())).andExpect(status().isOk());
	}

	// ---------------------------------------------------------------------------------------------------- Signup

	@Test
	void signupDoesNotRevealWhetherAnAddressIsRegistered() throws Exception
	{
		String existing = activeUser();
		String newName = name();
		clearInvocations(emailService);
		long users = userRepository.count();

		String forFreeAddress = json("/api/v1/auth/signup", signup(name(), name() + "@example.com"), fromIp(address()))
				.andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
		clearInvocations(emailService);

		json("/api/v1/auth/signup", signup(newName, existing + "@example.com"), fromIp(address()))
			.andExpect(status().isOk()).andExpect(content().string(forFreeAddress));

		assertThat(userRepository.count()).isEqualTo(users + 1);
		assertThat(userRepository.findByUsername(newName)).isEmpty();
		assertThat(sentMail().getRecipient()).isEqualTo(existing + "@example.com");

		// Asking for the same username again answers as it would had the account been created.
		json("/api/v1/auth/signup", signup(newName, name() + "@example.com"), fromIp(address())).andExpect(status().isBadRequest());
	}

	@Test
	void signupCannotChooseRoles() throws Exception
	{
		String username = name();

		json("/api/v1/auth/signup", "{\"username\":\"" + username + "\",\"email\":\"" + username + "@example.com\",\"password\":\"" + PASSWORD
				+ "\",\"enabled\":true,\"roles\":[{\"name\":\"ROLE_ADMIN\"}]}", fromIp(address())).andExpect(status().isOk());

		var user = userRepository.findByUsername(username).orElseThrow();
		assertThat(user.getRoles()).extracting(role -> role.getName()).containsExactly("ROLE_PERSON");
		assertThat(user.isEnabled()).isFalse();
	}

	// ---------------------------------------------------------------------------------------------------- Tokens

	@Test
	void theMailedVerificationLinkWorksAndOnlyHashesAreStored() throws Exception
	{
		String username = name();
		clearInvocations(emailService);
		json("/api/v1/auth/signup", signup(username, username + "@example.com"), fromIp(address())).andExpect(status().isOk());

		Matcher link = Pattern.compile("/api/v1/auth/verification/([\\w-]+)").matcher(sentMail().getBody());
		assertThat(link.find()).isTrue();
		assertThat(verificationTokenRepository.findByUserUsername(username).orElseThrow().getToken())
			.hasSize(64).isNotEqualTo(link.group(1));

		mockMvc.perform(get("/api/v1/auth/verification/" + link.group(1))).andExpect(content().string(containsString("Account Activated")));

		String refreshToken = JsonPath.read(login(username), "$.refreshToken");
		assertThat(refreshTokenRepository.findByToken(refreshToken)).isEmpty();
	}

	@Test
	void aRefreshTokenUsedByManyRequestsAtOnceWorksOnce() throws Exception
	{
		String username = activeUser();

		for (int round = 0; round < 5; round++)
		{
			String body = "{\"token\":\"" + JsonPath.read(login(username), "$.refreshToken") + "\"}";

			assertThat(atOnce(() -> json("/api/v1/auth/refresh/token", body, fromIp(address())).andReturn().getResponse().getStatus()))
				.containsOnlyOnce(200).containsOnly(200, 401);
		}
	}

	@Test
	void aResetLinkUsedByManyRequestsAtOnceWorksOnce() throws Exception
	{
		String username = activeUser();
		clearInvocations(emailService);
		json("/api/v1/auth/password/forgot", "{\"email\":\"" + username + "@example.com\"}", fromIp(address())).andExpect(status().isOk());
		Matcher link = Pattern.compile("token=([\\w-]+)").matcher(sentMail().getBody());
		assertThat(link.find()).isTrue();
		String body = "{\"token\":\"" + link.group(1) + "\",\"newPassword\":\"another-long-password\"}";

		assertThat(atOnce(() -> json("/api/v1/auth/password/reset", body, fromIp(address())).andReturn().getResponse().getStatus()))
			.containsOnlyOnce(200).containsOnly(200, 400);
	}

	// ---------------------------------------------------------------------------------------------------- Users

	@Test
	void theNameOfADeletedUserIsNotGivenOutAgain() throws Exception
	{
		String username = activeUser();
		String token = accessToken(username);
		MockHttpSession session = (MockHttpSession) mockMvc.perform(formLogin("/sbat/login").user("sbat-username", username).password("sbat-password", PASSWORD))
				.andReturn().getRequest().getSession(false);

		mockMvc.perform(delete("/rbac/user/" + username).with(ADMIN)).andExpect(status().isOk());

		mockMvc.perform(get("/sbat/profile").session(session)).andExpect(redirectedUrl("/sbat/login?expired"));
		persons(token, "-").andExpect(status().isUnauthorized());
		json("/api/v1/auth/signup", signup(username.toUpperCase(), name() + "@example.com"), fromIp(address())).andExpect(status().isBadRequest());
		createUser(username, PASSWORD).andExpect(status().isBadRequest());
	}

	@Test
	void namesTheApplicationWritesCannotBeRegistered() throws Exception
	{
		for (String reserved : new String[] {"system", "Installation", "anonymousUser"})
		{
			json("/api/v1/auth/signup", signup(reserved, name() + "@example.com"), fromIp(address())).andExpect(status().isBadRequest());
		}
	}

	@Test
	void adminEndpointsAreForAdministratorsOnly() throws Exception
	{
		String ordinary = activeUser();
		String token = "Bearer " + accessToken(ordinary);

		for (var request : List.of(
				get("/rbac/user"), get("/rbac/user/Admin1"), delete("/rbac/user/johndoe"),
				post("/rbac/user").contentType(MediaType.APPLICATION_JSON).content("{}"),
				get("/actuator/metrics"), get("/actuator/prometheus"), get("/actuator/customActuatorEndpoint")))
		{
			mockMvc.perform(request).andExpect(status().isUnauthorized());
			mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden());
		}

		assertThat(userRepository.findByUsername("johndoe")).isPresent();
		// Nobody reads another user's record.
		mockMvc.perform(get("/api/v1/user/username/Admin1").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden());
		mockMvc.perform(get("/api/v1/user/username/" + ordinary).header(HttpHeaders.AUTHORIZATION, token).header("X-api-key", "secret"))
			.andExpect(status().isOk())
			.andExpect(header().doesNotExist("X-api-key"))
			.andExpect(content().string(not(containsString("password"))));
	}

	@Test
	void administratorsCannotCreateUsersWithWeakPasswords() throws Exception
	{
		createUser(name(), "x").andExpect(status().isBadRequest());
	}

	@Test
	void theUserListIsPaged() throws Exception
	{
		activeUser();

		mockMvc.perform(get("/rbac/user?size=2").with(ADMIN))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(header().string("X-Total-Count", String.valueOf(userRepository.count())));
		mockMvc.perform(get("/api/v1/persons?size=5000").with(ADMIN))
			.andExpect(jsonPath("$.page.size").value(100));
	}

	@Test
	void loadingUsersDoesNotTakeAQueryForEach() throws Exception
	{
		for (int i = 0; i < 10; i++)
		{
			activeUser();
		}
		Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();

		mockMvc.perform(get("/rbac/user").with(ADMIN)).andExpect(status().isOk());

		// The caller, the page, its count, and the roles and permissions in batches.
		assertThat(statistics.getPrepareStatementCount()).isLessThanOrEqualTo(10);
	}

	// ---------------------------------------------------------------------------------------------------- Pages and data

	@Test
	void theProfileShowsRoleNames() throws Exception
	{
		String username = activeUser();
		MockHttpSession session = (MockHttpSession) mockMvc.perform(formLogin("/sbat/login").user("sbat-username", username).password("sbat-password", PASSWORD))
				.andReturn().getRequest().getSession(false);

		mockMvc.perform(get("/sbat/profile").session(session))
			.andExpect(content().string(containsString(">ROLE_PERSON<")))
			.andExpect(content().string(not(containsString("Role("))));
	}

	@Test
	void datesBeforeStandardTimeKeepTheirDay() throws Exception
	{
		TimeZone before = TimeZone.getDefault();
		// Its offset had odd seconds until 1906, which java.sql.Date turns into the day before.
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
		try
		{
			String id = name();
			String created = mockMvc.perform(post("/api/v1/persons").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
					.content("{\"name\":\"Long Ago\",\"username\":\"" + id + "\",\"phone\":" + ThreadLocalRandom.current().nextLong(1_000_000_000L, 9_999_999_999L)
							+ ",\"emailPrimary\":\"" + id + "@example.com\",\"gender\":\"FEMALE\",\"dob\":\"1900-01-01\"}"))
					.andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();

			mockMvc.perform(get("/api/v1/persons/" + JsonPath.read(created, "$.id")).with(ADMIN))
				.andExpect(jsonPath("$.dob").value("1900-01-01"));
		}
		finally
		{
			TimeZone.setDefault(before);
		}
	}

	// ---------------------------------------------------------------------------------------------------- Helpers

	private interface Call
	{
		int status() throws Exception;
	}

	private static List<Integer> atOnce(Call call) throws Exception
	{
		int threads = 8;
		ExecutorService pool = Executors.newFixedThreadPool(threads);
		CyclicBarrier barrier = new CyclicBarrier(threads);
		try
		{
			List<Future<Integer>> results = new ArrayList<>();
			for (int i = 0; i < threads; i++)
			{
				results.add(pool.submit(() -> {
					barrier.await();
					return call.status();
				}));
			}
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> result : results)
			{
				statuses.add(result.get());
			}
			return statuses;
		}
		finally
		{
			pool.shutdown();
		}
	}

	private static String name()
	{
		return "sec-" + UUID.randomUUID().toString().substring(0, 8);
	}

	private static String address()
	{
		ThreadLocalRandom random = ThreadLocalRandom.current();
		return "10." + random.nextInt(256) + "." + random.nextInt(256) + "." + random.nextInt(256);
	}

	private static RequestPostProcessor fromIp(String address)
	{
		return request -> {
			request.setRemoteAddr(address);
			return request;
		};
	}

	private static String signup(String username, String email)
	{
		return "{\"username\":\"" + username + "\",\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}";
	}

	private String activeUser() throws Exception
	{
		String username = name();
		json("/api/v1/auth/signup", signup(username, username + "@example.com"), fromIp(address())).andExpect(status().isOk());
		mockMvc.perform(get("/api/v1/auth/verification/" + Tokens.verificationToken(verificationTokenRepository, username)))
			.andExpect(status().isOk());
		return username;
	}

	private Email sentMail()
	{
		ArgumentCaptor<Email> mail = ArgumentCaptor.forClass(Email.class);
		verify(emailService, times(1)).sendMail(mail.capture());
		return mail.getValue();
	}

	private ResultActions createUser(String username, String password) throws Exception
	{
		return mockMvc.perform(post("/rbac/user").with(ADMIN).contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"" + username + "\",\"email\":\"" + name() + "@example.com\",\"password\":\"" + password
						+ "\",\"enabled\":true,\"roles\":[{\"name\":\"ROLE_PERSON\"}]}"));
	}

	private ResultActions json(String path, String body, RequestPostProcessor caller) throws Exception
	{
		return mockMvc.perform(post(path).with(caller).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private ResultActions apiLogin(String username, String password, RequestPostProcessor caller) throws Exception
	{
		return json("/api/v1/auth/login", "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}", caller);
	}

	private String login(String username) throws Exception
	{
		return apiLogin(username, PASSWORD, fromIp(address())).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
	}

	private String accessToken(String username) throws Exception
	{
		return JsonPath.read(login(username), "$.authenticationToken");
	}

	private ResultActions persons(String token, String apiKey) throws Exception
	{
		return mockMvc.perform(get("/api/v1/persons").header(HttpHeaders.AUTHORIZATION, "Bearer " + token).header("X-api-key", apiKey));
	}
}
