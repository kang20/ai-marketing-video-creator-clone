package kang20.ytcreator;

import static org.springframework.restdocs.operation.preprocess.Preprocessors.modifyUris;
import static org.springframework.restdocs.operation.preprocess.Preprocessors.preprocessRequest;
import static org.springframework.restdocs.operation.preprocess.Preprocessors.preprocessResponse;
import static org.springframework.restdocs.operation.preprocess.Preprocessors.prettyPrint;

import kang20.ytcreator.api.config.SecurityConfig;
import kang20.ytcreator.domain.admin.service.AdminAccessService;
import kang20.ytcreator.domain.admin.service.AdminAuditRecorder;
import kang20.ytcreator.domain.auth.service.JwtSupport;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.restdocs.test.autoconfigure.AutoConfigureRestDocs;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.restdocs.operation.preprocess.OperationRequestPreprocessor;
import org.springframework.restdocs.operation.preprocess.OperationResponsePreprocessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@Tag("context")
@AutoConfigureRestDocs
@Import({SecurityConfig.class, ControllerTest.AuthSliceConfig.class})
public abstract class ControllerTest {

	private static final String DOCS_HOST = "api.example.com";

	private static final String TEST_JWT_SECRET = "test-only-hs256-secret-0123456789abcdef!";

	@Autowired
	protected MockMvc mockMvc;

	@Autowired
	private JwtSupport jwtSupport;

	@MockitoBean
	protected AdminAccessService adminAccessService;

	@MockitoBean
	protected AdminAuditRecorder adminAuditRecorder;

	protected String bearer(Long userId) {
		return "Bearer " + jwtSupport.issue(userId);
	}

	protected static OperationRequestPreprocessor requestPreprocessor() {
		return preprocessRequest(prettyPrint(), modifyUris().scheme("https").host(DOCS_HOST).removePort());
	}

	protected static OperationResponsePreprocessor responsePreprocessor() {
		return preprocessResponse(prettyPrint());
	}

	@TestConfiguration
	static class AuthSliceConfig {

		@Bean
		JwtSupport jwtSupport() {
			return new JwtSupport(TEST_JWT_SECRET);
		}
	}
}
