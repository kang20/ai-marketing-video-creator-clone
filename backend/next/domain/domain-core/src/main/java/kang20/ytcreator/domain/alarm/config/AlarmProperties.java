package kang20.ytcreator.domain.alarm.config;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import kang20.ytcreator.model.job.Notice;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "alarm")
public record AlarmProperties(String baseUrl, Map<Notice, String> templateCodes, @DefaultValue Pool executor) {

	public AlarmProperties {
		templateCodes = templateCodes == null ? Map.of() : Map.copyOf(templateCodes);
	}

	public Optional<String> templateCodeOf(Notice notice) {
		return Optional.ofNullable(templateCodes.get(notice)).filter(code -> !code.isBlank());
	}

	public record Pool(
		@DefaultValue("4") int threads,
		@DefaultValue("200") int queueCapacity,
		@DefaultValue("15s") Duration awaitTermination
	) {
	}
}
