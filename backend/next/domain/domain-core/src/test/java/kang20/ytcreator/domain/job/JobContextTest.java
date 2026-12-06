package kang20.ytcreator.domain.job;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;

import kang20.ytcreator.ContextTest;
import kang20.ytcreator.domain.job.model.chain.ArtifactAccess;
import kang20.ytcreator.domain.job.service.EntitlementUsagePort;
import kang20.ytcreator.domain.job.service.WorkDispatcher;
import kang20.ytcreator.domain.job.service.implement.ArtifactStorage;
import kang20.ytcreator.storage.db.job.JobRepository;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

public abstract class JobContextTest extends ContextTest {

	public static final String STORAGE_HOST = "https://storage.test/";

	@MockitoSpyBean
	protected SampleChain sampleChain;

	@MockitoSpyBean
	protected PlainChain plainChain;

	@MockitoSpyBean
	protected NoticeChain noticeChain;

	@MockitoSpyBean
	protected ArtifactStorage artifactStorage;

	@MockitoSpyBean
	protected JobCompletedListener completedListener;

	@MockitoSpyBean
	protected JobFailedListener failedListener;

	@MockitoBean
	protected EntitlementUsagePort entitlementUsagePort;

	@MockitoBean
	protected WorkDispatcher workDispatcher;

	@Autowired
	protected JobRepository jobRepository;

	@BeforeEach
	void prepareJobs() {
		jobRepository.deleteAll();
		doAnswer(invocation -> STORAGE_HOST + invocation.getArgument(0)
			+ "?" + invocation.<ArtifactAccess>getArgument(1).name().toLowerCase())
			.when(artifactStorage).signedUrl(anyString(), any(ArtifactAccess.class));
		doReturn(true).when(artifactStorage).exists(anyString());
	}
}
