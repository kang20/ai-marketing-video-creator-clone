package kang20.ytcreator.storage.object.config;

import com.oracle.bmc.auth.InstancePrincipalsAuthenticationDetailsProvider;
import com.oracle.bmc.objectstorage.ObjectStorage;
import com.oracle.bmc.objectstorage.ObjectStorageClient;
import kang20.ytcreator.storage.object.ObjectStore;
import kang20.ytcreator.storage.object.OciObjectStore;
import kang20.ytcreator.storage.object.UnavailableObjectStore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
public class ObjectCoreAutoConfiguration {

	static final String ENABLED = "storage.object.enabled";

	@Bean(destroyMethod = "close")
	@ConditionalOnProperty(name = ENABLED, havingValue = "true")
	@ConditionalOnMissingBean(ObjectStorage.class)
	ObjectStorage ociObjectStorage(@Value("${storage.object.region}") String region) {
		ObjectStorageClient client = ObjectStorageClient.builder()
			.build(InstancePrincipalsAuthenticationDetailsProvider.builder().build());
		client.setRegion(region);
		return client;
	}

	@Bean
	@ConditionalOnProperty(name = ENABLED, havingValue = "true")
	ObjectStore ociObjectStore(ObjectStorage client,
			@Value("${storage.object.namespace}") String namespace,
			@Value("${storage.object.bucket}") String bucket,
			@Value("${storage.object.link-ttl}") String linkTtl) {
		return new OciObjectStore(client, namespace, bucket, DurationStyle.detectAndParse(linkTtl));
	}

	@Bean
	@ConditionalOnProperty(name = ENABLED, havingValue = "false", matchIfMissing = true)
	ObjectStore unavailableObjectStore() {
		return new UnavailableObjectStore();
	}
}
