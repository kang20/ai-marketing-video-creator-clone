package kang20.ytcreator.api.admin.dto;

import java.time.LocalDateTime;
import java.util.List;
import kang20.ytcreator.domain.admin.model.AdminOrder;
import kang20.ytcreator.model.payment.ProductType;

public record AdminOrderResponse(List<Order> orders) {

	public static AdminOrderResponse of(List<AdminOrder> orders) {
		return new AdminOrderResponse(orders.stream().map(Order::of).toList());
	}

	public record Order(String orderId, String sku, ProductType productType, LocalDateTime grantedAt) {

		static Order of(AdminOrder order) {
			return new Order(order.orderId(), order.sku(), order.productType(), order.grantedAt());
		}
	}
}
