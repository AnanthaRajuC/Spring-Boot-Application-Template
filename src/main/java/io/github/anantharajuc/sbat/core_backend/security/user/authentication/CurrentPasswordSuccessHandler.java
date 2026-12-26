package io.github.anantharajuc.sbat.core_backend.security.user.authentication;

import java.io.IOException;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.stereotype.Component;

import io.github.anantharajuc.sbat.core_backend.security.user.UserPrincipal;
import io.github.anantharajuc.sbat.core_backend.security.user.repository.UserRepository;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * After a web sign in: if the password changed, or the account went away, between checking the password and now, the new
 * session is ended again. Sessions that existed at the time of the change are ended by SessionTerminator.
 */
@Component
public class CurrentPasswordSuccessHandler extends SavedRequestAwareAuthenticationSuccessHandler
{
	private final UserRepository userRepository;

	public CurrentPasswordSuccessHandler(UserRepository userRepository)
	{
		this.userRepository = userRepository;
		setDefaultTargetUrl("/sbat/index");
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
			throws ServletException, IOException
	{
		if (authentication.getPrincipal() instanceof UserPrincipal principal
				&& userRepository.findByUsername(principal.getUsername())
						.filter(user -> user.getTokenVersion() == principal.getUser().getTokenVersion())
						.isEmpty())
		{
			new SecurityContextLogoutHandler().logout(request, response, authentication);
			response.sendRedirect(request.getContextPath() + "/sbat/login?error");
			return;
		}

		super.onAuthenticationSuccess(request, response, authentication);
	}
}
