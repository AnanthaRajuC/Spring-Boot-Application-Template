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

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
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
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.InternalAuthenticationServiceException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.jayway.jsonpath.JsonPath;

import io.github.anantharajuc.sbat.core_backend.email.Email;
import io.github.anantharajuc.sbat.core_backend.infra.exception.ApiExceptionHandler;
import io.github.anantharajuc.sbat.core_backend.security.TokenHash;
import io.github.anantharajuc.sbat.core_backend.security.SecurityProperties;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationToken;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationTokenEnum;
import io.github.anantharajuc.sbat.core_backend.email.EmailServiceImpl;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.RefreshTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.jwt.service.RefreshTokenServiceImpl;
import io.github.anantharajuc.sbat.core_backend.security.user.AccountCleanup;
import io.github.anantharajuc.sbat.core_backend.security.user.UserPrincipal;
import io.github.anantharajuc.sbat.core_backend.security.user.authentication.CurrentPasswordSuccessHandler;
import io.github.anantharajuc.sbat.core_backend.security.user.model.ReservedUsername;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.ReservedUsernameRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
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
	private JwtEncoder jwtEncoder;

	@Autowired
	private SecurityProperties securityProperties;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private VerificationTokenRepository verificationTokenRepository;

	@Autowired
	private RefreshTokenRepository refreshTokenRepository;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	@Autowired
	private ReservedUsernameRepository reservedUsernameRepository;

	@Autowired
	private RefreshTokenServiceImpl refreshTokenService;

	@Autowired
	private CurrentPasswordSuccessHandler successHandler;

	@Autowired
	private AccountCleanup accountCleanup;

	@Autowired
	private MeterRegistry meterRegistry;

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

	@Test
	void requestsSentAtOnceGetNoMoreGuesses() throws Exception
	{
		String victim = activeUser();
		RequestPostProcessor attacker = fromIp(address());
		Counter checked = meterRegistry.counter("sbat.login.failures");
		double before = checked.count();

		assertThat(atOnce(40, () -> apiLogin(victim, "guess", attacker).andReturn().getResponse().getStatus())).containsOnly(401);
		assertThat(checked.count() - before).isEqualTo(5);
	}

	@Test
	void manyRequestsAtOnceWithTheRightPasswordAllSucceed() throws Exception
	{
		String username = activeUser();
		RequestPostProcessor caller = fromIp(address());

		// One failure short of blocking the address, which leaves room for a single guess at a time.
		for (int i = 0; i < 24; i++)
		{
			apiLogin("nobody-" + i, "guess", caller).andExpect(status().isUnauthorized());
		}

		assertThat(atOnce(100, () -> mockMvc.perform(get("/api/v1/user/username/" + username).with(caller).with(httpBasic(username, PASSWORD)))
				.andReturn().getResponse().getStatus())).containsOnly(200);
	}

	@Test
	void aPasswordThatProvedRightIsRefusedOnceBlocked() throws Exception
	{
		String username = activeUser();
		RequestPostProcessor caller = fromIp(address());
		apiLogin(username, PASSWORD, caller).andExpect(status().isOk());

		for (int i = 0; i < 5; i++)
		{
			apiLogin(username, "guess", caller).andExpect(status().isUnauthorized());
		}

		apiLogin(username, PASSWORD, caller).andExpect(status().isUnauthorized());
	}

	@Test
	void otherSpellingsOfANameShareItsLimit() throws Exception
	{
		String username = activeUser();
		RequestPostProcessor attacker = fromIp(address());
		// A soft hyphen: MySQL finds the same account with it, the others find none. Neither may give more than five tries
		// at the account.
		String variant = username.substring(0, 2) + "\u00ad" + username.substring(2);

		for (int i = 0; i < 5; i++)
		{
			apiLogin(username, "guess", attacker).andExpect(status().isUnauthorized());
		}

		apiLogin(variant, PASSWORD, attacker).andExpect(status().isUnauthorized());
		// Nor does another spelling log in from an address that is not blocked.
		apiLogin(variant, PASSWORD, fromIp(address())).andExpect(status().isUnauthorized());
		apiLogin(username.replace('c', '\u00e7'), PASSWORD, fromIp(address())).andExpect(status().isUnauthorized());
		apiLogin(username.toUpperCase(), "guess", fromIp(address())).andExpect(status().isUnauthorized());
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
	void signingInDoesNotTellWhetherTheSignupCreatedAnAccount() throws Exception
	{
		String existing = activeUser();
		String probeOfTaken = name();
		String probeOfFree = name();
		json("/api/v1/auth/signup", signup(probeOfTaken, existing + "@example.com"), fromIp(address())).andExpect(status().isOk());
		json("/api/v1/auth/signup", signup(probeOfFree, probeOfFree + "@example.com"), fromIp(address())).andExpect(status().isOk());

		// The second one exists, disabled. Neither the right nor a wrong password may show it, nor may the throttling.
		for (String password : new String[] {PASSWORD, "wrong-password"})
		{
			assertThat(answer(probeOfFree, password, fromIp(address()))).isEqualTo(answer(probeOfTaken, password, fromIp(address())));
		}
		for (String probe : new String[] {probeOfTaken, probeOfFree})
		{
			RequestPostProcessor caller = fromIp(address());
			Counter blocked = meterRegistry.counter("sbat.login.blocked");
			double before = blocked.count();

			for (int i = 0; i < 6; i++)
			{
				apiLogin(probe, PASSWORD, caller).andExpect(status().isUnauthorized());
			}
			assertThat(blocked.count() - before).isEqualTo(1);
			// Another spelling of the name is counted on its own, whether or not the account exists.
			assertThat(answer(probe.replace('c', '\u00e7'), PASSWORD, caller)).isEqualTo("401 Bad credentials");
		}
	}

	@Test
	void aHeldNameLastsAsLongAsAnUnverifiedAccount() throws Exception
	{
		String existing = activeUser();
		String held = name();
		json("/api/v1/auth/signup", signup(held, existing + "@example.com"), fromIp(address())).andExpect(status().isOk());

		ReservedUsername reservation = reservedUsernameRepository.findById(held).orElseThrow();
		// 10 minutes for the link, then 24 hours until an unverified account is removed.
		assertThat(reservation.getExpiryDate()).isBetween(Instant.now().plus(Duration.ofHours(24)), Instant.now().plus(Duration.ofHours(25)));

		reservation.extendTo(Instant.now().minusSeconds(1));
		reservedUsernameRepository.save(reservation);
		accountCleanup.run();

		json("/api/v1/auth/signup", signup(held, name() + "@example.com"), fromIp(address())).andExpect(status().isOk());
	}

	@Test
	void racingForOneNameDoesNotTellWhetherAnAddressIsRegistered() throws Exception
	{
		String existing = activeUser();

		for (String address : new String[] {existing + "@example.com", name() + "@example.com"})
		{
			for (int round = 0; round < 3; round++)
			{
				String wanted = name();
				AtomicInteger turn = new AtomicInteger();
				List<Integer> statuses = atOnce(2, () -> json("/api/v1/auth/signup",
						signup(wanted, turn.getAndIncrement() == 0 ? address : name() + "@example.com"), fromIp(address()))
						.andReturn().getResponse().getStatus());

				// One of the two always fails, as a conflict or because the name is already gone.
				assertThat(statuses).containsOnlyOnce(200).containsAnyOf(400, 409);
			}
		}
	}

	@Test
	void simultaneousSignupsMakeOneAccountForAnAddress() throws Exception
	{
		String address = name() + "@example.com";
		long users = userRepository.count();

		assertThat(atOnce(() -> json("/api/v1/auth/signup", signup(name(), address), fromIp(address())).andReturn().getResponse().getStatus()))
			.containsOnly(200);
		assertThat(userRepository.count()).isEqualTo(users + 1);
	}

	@Test
	void askingForTheMailAgainExtendsAHeldNameWheneverItWouldExtendAnAccount() throws Exception
	{
		String owner = "pin-" + name();
		json("/api/v1/auth/signup", signup(owner, owner + "@example.com"), fromIp(address())).andExpect(status().isOk());
		String held = name();
		json("/api/v1/auth/signup", signup(held, owner + "@example.com"), fromIp(address())).andExpect(status().isOk());

		// A dotless i: some databases take it for the same address.
		for (String spelling : new String[] {owner.toUpperCase() + "@example.com", owner.replace('i', '\u0131') + "@example.com"})
		{
			ReservedUsername reservation = reservedUsernameRepository.findById(held).orElseThrow();
			reservation.extendTo(Instant.now().plus(Duration.ofHours(1)));
			reservedUsernameRepository.save(reservation);
			boolean matches = userRepository.findFirstByEmailIgnoreCase(spelling).isPresent();

			json("/api/v1/auth/verification/resend", "{\"email\":\"" + spelling + "\"}", fromIp(address())).andExpect(status().isOk());

			assertThat(reservedUsernameRepository.findById(held).orElseThrow().getExpiryDate()
					.isAfter(Instant.now().plus(Duration.ofHours(2)))).isEqualTo(matches);
		}
	}

	@Test
	void addressesADatabaseMightRespellAreRefused() throws Exception
	{
		String existing = activeUser();

		// Soft hyphens, which MySQL ignores: enough of them used to overflow the column only for an unknown address.
		for (String email : new String[] {existing + "@exam\u00adple.com", existing + "@exam" + "\u00ad".repeat(300) + "ple.com",
				"j\u00f6rg@example.com", "a@" + ("b".repeat(60) + ".").repeat(5) + "com"})
		{
			json("/api/v1/auth/signup", signup(name(), email), fromIp(address())).andExpect(status().isBadRequest());
		}
	}

	@Test
	void askingForTheMailAgainExtendsAHeldNameWithNoAccountBehindTheAddress() throws Exception
	{
		String first = name();
		String email = first + "@example.com";
		json("/api/v1/auth/signup", signup(first, email), fromIp(address())).andExpect(status().isOk());
		String held = name();
		json("/api/v1/auth/signup", signup(held, email), fromIp(address())).andExpect(status().isOk());

		// The unverified account goes, the held name stays for the moment.
		userRepository.findByUsername(first).ifPresent(user -> {
			verificationTokenRepository.delete(verificationTokenRepository.findByUserUsername(first).orElseThrow());
			userRepository.delete(user);
		});
		ReservedUsername reservation = reservedUsernameRepository.findById(held).orElseThrow();
		reservation.extendTo(Instant.now().plus(Duration.ofHours(1)));
		reservedUsernameRepository.save(reservation);

		json("/api/v1/auth/verification/resend", "{\"email\":\"" + email + "\"}", fromIp(address())).andExpect(status().isOk());

		assertThat(reservedUsernameRepository.findById(held).orElseThrow().getExpiryDate()).isAfter(Instant.now().plus(Duration.ofHours(2)));
	}

	@Test
	void cleaningUpAnAccountKeepsANameReservedForGood() throws Exception
	{
		// An account from before the name was reserved, never verified.
		User legacy = new User();
		legacy.setUsername("system");
		legacy.setEmail(name() + "@example.com");
		legacy.setRoles(new ArrayList<>());
		userRepository.save(legacy);
		VerificationToken token = new VerificationToken();
		token.setUser(legacy);
		token.setToken(TokenHash.of(name()));
		token.setStatus(VerificationTokenEnum.UNVERIFIED);
		token.setExpiryDate(Instant.now().minus(Duration.ofDays(2)));
		verificationTokenRepository.save(token);

		accountCleanup.run();

		assertThat(userRepository.findByUsername("system")).isEmpty();
		json("/api/v1/auth/signup", signup("system", name() + "@example.com"), fromIp(address())).andExpect(status().isBadRequest());
	}

	@Test
	void aLoginDoesNotRepeatWhatTheDatabaseSaid() throws Exception
	{
		assertThat(answer("a\\u0000b", PASSWORD, fromIp(address()))).isEqualTo("401 Bad credentials");

		assertThat(new ApiExceptionHandler()
				.handleBrokenAuthentication(new InternalAuthenticationServiceException("select * from secrets"))
				.getDetail()).doesNotContain("select");
	}

	@Test
	void anOldPasswordSentByABusyClientDoesNotBlockItsAddress() throws Exception
	{
		String username = activeUser();
		String other = activeUser();
		RequestPostProcessor shared = fromIp(address());
		apiLogin(username, PASSWORD, shared).andExpect(status().isOk());
		mockMvc.perform(post("/api/v1/user/password").with(httpBasic(username, PASSWORD)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"another-long-password\"}"))
			.andExpect(status().isNoContent());

		assertThat(atOnce(60, () -> apiLogin(username, PASSWORD, shared).andReturn().getResponse().getStatus())).containsOnly(401);

		apiLogin(other, PASSWORD, shared).andExpect(status().isOk());
	}

	@Test
	void usernamesHoldPlainCharactersOnly() throws Exception
	{
		for (String username : new String[] {"zz\u0131", "j\u00e4ne", "with space", "soft\u00adhyphen"})
		{
			json("/api/v1/auth/signup", signup(username, name() + "@example.com"), fromIp(address())).andExpect(status().isBadRequest());
			createUser(username, PASSWORD).andExpect(status().isBadRequest());
		}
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

	@Test
	void aSignInThatRacedAPasswordChangeIsUseless() throws Exception
	{
		String username = activeUser();
		User before = userRepository.findByUsername(username).orElseThrow();

		mockMvc.perform(post("/api/v1/user/password").with(httpBasic(username, PASSWORD)).contentType(MediaType.APPLICATION_JSON)
				.content("{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"another-long-password\"}"))
			.andExpect(status().isNoContent());

		// A login that checked the old password before the change, and stored its refresh token after it.
		String late = refreshTokenService.generateRefreshToken(username, before.getTokenVersion()).token();
		json("/api/v1/auth/refresh/token", "{\"token\":\"" + late + "\"}", fromIp(address())).andExpect(status().isUnauthorized());

		// The same in the web UI, where the session is created after the password check.
		UserPrincipal stale = new UserPrincipal(before);
		MockHttpServletResponse response = new MockHttpServletResponse();
		successHandler.onAuthenticationSuccess(new MockHttpServletRequest(), response,
				UsernamePasswordAuthenticationToken.authenticated(stale, null, stale.getAuthorities()));
		assertThat(response.getRedirectedUrl()).isEqualTo("/sbat/login?error");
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
		return atOnce(8, call);
	}

	private static List<Integer> atOnce(int threads, Call call) throws Exception
	{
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

	private String answer(String username, String password, RequestPostProcessor caller) throws Exception
	{
		var response = apiLogin(username, password, caller).andReturn().getResponse();
		return response.getStatus() + " " + JsonPath.read(response.getContentAsString(), "$.detail");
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

	@Test
	void tokensOfAnotherIssuerAreRefused() throws Exception
	{
		callWithTokenIssuedBy(securityProperties.jwt().issuer()).andExpect(status().isOk());
		callWithTokenIssuedBy("another-application").andExpect(status().isUnauthorized());
		callWithTokenIssuedBy(null).andExpect(status().isUnauthorized());
	}

	/** Signed with the application's own key, so that only the issuer differs. */
	private ResultActions callWithTokenIssuedBy(String issuer) throws Exception
	{
		JwtClaimsSet.Builder claims = JwtClaimsSet.builder().subject("Admin1").expiresAt(Instant.now().plusSeconds(300));
		if (issuer != null)
		{
			claims.issuer(issuer);
		}
		String token = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(SignatureAlgorithm.RS256).build(), claims.build()))
				.getTokenValue();

		return mockMvc.perform(get("/rbac/user").header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
	}
}
