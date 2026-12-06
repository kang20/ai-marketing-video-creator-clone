package kang20.ytcreator.domain.payment.service;

import java.util.Optional;
import kang20.ytcreator.model.payment.ProductType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class ProductCatalog {

	private final String oneTimeSku;

	private final String subscriptionSku;

	public ProductCatalog(
			@Value("${payment.one-time.sku:}") String oneTimeSku,
			@Value("${payment.subscription.sku:}") String subscriptionSku) {
		this.oneTimeSku = normalize(oneTimeSku);
		this.subscriptionSku = normalize(subscriptionSku);
	}

	public Optional<ProductType> typeOf(String sku) {
		if (sku == null) {
			return Optional.empty();
		}
		if (sku.equals(oneTimeSku)) {
			return Optional.of(ProductType.CREDIT);
		}
		if (sku.equals(subscriptionSku)) {
			return Optional.of(ProductType.SUBSCRIPTION);
		}
		return Optional.empty();
	}

	private static String normalize(String sku) {
		return sku == null || sku.isBlank() ? null : sku;
	}
}
