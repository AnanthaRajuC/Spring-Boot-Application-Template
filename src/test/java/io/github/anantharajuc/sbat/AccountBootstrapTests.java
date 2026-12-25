package io.github.anantharajuc.sbat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

import com.jayway.jsonpath.JsonPath;

import io.github.anantharajuc.sbat.core_backend.security.SecurityProperties;
import io.github.anantharajuc.sbat.core_backend.security.user.bootstrap.AccountBootstrap;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.RoleRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;

/**
 * Account setup as it happens outside of local development: demo accounts off, administrator from configuration.
 * Uses its own in-memory database, so that disabling accounts does not affect the other tests.
 */
@SpringBootTest(properties = {
		"spring.datasource.url=jdbc:h2:mem:sbat-bootstrap;MODE=MySQL;DATABASE_TO_LOWER=TRUE;NON_KEYWORDS=USER,VALUE;DB_CLOSE_DELAY=-1",
		"sbat.security.demo-users-enabled=false",
		"sbat.security.admin.password=a-long-admin-password"})
@AutoConfigureMockMvc
class AccountBootstrapTests
{
	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private UserRepository userRepository;

	@Autowired
	private RoleRepository roleRepository;

	@Autowired
	private PasswordEncoder passwordEncoder;

	@Autowired
	private TransactionTemplate transactionTemplate;

	@Autowired
	private AccountBootstrap accountBootstrap;

	@Test
	void demoAccountsAreDisabled() throws Exception
	{
		for (String username : List.of("johndoe", "janedoe", "Admin1", "Admin2", "AdminTrainee1", "AdminTrainee2"))
		{
			assertThat(userRepository.findByUsername(username)).get().extracting(User::isEnabled).as(username).isEqualTo(false);
		}

		mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"Admin1\",\"password\":\"password\"}"))
			.andExpect(status().isUnauthorized());
	}

	@Test
	void configuredAdministratorCanUseAdminEndpoints() throws Exception
	{
		String response = mockMvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
				.content("{\"username\":\"admin\",\"password\":\"a-long-admin-password\"}"))
			.andExpect(status().isOk())
			.andReturn().getResponse().getContentAsString();

		mockMvc.perform(get("/rbac/user").header(HttpHeaders.AUTHORIZATION, "Bearer " + JsonPath.<String>read(response, "$.authenticationToken")))
			.andExpect(status().isOk());
	}

	@Test
	void loginPageDoesNotSuggestCredentials() throws Exception
	{
		mockMvc.perform(get("/sbat/login"))
			.andExpect(status().isOk())
			.andExpect(content().string(Matchers.not(Matchers.containsString("Admin1"))))
			.andExpect(content().string(Matchers.not(Matchers.containsString("value=\"password\""))));
	}

	@Test
	void restartKeepsChangedPasswordsAndExistingAdministrator()
	{
		setPasswordAndEnable("janedoe", "a-password-of-my-own");
		setPasswordAndEnable("johndoe", "password");
		String adminHash = userRepository.findByUsername("admin").orElseThrow().getPassword();
		long users = userRepository.count();

		accountBootstrap.afterSingletonsInstantiated();

		assertThat(userRepository.findByUsername("janedoe").orElseThrow().isEnabled()).isTrue();
		assertThat(userRepository.findByUsername("johndoe").orElseThrow().isEnabled()).isFalse();
		assertThat(userRepository.findByUsername("admin").orElseThrow().getPassword()).isEqualTo(adminHash);
		assertThat(userRepository.count()).isEqualTo(users);
	}

	@Test
	void shortAdministratorPasswordStopsStartup()
	{
		SecurityProperties properties = new SecurityProperties(null, null, null, 5, 25, null, false, false,
				new SecurityProperties.Admin("second-admin", "second@example.com", "too-short"));

		AccountBootstrap bootstrap = new AccountBootstrap(properties, userRepository, roleRepository, passwordEncoder, transactionTemplate);

		assertThatIllegalStateException().isThrownBy(bootstrap::afterSingletonsInstantiated).withMessageContaining("at least 12");
		assertThat(userRepository.findByUsername("second-admin")).isEmpty();
	}

	private void setPasswordAndEnable(String username, String password)
	{
		User user = userRepository.findByUsername(username).orElseThrow();
		user.setPassword(passwordEncoder.encode(password));
		user.setEnabled(true);
		userRepository.save(user);
	}
}
