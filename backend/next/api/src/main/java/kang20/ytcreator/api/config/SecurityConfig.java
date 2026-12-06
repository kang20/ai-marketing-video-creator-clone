package kang20.ytcreator.api.config;

import kang20.ytcreator.api.support.admin.AdminKeyAuthenticationFilter;
import kang20.ytcreator.domain.auth.service.JwtSupport;
import kang20.ytcreator.api.support.auth.JwtAuthenticationFilter;
import kang20.ytcreator.api.support.auth.TokenAuthenticationEntryPoint;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import tools.jackson.databind.ObjectMapper;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

	public static final String ADMIN_PATH_PATTERN = "/api/v1/admin/**";

	private static final String[] PUBLIC_PATHS = {
		"/actuator/**",
		"/api/v1/auth/login",
		"/api/v2/auth/login",
		"/api/v1/auth/refresh",
		"/api/v1/webhooks/toss/**"
	};

	@Bean
	@Order(1)
	public SecurityFilterChain adminFilterChain(HttpSecurity http,
			AdminKeyAuthenticationFilter adminKeyAuthenticationFilter) throws Exception {
		return http
			.securityMatcher(ADMIN_PATH_PATTERN)
			.csrf(csrf -> csrf.disable())
			.formLogin(form -> form.disable())
			.httpBasic(basic -> basic.disable())
			.logout(logout -> logout.disable())
			.requestCache(cache -> cache.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
			.addFilterBefore(adminKeyAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
			.build();
	}

	@Bean
	public FilterRegistrationBean<AdminKeyAuthenticationFilter> adminKeyAuthenticationFilterRegistration(
			AdminKeyAuthenticationFilter adminKeyAuthenticationFilter) {
		FilterRegistrationBean<AdminKeyAuthenticationFilter> registration =
			new FilterRegistrationBean<>(adminKeyAuthenticationFilter);
		registration.setEnabled(false);
		return registration;
	}

	@Bean
	@Order(2)
	public SecurityFilterChain filterChain(HttpSecurity http, JwtAuthenticationFilter jwtAuthenticationFilter,
			TokenAuthenticationEntryPoint tokenAuthenticationEntryPoint) throws Exception {
		return http
			.cors(Customizer.withDefaults())
			.csrf(csrf -> csrf.disable())
			.formLogin(form -> form.disable())
			.httpBasic(basic -> basic.disable())
			.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
			.authorizeHttpRequests(auth -> auth
				.requestMatchers(PUBLIC_PATHS).permitAll()
				.anyRequest().authenticated())
			.exceptionHandling(exception -> exception
				.authenticationEntryPoint(tokenAuthenticationEntryPoint))
			.addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
			.build();
	}

	@Bean
	public JwtAuthenticationFilter jwtAuthenticationFilter(JwtSupport verifier) {
		return new JwtAuthenticationFilter(verifier);
	}

	@Bean
	public TokenAuthenticationEntryPoint tokenAuthenticationEntryPoint(ObjectMapper objectMapper) {
		return new TokenAuthenticationEntryPoint(objectMapper);
	}

	@Bean
	public FilterRegistrationBean<JwtAuthenticationFilter> jwtAuthenticationFilterRegistration(
			JwtAuthenticationFilter jwtAuthenticationFilter) {
		FilterRegistrationBean<JwtAuthenticationFilter> registration =
			new FilterRegistrationBean<>(jwtAuthenticationFilter);
		registration.setEnabled(false);
		return registration;
	}
}
