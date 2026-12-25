package io.github.anantharajuc.sbat.core_backend.infra.web;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Gives every request an id, so that one request can be followed through the logs. A proxy or client can pass its own
 * in the {@code X-Request-Id} header. The id is returned in the same header, added to every log line of the request and
 * to the problem details of errors.
 */
@Component
// Before the security filters, so that their log lines carry the id too.
@Order(Ordered.HIGHEST_PRECEDENCE)
public class RequestIdFilter extends OncePerRequestFilter
{
	public static final String HEADER = "X-Request-Id";

	/** Name of the value in the logging context. */
	public static final String KEY = "requestId";

	/** What is accepted from a client: nothing that could forge a log line. */
	private static final Pattern ACCEPTABLE = Pattern.compile("[A-Za-z0-9._-]{1,64}");

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException
	{
		String id = request.getHeader(HEADER);

		if (id == null || !ACCEPTABLE.matcher(id).matches())
		{
			id = UUID.randomUUID().toString();
		}

		MDC.put(KEY, id);
		response.setHeader(HEADER, id);

		try
		{
			chain.doFilter(request, response);
		}
		finally
		{
			MDC.remove(KEY);
		}
	}
}
