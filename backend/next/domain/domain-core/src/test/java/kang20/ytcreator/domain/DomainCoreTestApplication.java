package kang20.ytcreator.domain;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(excludeFilters = @ComponentScan.Filter(
	type = FilterType.REGEX,
	pattern = "kang20\\.ytcreator\\.domain\\.auth\\.(?!service\\.(AnonymousKeyService|AuthUserReader)$).*"))
class DomainCoreTestApplication {
}
