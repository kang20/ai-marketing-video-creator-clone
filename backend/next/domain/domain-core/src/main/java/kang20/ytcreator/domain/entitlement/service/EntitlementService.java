package kang20.ytcreator.domain.entitlement.service;

import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import kang20.ytcreator.model.payment.ProductType;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EntitlementService {
	private final Map<ProductType, EntitlementProductGranter> granters;

	public EntitlementService(ObjectProvider<EntitlementProductGranter> granters) {
		this.granters = granters.stream()
			.collect(Collectors.toMap(EntitlementProductGranter::supportedType, Function.identity()));
	}

	@Transactional
	public void grant(Long userId, ProductType productType, String orderId) {
		var granter = granters.get(productType);
		if (granter == null) {
			throw new IllegalStateException(productType + " 지급을 맡는 구현이 없다");
		}

		granter.grant(userId, orderId);
	}
}
