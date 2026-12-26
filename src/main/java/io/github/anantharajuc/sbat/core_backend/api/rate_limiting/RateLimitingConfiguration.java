package io.github.anantharajuc.sbat.core_backend.api.rate_limiting;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import io.github.anantharajuc.sbat.core_backend.api.ResourcePaths;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import lombok.AllArgsConstructor;

/**
 * API Rate Limiting Configuration.
 * 
 * @author <a href="mailto:arcswdev@gmail.com">Anantha Raju C</a>
 */
@Configuration
@EnableConfigurationProperties(RateLimitProperties.class)
@AllArgsConstructor
public class RateLimitingConfiguration implements WebMvcConfigurer
{
	private RateLimitInterceptor interceptor;
	private MailRequestLimitInterceptor mailRequestInterceptor;
	
	@Override 
    public void addInterceptors(InterceptorRegistry registry) 
	{
        registry.addInterceptor(interceptor).addPathPatterns("/api/v1/persons/**");
        registry.addInterceptor(mailRequestInterceptor).addPathPatterns(
        		ResourcePaths.Authentication.V1.ROOT + ResourcePaths.Authentication.V1.SIGNUP,
        		ResourcePaths.Authentication.V1.ROOT + ResourcePaths.Authentication.V1.FORGOT_PASSWORD,
        		ResourcePaths.Authentication.V1.ROOT + ResourcePaths.Authentication.V1.RESEND_VERIFICATION,
        		"/sbat/forgot-password");
    }
}
