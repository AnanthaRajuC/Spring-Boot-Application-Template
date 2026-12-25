package io.github.anantharajuc.sbat.core_backend.infra.web;

import org.slf4j.MDC;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

/**
 * Adds the request id to problem details, so that whoever reports an error can quote it.
 */
@RestControllerAdvice
public class RequestIdProblemAdvice implements ResponseBodyAdvice<Object>
{
	@Override
	public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType)
	{
		return true;
	}

	@Override
	public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
			Class<? extends HttpMessageConverter<?>> selectedConverterType, ServerHttpRequest request, ServerHttpResponse response)
	{
		if (body instanceof ProblemDetail problem)
		{
			problem.setProperty(RequestIdFilter.KEY, MDC.get(RequestIdFilter.KEY));
		}

		return body;
	}
}
