package io.github.anantharajuc.sbat.core_backend.security;

import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.ServletListenerRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.DefaultAuthenticationEventPublisher;
import org.springframework.security.authentication.ProviderManager;
import io.github.anantharajuc.sbat.core_backend.security.user.authentication.CurrentPasswordSuccessHandler;
import io.github.anantharajuc.sbat.core_backend.security.user.authentication.ThrottledAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.HttpSessionEventPublisher;
import org.springframework.util.StringUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import io.github.anantharajuc.sbat.core_backend.security.user.UserPrincipalService;
import lombok.extern.log4j.Log4j2;

/**
 * Application Security Configuration.
 *
 * Two filter chains are configured:
 * <ul>
 * <li>REST API, RBAC and actuator endpoints: stateless, authenticated with a JWT bearer token (issued by
 * {@code /api/v1/auth/login}) or HTTP Basic.</li>
 * <li>Everything else (the Thymeleaf UI): form login with an HTTP session, remember-me and CSRF protection.</li>
 * </ul>
 *
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 *
 */
@Log4j2
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class ApplicationSecurityConfiguration
{
	/** Public URLs of the web UI. */
	private static final String[] PUBLIC_MATCHERS =
	{
			"/",
			"/webjars/**",
			"/css/**",
			"/js/**",
			"/fonts/**",
			"/images/**",
			"/favicon.ico",
			"/error",
			"/403",
			"/sbat/index/**",
			"/sbat/login",
			"/sbat/forgot-password",
			"/sbat/reset-password",
			"/lang"
	};

	/** OpenAPI document and Swagger UI, disabled in the production profile. */
	private static final String[] API_DOCS_MATCHERS =
	{
			"/v3/api-docs/**",
			"/swagger-ui/**",
			"/swagger-ui.html"
	};

	@Bean
	@Order(1)
	public SecurityFilterChain apiSecurityFilterChain(HttpSecurity http, JwtUserAuthenticationConverter jwtUserAuthenticationConverter,
													  @Value("${sbat.cors.allowed-origins:}") List<String> allowedOrigins)
	{
		// Without any configured origin, browsers only let pages served by this application call the API.
		if (!allowedOrigins.isEmpty())
		{
			http.cors(cors -> cors.configurationSource(corsConfigurationSource(allowedOrigins)));
		}

		http
			.securityMatcher("/api/**", "/rbac/**", "/actuator/**")
			.authorizeHttpRequests(authorize -> authorize
				.requestMatchers("/api/v1/auth/**").permitAll()
				.requestMatchers("/api/generic-hello", "/api/personalized-hello").permitAll()
				.requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
				.requestMatchers("/actuator/**").hasRole("ADMIN")
				.requestMatchers("/rbac/**").hasRole("ADMIN")
				.anyRequest().authenticated())
			// Stateless API authenticated by a header, not a cookie, so CSRF protection does not apply.
			.csrf(csrf -> csrf.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.httpBasic(Customizer.withDefaults())
			.oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(jwtUserAuthenticationConverter)));

		return http.build();
	}

	/** Lets pages of the given origins call the API with a bearer token. Cookies are not allowed across origins. */
	private static CorsConfigurationSource corsConfigurationSource(List<String> allowedOrigins)
	{
		CorsConfiguration configuration = new CorsConfiguration();
		configuration.setAllowedOrigins(allowedOrigins);
		configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
		// X-api-key is no longer read, but browser clients that still send it must pass the preflight.
		configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-api-key", "X-Request-Id"));
		configuration.setExposedHeaders(List.of("Location", "X-Request-Id", "X-Total-Count", "Retry-After",
				"X-Rate-Limit-Remaining", "X-Rate-Limit-Retry-After-Seconds"));

		UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
		source.registerCorsConfiguration("/**", configuration);

		return source;
	}

	@Bean
	@Order(2)
	public SecurityFilterChain webSecurityFilterChain(HttpSecurity http,
													  UserPrincipalService userPrincipalService,
													  SecurityProperties securityProperties,
													  CurrentPasswordSuccessHandler successHandler,
													  @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled,
													  @Value("${spring.h2.console.path:/h2-console}") String h2ConsolePath)
	{
		String h2Console = h2ConsolePath.replaceAll("/+$", "") + "/**";

		http
			.authorizeHttpRequests(authorize -> {
				authorize.requestMatchers(PUBLIC_MATCHERS).permitAll();
				authorize.requestMatchers(API_DOCS_MATCHERS).permitAll();
				if (h2ConsoleEnabled)
				{
					// The H2 console has its own login.
					authorize.requestMatchers(h2Console).permitAll();
				}
				authorize.requestMatchers("/sbat/close", "/sbat/settings").hasRole("ADMIN");
				authorize.anyRequest().authenticated();
			})
			.csrf(csrf -> csrf.ignoringRequestMatchers(h2Console))
			// The H2 console is rendered in frames.
			.headers(headers -> headers.frameOptions(frameOptions -> frameOptions.sameOrigin()))
			.formLogin(form -> form
				.loginPage("/sbat/login")
				.successHandler(successHandler)
				.failureUrl("/sbat/login?error")
				.usernameParameter("sbat-username")
				.passwordParameter("sbat-password")
				.permitAll())
			.rememberMe(rememberMe -> rememberMe
				.key(rememberMeKey(securityProperties))
				.tokenValiditySeconds((int) Duration.ofDays(21).toSeconds())
				.rememberMeParameter("remember-me")
				.userDetailsService(userPrincipalService))
			.logout(logout -> logout
				.logoutUrl("/logout")
				.clearAuthentication(true)
				.invalidateHttpSession(true)
				.deleteCookies("JSESSIONID", "remember-me")
				.logoutSuccessUrl("/sbat/index")
				.permitAll())
			.exceptionHandling(exceptions -> exceptions.accessDeniedPage("/403"))
			.sessionManagement(session -> session
				// A new sign-in ends the earlier one.
				.maximumSessions(1)
				.sessionRegistry(sessionRegistry())
				.expiredUrl("/sbat/login?expired"));

		return http.build();
	}

	@Bean
	public AuthenticationManager authenticationManager(ThrottledAuthenticationProvider provider, ApplicationEventPublisher events)
	{
		ProviderManager manager = new ProviderManager(provider);
		manager.setAuthenticationEventPublisher(new DefaultAuthenticationEventPublisher(events));
		return manager;
	}

	@Bean
	public SessionRegistry sessionRegistry()
	{
		return new SessionRegistryImpl();
	}

	@Bean
	public ServletListenerRegistrationBean<HttpSessionEventPublisher> httpSessionEventPublisher()
	{
		return new ServletListenerRegistrationBean<>(new HttpSessionEventPublisher());
	}

	@Bean
	public PasswordEncoder passwordEncoder()
	{
		return new BCryptPasswordEncoder(10);
	}

	private static String rememberMeKey(SecurityProperties securityProperties)
	{
		if (StringUtils.hasText(securityProperties.rememberMeKey()))
		{
			return securityProperties.rememberMeKey();
		}

		if (securityProperties.requirePersistentKeys())
		{
			throw new IllegalStateException("No remember-me key configured. Set REMEMBER_ME_KEY (sbat.security.remember-me-key), "
					+ "see documents/DEPLOYMENT.md");
		}

		log.warn("No remember-me key configured (sbat.security.remember-me-key), using a random key. Remember-me cookies will not survive a restart.");

		byte[] key = new byte[32];
		new SecureRandom().nextBytes(key);

		return Base64.getEncoder().encodeToString(key);
	}
}
