package kang20.ytcreator.domain.admin.model;

import java.time.LocalDateTime;
import kang20.ytcreator.model.payment.ProductType;

public record AdminOrder(String orderId, String sku, ProductType productType, LocalDateTime grantedAt) {
}
