package kang20.ytcreator.api.support.admin;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.domain.admin.service.AdminAccessService;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
@RequiredArgsConstructor
public class AdminAccessInterceptor implements HandlerInterceptor {

	private final AdminAccessService accessService;

	@Override
	public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
		AdminAccount account = (AdminAccount) request.getAttribute(AdminRequestAttributes.ACCOUNT);
		String feature = featureOf(handler);
		request.setAttribute(AdminRequestAttributes.FEATURE, feature);

		if (!accessService.isPermitted(account, feature)) {
			request.setAttribute(AdminRequestAttributes.FORBIDDEN, Boolean.TRUE);
			throw new CoreException(ErrorType.FORBIDDEN);
		}
		return true;
	}

	private static String featureOf(Object handler) {
		if (handler instanceof HandlerMethod method && method.hasMethodAnnotation(AdminFeature.class)) {
			return method.getMethodAnnotation(AdminFeature.class).value();
		}
		return null;
	}
}
