package io.github.anantharajuc.sbat.web.controllers;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import io.github.anantharajuc.sbat.core_backend.infra.exception.OtherExceptions;
import io.github.anantharajuc.sbat.core_backend.security.user.password.PasswordService;
import io.github.anantharajuc.sbat.core_backend.security.user.password.ValidPassword;
import jakarta.servlet.http.HttpSession;
import lombok.AllArgsConstructor;

/**
 * The web pages for forgotten and changed passwords.
 */
@Controller
@RequestMapping("/sbat")
@AllArgsConstructor
public class PasswordPageController
{
	private final PasswordService passwordService;

	@GetMapping("/forgot-password")
	public String forgotten()
	{
		return "pages/forgot_password";
	}

	@PostMapping("/forgot-password")
	public String sendLink(@RequestParam String email)
	{
		passwordService.requestReset(email);

		return "redirect:/sbat/forgot-password?sent";
	}

	@GetMapping("/reset-password")
	public String resetForm(@RequestParam(defaultValue="") String token, Model model)
	{
		model.addAttribute("token", token);

		return "pages/reset_password";
	}

	@PostMapping("/reset-password")
	public String reset(@RequestParam String token, @RequestParam String newPassword, @RequestParam String confirmation, Model model)
	{
		String problem = problemWith(newPassword, confirmation);

		if (problem == null)
		{
			try
			{
				passwordService.reset(token, newPassword);

				return "redirect:/sbat/login?passwordReset";
			}
			catch (OtherExceptions e)
			{
				problem = "password.error.link";
			}
		}

		model.addAttribute("token", token);
		model.addAttribute("problem", problem);

		return "pages/reset_password";
	}

	@PostMapping("/profile/password")
	public String change(@RequestParam String currentPassword, @RequestParam String newPassword, @RequestParam String confirmation,
			Authentication authentication, HttpSession session)
	{
		String problem = problemWith(newPassword, confirmation);

		if (problem == null)
		{
			try
			{
				if (!ValidPassword.Validator.accepts(currentPassword, 0))
				{
					throw new OtherExceptions("The current password is wrong.");
				}

				passwordService.change(authentication.getName(), currentPassword, newPassword, session.getId());

				return "redirect:/sbat/profile?passwordChanged";
			}
			catch (OtherExceptions e)
			{
				problem = "password.error.current";
			}
			catch (AuthenticationException e)
			{
				problem = "password.error.blocked";
			}
		}

		return "redirect:/sbat/profile?passwordProblem=" + problem;
	}

	/** The message key describing what is wrong with a new password, {@code null} if nothing is. */
	private static String problemWith(String newPassword, String confirmation)
	{
		if (!newPassword.equals(confirmation))
		{
			return "password.error.mismatch";
		}

		return ValidPassword.Validator.accepts(newPassword, ValidPassword.MINIMUM) ? null : "password.error.length";
	}
}
