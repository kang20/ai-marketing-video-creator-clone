package kang20.ytcreator.domain.alarm.model;

public record SendResult(boolean accepted, String templateCode, String failureReason) {

	public static SendResult accepted(String templateCode) {
		return new SendResult(true, templateCode, null);
	}

	public static SendResult rejected(String templateCode, String reason) {
		return new SendResult(false, templateCode, reason);
	}

	public static SendResult unsent(String reason) {
		return new SendResult(false, null, reason);
	}
}
