package kang20.ytcreator.support.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

public class MdcLoggingFilter extends OncePerRequestFilter {

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
			FilterChain filterChain) throws ServletException, IOException {

		MDC.put(RequestId.MDC_KEY, RequestId.next());
		try {
			filterChain.doFilter(request, response);
		} finally {
			MDC.remove(RequestId.MDC_KEY);
		}
	}
}
