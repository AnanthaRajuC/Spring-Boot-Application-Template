package io.github.anantharajuc.sbat.core_backend.security.user.password;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import io.github.anantharajuc.sbat.core_backend.api.ResourcePaths;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;

@RestController
@Tag(name="Passwords")
@AllArgsConstructor
public class PasswordController
{
	private final PasswordService passwordService;

	public record ForgottenPassword(@NotBlank @Email String email)
	{
	}

	public record PasswordReset(@NotBlank String token, @NotBlank @ValidPassword String newPassword)
	{
		@Override
		public String toString()
		{
			// Passwords and tokens must not end up in a log.
			return "PasswordReset";
		}
	}

	public record PasswordChange(@NotBlank @ValidPassword(min=0) String currentPassword, @NotBlank @ValidPassword String newPassword)
	{
		@Override
		public String toString()
		{
			return "PasswordChange";
		}
	}

	@PostMapping(ResourcePaths.Authentication.V1.ROOT + ResourcePaths.Authentication.V1.FORGOT_PASSWORD)
	public String forgot(@Valid @RequestBody ForgottenPassword request)
	{
		passwordService.requestReset(request.email());

		return "If an account exists for that address, an e-mail with a reset link is on its way.";
	}

	@PostMapping(ResourcePaths.Authentication.V1.ROOT + ResourcePaths.Authentication.V1.RESET_PASSWORD)
	public String reset(@Valid @RequestBody PasswordReset request)
	{
		passwordService.reset(request.token(), request.newPassword());

		return "Password changed. Sign in with the new password.";
	}

	@PostMapping(ResourcePaths.User.V1.ROOT + ResourcePaths.User.V1.PASSWORD)
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void change(@Valid @RequestBody PasswordChange request, Authentication authentication)
	{
		passwordService.change(authentication.getName(), request.currentPassword(), request.newPassword(), null);
	}
}
