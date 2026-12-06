package kang20.ytcreator.api.support.admin;

import kang20.ytcreator.domain.admin.model.AdminAccount;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class AdminArgumentResolver implements HandlerMethodArgumentResolver {

	@Override
	public boolean supportsParameter(MethodParameter parameter) {
		return parameter.hasParameterAnnotation(CurrentAdmin.class)
			&& AdminAccount.class.isAssignableFrom(parameter.getParameterType());
	}

	@Override
	public AdminAccount resolveArgument(MethodParameter parameter, ModelAndViewContainer mavContainer,
			NativeWebRequest webRequest, WebDataBinderFactory binderFactory) {
		if (webRequest.getAttribute(AdminRequestAttributes.ACCOUNT, RequestAttributes.SCOPE_REQUEST)
				instanceof AdminAccount account) {
			return account;
		}
		throw new CoreException(ErrorType.UNAUTHORIZED);
	}
}
