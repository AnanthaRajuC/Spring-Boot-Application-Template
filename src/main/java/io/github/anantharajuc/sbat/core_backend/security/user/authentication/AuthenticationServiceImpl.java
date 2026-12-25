package io.github.anantharajuc.sbat.core_backend.security.user.authentication;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import io.github.anantharajuc.sbat.core_backend.email.Email;
import io.github.anantharajuc.sbat.core_backend.email.EmailServiceImpl;
import io.github.anantharajuc.sbat.core_backend.infra.exception.OtherExceptions;
import io.github.anantharajuc.sbat.core_backend.security.jwt.JwtProvider;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.AuthenticationResponse;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.RefreshTokenDTO;
import io.github.anantharajuc.sbat.core_backend.security.TokenHash;
import io.github.anantharajuc.sbat.core_backend.security.jwt.service.RefreshTokenService;
import io.github.anantharajuc.sbat.core_backend.security.user.UserPrincipal;
import io.github.anantharajuc.sbat.core_backend.security.user.model.RetiredUsername;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.RetiredUsernameRepository;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationToken;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.VerificationTokenEnum;
import io.github.anantharajuc.sbat.core_backend.security.jwt.repository.VerificationTokenRepository;
import io.github.anantharajuc.sbat.core_backend.security.jwt.service.RefreshTokenServiceImpl;
import io.github.anantharajuc.sbat.core_backend.security.user.password.AccountProperties;
import io.github.anantharajuc.sbat.core_backend.security.user.model.Role;
import io.github.anantharajuc.sbat.core_backend.security.user.model.User;
import io.github.anantharajuc.sbat.core_backend.security.user.model.UserLogin;
import io.github.anantharajuc.sbat.core_backend.security.user.model.UserSignup;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.RoleRepository;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import io.github.anantharajuc.sbat.core_backend.service.impl.OtherServicesImpl;
import lombok.extern.log4j.Log4j2;

@Service
@Log4j2
public class AuthenticationServiceImpl implements AuthenticationService
{
	/** Role given to self-registered users. */
	private static final String DEFAULT_ROLE = "ROLE_PERSON";

	private final UserRepository userRepository;
	private final RoleRepository roleRepository;
	private final PasswordEncoder passwordEncoder;
	private final VerificationTokenRepository verificationTokenRepository;
	private final EmailServiceImpl mailServiceImpl;
	private final RefreshTokenServiceImpl refreshTokenServiceImpl;
	private final OtherServicesImpl otherServicesImpl;
	private final JwtProvider jwtProvider;
	private final AuthenticationManager authenticationManager;
	private final AccountProperties accountProperties;
	private final String mailBody;
	private final RetiredUsernameRepository retiredUsernameRepository;
	private final String baseUrl;
	private final Cache<String, Boolean> heldUsernames;
	private final Cache<String, Boolean> notifiedAddresses;

	public AuthenticationServiceImpl(UserRepository userRepository,
									 RoleRepository roleRepository,
									 PasswordEncoder passwordEncoder,
									 VerificationTokenRepository verificationTokenRepository,
									 EmailServiceImpl mailServiceImpl,
									 RefreshTokenServiceImpl refreshTokenServiceImpl,
									 OtherServicesImpl otherServicesImpl,
									 JwtProvider jwtProvider,
									 @Lazy AuthenticationManager authenticationManager,
									 AccountProperties accountProperties,
									 RetiredUsernameRepository retiredUsernameRepository,
									 @Value("${mail.body}") String mailBody,
									 @Value("${sbat.base-url}") String baseUrl)
	{
		this.userRepository = userRepository;
		this.roleRepository = roleRepository;
		this.passwordEncoder = passwordEncoder;
		this.verificationTokenRepository = verificationTokenRepository;
		this.mailServiceImpl = mailServiceImpl;
		this.refreshTokenServiceImpl = refreshTokenServiceImpl;
		this.otherServicesImpl = otherServicesImpl;
		this.jwtProvider = jwtProvider;
		this.authenticationManager = authenticationManager;
		this.accountProperties = accountProperties;
		this.mailBody = mailBody;
		this.retiredUsernameRepository = retiredUsernameRepository;
		this.baseUrl = baseUrl;
		this.heldUsernames = Caffeine.newBuilder()
				.expireAfterWrite(accountProperties.unverifiedRetention())
				.maximumSize(10_000)
				.build();
		this.notifiedAddresses = Caffeine.newBuilder()
				.expireAfterWrite(accountProperties.emailCooldown())
				.maximumSize(10_000)
				.build();
	}

	@Override
	@Transactional
	public void signup(UserSignup userSignup)
	{
		log.info("-----> AuthenticationServiceImpl signup");

		String name = RetiredUsername.key(userSignup.getUsername());

		if (userRepository.existsByUsernameIgnoreCase(userSignup.getUsername())
				|| retiredUsernameRepository.existsById(name)
				|| heldUsernames.getIfPresent(name) != null)
		{
			throw new OtherExceptions("That username is not available.");
		}

		// Hashed before the e-mail address is looked at, so that both cases take about as long.
		String password = passwordEncoder.encode(userSignup.getPassword());

		if (userRepository.findFirstByEmailIgnoreCase(userSignup.getEmail()).isPresent())
		{
			// The caller must not learn that the address is registered, its owner is told instead. The username is
			// held as if the account had been created, otherwise asking for it again would give the answer away.
			heldUsernames.put(name, Boolean.TRUE);
			sendAlreadyRegistered(userSignup.getEmail());
			return;
		}

		Role role = roleRepository.findByName(DEFAULT_ROLE).orElseThrow(() -> new OtherExceptions(DEFAULT_ROLE + " is not configured"));

		User user = new User();
		user.setUsername(userSignup.getUsername());
		user.setEmail(userSignup.getEmail());
		user.setPassword(password);
		// The account stays disabled until the e-mail address is verified.
		user.setEnabled(false);
		user.setAccountNonExpired(true);
		user.setAccountNonLocked(true);
		user.setCredentialsNonExpired(true);
		user.setRoles(new ArrayList<>(List.of(role)));

		userRepository.save(user);

		sendVerification(user);
	}

	private void sendAlreadyRegistered(String email)
	{
		if (notifiedAddresses.asMap().putIfAbsent(email.toLowerCase(Locale.ROOT), Boolean.TRUE) != null)
		{
			return;
		}

		mailServiceImpl.sendMail(new Email(otherServicesImpl.getMailSubject(), email,
				"Someone tried to create an account with this e-mail address, which already has one. If it was you, sign in, "
				+ "or use \"Forgot password\" at " + baseUrl + "/sbat/forgot-password. If it was not you, ignore this e-mail.",
				otherServicesImpl.getMailReplyTo()));
	}

	/**
	 * Sends a new verification link to an account that is waiting for one. Callers must answer the same whether or
	 * not anything was sent, so that they do not reveal which addresses are registered.
	 */
	@Transactional
	public void resendVerification(String email)
	{
		userRepository.findFirstByEmailIgnoreCase(email)
				.filter(user -> !user.isEnabled())
				// Only a sign-up that is waiting has an unverified token. An account disabled for another reason stays so.
				.flatMap(user -> verificationTokenRepository.findFirstByUserAndStatus(user, VerificationTokenEnum.UNVERIFIED))
				.filter(token -> token.getCreatedDate().isBefore(Instant.now().minus(accountProperties.emailCooldown())))
				.ifPresent(token -> {
					User user = token.getUser();
					verificationTokenRepository.delete(token);
					sendVerification(user);
				});
	}

	private void sendVerification(User user)
	{
		String token = generateVerificationToken(user);

		mailServiceImpl.sendMail(new Email(otherServicesImpl.getMailSubject(), user.getEmail(), mailBody+token+" This link is valid for the next "+otherServicesImpl.getVerificationTokenValidity().toString()+" minutes.",otherServicesImpl.getMailReplyTo()));
	}

	@Override
	public void fetchUserAndEnable(VerificationToken verificationToken)
	{
		String username = verificationToken.getUser().getUsername();

		User user = userRepository.findByUsername(username).orElseThrow(() -> new OtherExceptions("User does not exist"));

		user.setEnabled(true);

		userRepository.save(user);
	}

	@Override
	@Transactional
	public String verifyAccount(String token)
	{
		Optional<VerificationToken> verificationToken = verificationTokenRepository.findByToken(TokenHash.of(token));

		if(verificationToken.isPresent() && verificationToken.get().getStatus().equals(VerificationTokenEnum.UNVERIFIED) &&Instant.now().isBefore(verificationToken.get().getExpiryDate()))
		{
			verificationToken.get().setStatus(VerificationTokenEnum.VERIFIED);

			verificationTokenRepository.save(verificationToken.get());

			fetchUserAndEnable(verificationToken.get());
		}
		else if(verificationToken.isPresent() && verificationToken.get().getStatus().equals(VerificationTokenEnum.VERIFIED))
		{
			return "Account already verified.";
		}
		else if(!verificationToken.isPresent())
		{
			return "invalid verification token, please check the verification link.";
		}
		else
		{
			// Expired: remove the token and the never activated account so the user can register again.
			User user = verificationToken.get().getUser();

			verificationTokenRepository.delete(verificationToken.get());

			if (user != null && !user.isEnabled())
			{
				userRepository.delete(user);
			}

			return "token expired! Please register again.";
		}

		return "Account Activated Successfully. Login to the application to start using it.";
	}

	@Override
	public String generateVerificationToken(User user)
	{
		String token = UUID.randomUUID().toString();

		VerificationToken verificationToken = new VerificationToken();

		verificationToken.setToken(TokenHash.of(token));
        verificationToken.setUser(user);
        verificationToken.setExpiryDate(Instant.now().plus(otherServicesImpl.getVerificationTokenValidity(), ChronoUnit.MINUTES));
        verificationToken.setStatus(VerificationTokenEnum.UNVERIFIED);

        verificationTokenRepository.save(verificationToken);

		return token;
	}

	@Override
	public AuthenticationResponse login(UserLogin userLogin)
	{
		Authentication authentication = authenticationManager.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(userLogin.getUsername(), userLogin.getPassword()));

		UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();

		return issueTokens(principal.getUser(), refreshTokenServiceImpl.generateRefreshToken(principal.getUsername()));
	}

	@Override
	public AuthenticationResponse refreshToken(RefreshTokenDTO refreshTokenDTO)
	{
		// The new access token is issued for the owner of the stored refresh token, never for a client supplied username.
		RefreshTokenService.Issued refreshToken = refreshTokenServiceImpl.rotateRefreshToken(refreshTokenDTO.getToken(), refreshTokenDTO.getUsername());

		User user = userRepository.findByUsername(refreshToken.username())
				.filter(User::isEnabled)
				.orElseThrow(() -> new BadCredentialsException("Invalid Refresh Token"));

		return issueTokens(user, refreshToken);
	}

	private AuthenticationResponse issueTokens(User user, RefreshTokenService.Issued refreshToken)
	{
		JwtProvider.IssuedToken accessToken = jwtProvider.generateTokenWithUserName(user.getUsername(), user.getTokenVersion());

		return AuthenticationResponse.builder()
				.authenticationToken(accessToken.token())
				.refreshToken(refreshToken.token())
				.expiresAt(accessToken.expiresAt())
				.username(user.getUsername())
				.build();
	}
}
