package kang20.ytcreator.api.support.auth;

import lombok.RequiredArgsConstructor;
import kang20.ytcreator.domain.auth.service.JwtSupport;

import kang20.ytcreator.model.auth.UserContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

	public static final String DENIAL_ATTRIBUTE = JwtAuthenticationFilter.class.getName() + ".DENIAL";

	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtSupport verifier;

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {

		String header = request.getHeader(HttpHeaders.AUTHORIZATION);
		if (!StringUtils.hasText(header)) {
			request.setAttribute(DENIAL_ATTRIBUTE, ErrorType.UNAUTHORIZED);
		} else if (!header.startsWith(BEARER_PREFIX)) {
			request.setAttribute(DENIAL_ATTRIBUTE, ErrorType.INVALID_TOKEN);
		} else {
			authenticate(request, header.substring(BEARER_PREFIX.length()));
		}
		filterChain.doFilter(request, response);
	}

	private void authenticate(HttpServletRequest request, String accessToken) {
		try {
			UserContext user = verifier.verify(accessToken);
			SecurityContextHolder.getContext()
				.setAuthentication(new UserAuthentication(user.userId()));
		} catch (CoreException e) {
			request.setAttribute(DENIAL_ATTRIBUTE, e.getErrorType());
		}
	}
}
