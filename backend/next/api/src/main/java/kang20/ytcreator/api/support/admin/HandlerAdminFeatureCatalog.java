package kang20.ytcreator.api.support.admin;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import kang20.ytcreator.domain.admin.service.AdminFeatureCatalog;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Component
public class HandlerAdminFeatureCatalog implements AdminFeatureCatalog {

	private final RequestMappingHandlerMapping handlerMapping;

	public HandlerAdminFeatureCatalog(
			@Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping) {
		this.handlerMapping = handlerMapping;
	}

	@Override
	public Set<String> features() {
		return handlerMapping.getHandlerMethods().values().stream()
			.map(method -> method.getMethodAnnotation(AdminFeature.class))
			.filter(Objects::nonNull)
			.map(AdminFeature::value)
			.collect(Collectors.toUnmodifiableSet());
	}
}
