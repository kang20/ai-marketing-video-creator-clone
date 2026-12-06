package kang20.ytcreator.api.config;

import kang20.ytcreator.support.logging.MdcLoggingFilter;
import kang20.ytcreator.support.logging.MdcTaskDecorator;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.task.TaskDecorator;

@Configuration
public class LoggingConfig {

	@Bean
	public FilterRegistrationBean<MdcLoggingFilter> mdcLoggingFilterRegistration() {
		FilterRegistrationBean<MdcLoggingFilter> registration =
			new FilterRegistrationBean<>(new MdcLoggingFilter());
		registration.setOrder(Ordered.HIGHEST_PRECEDENCE);
		registration.addUrlPatterns("/*");
		return registration;
	}

	@Bean
	public TaskDecorator mdcTaskDecorator() {
		return new MdcTaskDecorator();
	}
}
