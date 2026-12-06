package kang20.ytcreator.domain.payment.model;

import kang20.ytcreator.model.error.ErrorType;

public record TossOrderStatus(boolean available, OrderStatus status, String sku) {

	public enum OrderStatus {
		PURCHASED,
		PAYMENT_COMPLETED,
		ORDER_IN_PROGRESS,
		FAILED,
		REFUNDED,
		NOT_FOUND,
		MINIAPP_MISMATCH,
		ERROR
	}

	public static TossOrderStatus unavailable() {
		return new TossOrderStatus(false, null, null);
	}

	public static TossOrderStatus of(String status, String sku) {
		return new TossOrderStatus(true, parse(status), sku);
	}

	private static OrderStatus parse(String raw) {
		if (raw == null) {
			return OrderStatus.ERROR;
		}
		try {
			return OrderStatus.valueOf(raw);
		} catch (IllegalArgumentException unknownStatus) {
			return OrderStatus.ERROR;
		}
	}

	public boolean grantable() {
		return status == OrderStatus.PURCHASED || status == OrderStatus.PAYMENT_COMPLETED;
	}

	public ErrorType rejection() {
		return switch (status) {
			case ORDER_IN_PROGRESS -> ErrorType.PAYMENT_IN_PROGRESS;
			case FAILED, REFUNDED -> ErrorType.PAYMENT_NOT_COMPLETED;
			case NOT_FOUND, MINIAPP_MISMATCH -> ErrorType.ORDER_NOT_FOUND;
			default -> ErrorType.PAYMENT_UNVERIFIED;
		};
	}
}
