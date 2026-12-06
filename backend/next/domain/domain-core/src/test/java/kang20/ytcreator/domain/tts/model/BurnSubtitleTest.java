package kang20.ytcreator.domain.tts.model;

import static org.assertj.core.api.Assertions.assertThat;

import kang20.ytcreator.domain.job.model.WorkOptions;
import kang20.ytcreator.testing.Verification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class BurnSubtitleTest {

	@Test
	@Verification("tts-029")
	@DisplayName("자막 굽기를 켜면 작업 옵션은 {\"burnSubtitle\": true} 다")
	void 켜면_true_다() {
		WorkOptions options = BurnSubtitle.of(true).toWorkOptions();

		assertThat(options.json()).isEqualTo("{\"burnSubtitle\":true}");
	}

	@Test
	@Verification("tts-030")
	@DisplayName("자막 굽기를 끄면 작업 옵션은 {\"burnSubtitle\": false} 다")
	void 끄면_false_다() {
		WorkOptions options = BurnSubtitle.of(false).toWorkOptions();

		assertThat(options.json()).isEqualTo("{\"burnSubtitle\":false}");
	}

	@Test
	@Verification("tts-031")
	@DisplayName("자막 굽기 선택이 없으면 굽는 것으로 본다")
	void 선택이_없으면_굽는다() {
		BurnSubtitle burnSubtitle = BurnSubtitle.of(null);

		assertThat(burnSubtitle.burn()).isTrue();
	}
}
