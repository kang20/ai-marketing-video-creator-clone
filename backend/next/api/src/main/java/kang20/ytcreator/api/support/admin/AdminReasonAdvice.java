package kang20.ytcreator.api.support.admin;

import java.lang.reflect.Type;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpInputMessage;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.servlet.mvc.method.annotation.RequestBodyAdviceAdapter;

@ControllerAdvice
public class AdminReasonAdvice extends RequestBodyAdviceAdapter {

	static final int MAX_REASON_LENGTH = 500;

	@Override
	public boolean supports(MethodParameter methodParameter, Type targetType,
			Class<? extends HttpMessageConverter<?>> converterType) {
		return targetType instanceof Class<?> type && AdminReasonedRequest.class.isAssignableFrom(type);
	}

	@Override
	public Object afterBodyRead(Object body, HttpInputMessage inputMessage, MethodParameter parameter,
			Type targetType, Class<? extends HttpMessageConverter<?>> converterType) {
		if (!(body instanceof AdminReasonedRequest request)) {
			throw new CoreException(ErrorType.INVALID_REQUEST);
		}
		String reason = request.reason();
		if (!StringUtils.hasText(reason) || reason.length() > MAX_REASON_LENGTH) {
			throw new CoreException(ErrorType.INVALID_REQUEST);
		}
		RequestAttributes attributes = RequestContextHolder.currentRequestAttributes();
		attributes.setAttribute(AdminRequestAttributes.REASON, reason, RequestAttributes.SCOPE_REQUEST);
		attributes.setAttribute(AdminRequestAttributes.DETAIL, request.auditDetail(), RequestAttributes.SCOPE_REQUEST);
		return body;
	}
}
