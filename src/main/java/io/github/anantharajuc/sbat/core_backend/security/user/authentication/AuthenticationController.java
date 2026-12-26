package io.github.anantharajuc.sbat.core_backend.security.user.authentication;

import java.util.Locale;
import java.util.stream.Stream;

import io.github.anantharajuc.sbat.core_backend.api.ResourcePaths;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.AuthenticationResponse;
import io.github.anantharajuc.sbat.core_backend.security.jwt.model.RefreshTokenDTO;
import io.github.anantharajuc.sbat.core_backend.security.jwt.service.RefreshTokenServiceImpl;
import io.github.anantharajuc.sbat.core_backend.security.user.model.UserLogin;
import io.github.anantharajuc.sbat.core_backend.security.user.model.UserSignup;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.AllArgsConstructor;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.http.HttpStatus.OK;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@RestController
@RequestMapping(value=ResourcePaths.Authentication.V1.ROOT)
@AllArgsConstructor
@Tag(name="Authentication")
public class AuthenticationController
{
	private final AuthenticationServiceImpl authenticationServiceImpl;
	private final RefreshTokenServiceImpl refreshTokenServiceImpl;
	private final Object[] signupLocks = Stream.generate(Object::new).limit(64).toArray();

	@PostMapping(value=ResourcePaths.Authentication.V1.SIGNUP)
    public ResponseEntity<String> signup(@Valid @RequestBody UserSignup userSignup)
	{
		// One at a time for each address: nothing in the database stops two accounts from getting the same one.
		synchronized (signupLocks[Math.floorMod(userSignup.getEmail().toLowerCase(Locale.ROOT).hashCode(), signupLocks.length)])
		{
			authenticationServiceImpl.signup(userSignup);
		}


        return ResponseEntity.status(OK).body("User Registration Successful! Activate your account by following the instructions in the verification email.");
    }

	@GetMapping(value=ResourcePaths.Authentication.V1.VERIFICATION)
    public ResponseEntity<String> verifyAccount(@PathVariable String token)
	{
        return new ResponseEntity<>(authenticationServiceImpl.verifyAccount(token), OK);
    }

	public record Resend(@NotBlank @Email String email)
	{
	}

	@PostMapping(value=ResourcePaths.Authentication.V1.RESEND_VERIFICATION)
	public String resendVerification(@Valid @RequestBody Resend request)
	{
		authenticationServiceImpl.resendVerification(request.email());

		return "If an account with that address is waiting to be verified, a new e-mail is on its way.";
	}

	@PostMapping(value=ResourcePaths.Authentication.V1.LOGIN)
    public AuthenticationResponse login(@Valid @RequestBody UserLogin userLogin)
	{
		return authenticationServiceImpl.login(userLogin);
    }

	@PostMapping(value=ResourcePaths.Authentication.V1.REFRESH_TOKEN)
	public AuthenticationResponse refreshTokens(@Valid @RequestBody RefreshTokenDTO refreshTokenDTO)
	{
		return authenticationServiceImpl.refreshToken(refreshTokenDTO);
	}

	@PostMapping(value=ResourcePaths.Authentication.V1.LOGOUT)
	public ResponseEntity<String> logout(@Valid @RequestBody RefreshTokenDTO refreshTokenDTO)
	{
		refreshTokenServiceImpl.deleteByToken(refreshTokenDTO.getToken(), refreshTokenDTO.getUsername());

		return ResponseEntity.status(OK).body("Refresh Token Deleted Successfully.");
	}
}
