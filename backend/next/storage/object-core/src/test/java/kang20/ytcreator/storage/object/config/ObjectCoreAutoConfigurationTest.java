package kang20.ytcreator.storage.object.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.oracle.bmc.objectstorage.ObjectStorage;
import java.util.List;
import java.util.Properties;
import kang20.ytcreator.storage.object.ObjectStore;
import kang20.ytcreator.storage.object.OciObjectStore;
import kang20.ytcreator.storage.object.UnavailableObjectStore;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.YamlPropertiesFactoryBean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.annotation.ImportCandidates;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.io.ClassPathResource;

@Tag("context")
class ObjectCoreAutoConfigurationTest {

	private final ApplicationContextRunner runner = new ApplicationContextRunner()
		.withConfiguration(AutoConfigurations.of(ObjectCoreAutoConfiguration.class));

	@Test
	@DisplayName("object-core 의 자동 설정이 AutoConfiguration.imports 에 등재돼 있다")
	void 등재돼_있다() {
		List<String> candidates = ImportCandidates.load(AutoConfiguration.class, getClass().getClassLoader()).getCandidates();

		assertThat(candidates).contains(ObjectCoreAutoConfiguration.class.getName());
	}

	@Test
	@Verification("job-102")
	@DisplayName("저장소 연동은 기본이 꺼짐이고, 꺼져 있으면 OCI 에 접속하지 않는 실패 구현이 올라온다")
	void 기본은_꺼짐이다() {
		runner.run(context -> {
			assertThat(context).hasSingleBean(ObjectStore.class).doesNotHaveBean(ObjectStorage.class);
			assertThat(context.getBean(ObjectStore.class)).isInstanceOf(UnavailableObjectStore.class);
		});
	}

	@Test
	@DisplayName("저장소 연동을 켜면 OCI 구현이 올라온다")
	void 켜면_OCI_구현이_올라온다() {
		runner.withBean(ObjectStorage.class, () -> mock(ObjectStorage.class))
			.withPropertyValues(
				"storage.object.enabled=true",
				"storage.object.namespace=test-ns",
				"storage.object.bucket=test-bucket",
				"storage.object.link-ttl=15m")
			.run(context -> assertThat(context.getBean(ObjectStore.class)).isInstanceOf(OciObjectStore.class));
	}

	@Test
	@Verification("job-099")
	@DisplayName("object-core.yml 의 링크 수명은 15분이고 저장소 연동은 기본 꺼짐이다")
	void 설정_파일의_기본값() {
		YamlPropertiesFactoryBean yaml = new YamlPropertiesFactoryBean();
		yaml.setResources(new ClassPathResource("object-core.yml"));

		Properties properties = yaml.getObject();

		assertThat(properties.getProperty("storage.object.link-ttl")).isEqualTo("15m");
		assertThat(properties.getProperty("storage.object.enabled")).isEqualTo("${OBJECT_STORAGE_ENABLED:false}");
	}
}
