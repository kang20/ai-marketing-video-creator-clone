package kang20.ytcreator.domain.payment.service;

import kang20.ytcreator.domain.payment.model.TossOrderStatus;
import kang20.ytcreator.domain.payment.model.VerifiedPayment;
import kang20.ytcreator.model.error.CoreException;
import kang20.ytcreator.model.error.ErrorType;
import kang20.ytcreator.model.payment.ProductType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentVerifier {
	private final TossOrderClient tossOrderClient;
	private final ProductCatalog productCatalog;

	public VerifiedPayment verify(String orderId) {
		TossOrderStatus toss = tossOrderClient.statusOf(orderId);
		if (!toss.available()) {
			throw new CoreException(ErrorType.PAYMENT_UNVERIFIED);
		}
		if (!toss.grantable()) {
			throw new CoreException(toss.rejection());
		}

		ProductType productType = productCatalog.typeOf(toss.sku())
			.orElseThrow(() -> new CoreException(ErrorType.ORDER_NOT_FOUND));
		return new VerifiedPayment(orderId, toss.sku(), productType);
	}
}
