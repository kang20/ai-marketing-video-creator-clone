package kang20.ytcreator.domain.alarm.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.Optional;
import kang20.ytcreator.model.job.Notice;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("발송 설정(AlarmProperties)")
class AlarmPropertiesTest {

	private static final String BASE_URL = "https://toss.test";

	@Test
	@Verification("alarm-014")
	@DisplayName("발송 코드는 종류별로 찾고, 없으면 비어 있다")
	void 알림_키별_발송_코드를_찾는다() {
		AlarmProperties properties = scriptCodeOnly();

		Optional<String> templateCode = properties.templateCodeOf(Notice.SCRIPT_READY);

		assertThat(templateCode).contains("ytc-script-ready");
	}

	@Test
	@Verification("alarm-014")
	@DisplayName("설정에 없는 알림 키의 발송 코드는 비어 있다")
	void 설정에_없으면_비어_있다() {
		AlarmProperties properties = scriptCodeOnly();

		Optional<String> templateCode = properties.templateCodeOf(Notice.VIDEO_READY);

		assertThat(templateCode).isEmpty();
	}

	@Test
	@Verification("alarm-014")
	@DisplayName("값을 채우지 않은 발송 코드는 비어 있다")
	void 값이_비면_비어_있다() {
		AlarmProperties properties = new AlarmProperties(BASE_URL, Map.of(Notice.JOB_FAILED, " "), null);

		Optional<String> templateCode = properties.templateCodeOf(Notice.JOB_FAILED);

		assertThat(templateCode).isEmpty();
	}

	@Test
	@DisplayName("발송 코드 설정이 통째로 없어도 발송 코드는 비어 있다")
	void 설정이_없어도_비어_있다() {
		AlarmProperties properties = new AlarmProperties(null, null, null);

		Optional<String> templateCode = properties.templateCodeOf(Notice.SCRIPT_READY);

		assertThat(templateCode).isEmpty();
	}

	private static AlarmProperties scriptCodeOnly() {
		return new AlarmProperties(BASE_URL, Map.of(Notice.SCRIPT_READY, "ytc-script-ready"), null);
	}
}
