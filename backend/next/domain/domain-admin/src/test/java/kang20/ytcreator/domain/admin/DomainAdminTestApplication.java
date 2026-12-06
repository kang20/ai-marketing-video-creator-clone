package kang20.ytcreator.domain.admin;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.context.annotation.ComponentScan;

@SpringBootConfiguration
@EnableAutoConfiguration
@ComponentScan(basePackages = {"kang20.ytcreator.domain.admin", "kang20.ytcreator.domain.auth"})
class DomainAdminTestApplication {
}
