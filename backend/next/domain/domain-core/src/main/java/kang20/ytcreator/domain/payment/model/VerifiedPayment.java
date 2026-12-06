package kang20.ytcreator.domain.payment.model;

import kang20.ytcreator.model.payment.ProductType;

public record VerifiedPayment(String orderId, String sku, ProductType productType) {
}
