package kang20.ytcreator.api.auth.dto;

import java.time.LocalDateTime;
import kang20.ytcreator.domain.auth.model.MyInfo;

public record MyInfoResponse(String nickname, LocalDateTime registeredAt) {

	public static MyInfoResponse of(MyInfo info) {
		return new MyInfoResponse(info.nickname(), info.registeredAt());
	}
}
