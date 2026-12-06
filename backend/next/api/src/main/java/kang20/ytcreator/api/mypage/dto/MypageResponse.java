package kang20.ytcreator.api.mypage.dto;

import java.time.LocalDateTime;
import kang20.ytcreator.api.entitlement.dto.EntitlementResponse.Subscription;
import kang20.ytcreator.domain.auth.model.MyInfo;
import kang20.ytcreator.domain.entitlement.model.EntitlementStatus;

public record MypageResponse(String nickname, LocalDateTime registeredAt, long jobCount, long credits,
		Subscription subscription) {

	public static MypageResponse of(MyInfo info, long jobCount, EntitlementStatus status) {
		return new MypageResponse(info.nickname(), info.registeredAt(), jobCount, status.credits(),
			Subscription.of(status.subscription(), status.subscriptionExpiresAt()));
	}
}
