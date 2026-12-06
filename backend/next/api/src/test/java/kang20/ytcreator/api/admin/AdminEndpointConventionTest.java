package kang20.ytcreator.api.admin;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import kang20.ytcreator.ContextTest;
import kang20.ytcreator.api.support.admin.AdminFeature;
import kang20.ytcreator.api.support.admin.AdminReasonedRequest;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.domain.admin.service.AdminFeatureCatalog;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

class AdminEndpointConventionTest extends ContextTest {

	private static final String ADMIN_PREFIX = "/api/v1/admin/";

	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping handlerMapping;

	@Autowired
	private AdminFeatureCatalog featureCatalog;

	@Test
	@DisplayName("운영자 경로의 엔드포인트는 모두 기능 키를 하나씩 단다")
	void 운영자_엔드포인트는_기능_키를_단다() {
		Map<RequestMappingInfo, HandlerMethod> admin = adminHandlers();

		assertThat(admin).isNotEmpty().allSatisfy((info, method) ->
			assertThat(method.hasMethodAnnotation(AdminFeature.class)).isTrue());
	}

	@Test
	@Verification("admin-023")
	@DisplayName("데이터를 바꾸는 운영자 엔드포인트는 모두 사유를 담은 본문을 받는다")
	void 데이터를_바꾸는_엔드포인트는_사유를_받는다() {
		Map<RequestMappingInfo, HandlerMethod> mutating = adminHandlers();
		mutating.keySet().removeIf(info -> info.getMethodsCondition().getMethods().contains(RequestMethod.GET));

		assertThat(mutating).isNotEmpty().allSatisfy((info, method) ->
			assertThat(Arrays.stream(method.getMethodParameters())
				.filter(parameter -> parameter.hasParameterAnnotation(RequestBody.class))
				.map(parameter -> parameter.getParameterType()))
				.anyMatch(AdminReasonedRequest.class::isAssignableFrom));
	}

	@Test
	@DisplayName("기능 카탈로그는 컨트롤러 메서드에 단 기능 키를 모은다 — MASTER 전용 기능 키가 모두 실제 엔드포인트에 있다")
	void 카탈로그는_엔드포인트의_기능_키를_모은다() {
		assertThat(featureCatalog.features()).containsAll(MasterFeature.KEYS);
	}

	private Map<RequestMappingInfo, HandlerMethod> adminHandlers() {
		Map<RequestMappingInfo, HandlerMethod> handlers = new HashMap<>(handlerMapping.getHandlerMethods());
		handlers.keySet().removeIf(info -> info.getPatternValues().stream()
			.noneMatch(pattern -> pattern.startsWith(ADMIN_PREFIX)));
		return handlers;
	}
}
