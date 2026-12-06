package kang20.ytcreator.api.config;

import java.util.List;
import kang20.ytcreator.api.support.admin.AdminAccessInterceptor;
import kang20.ytcreator.api.support.admin.AdminArgumentResolver;
import kang20.ytcreator.api.support.auth.UserArgumentResolver;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

	private final List<String> allowedOrigins;

	private final AdminAccessInterceptor adminAccessInterceptor;

	public WebMvcConfig(@Value("${api.cors.allowed-origins:http://localhost:5173}") List<String> allowedOrigins,
			AdminAccessInterceptor adminAccessInterceptor) {
		this.allowedOrigins = allowedOrigins;
		this.adminAccessInterceptor = adminAccessInterceptor;
	}

	@Override
	public void addCorsMappings(CorsRegistry registry) {
		registry.addMapping("/api/**")
			.allowedOriginPatterns(allowedOrigins.toArray(String[]::new))
			.allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
			.allowedHeaders("*")
			.maxAge(3600);
	}

	@Override
	public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
		resolvers.add(new UserArgumentResolver());
		resolvers.add(new AdminArgumentResolver());
	}

	@Override
	public void addInterceptors(InterceptorRegistry registry) {
		registry.addInterceptor(adminAccessInterceptor).addPathPatterns(SecurityConfig.ADMIN_PATH_PATTERN);
	}
}
