package kang20.ytcreator.domain.admin;

import java.util.HashSet;
import java.util.Set;
import kang20.ytcreator.domain.admin.model.MasterFeature;
import kang20.ytcreator.domain.admin.service.AdminFeatureCatalog;
import org.springframework.stereotype.Component;

@Component
public class TestAdminFeatureCatalog implements AdminFeatureCatalog {

	public static final String MEMBER_VIEW = "member.view";

	public static final String TICKET_GRANT = "ticket.grant";

	@Override
	public Set<String> features() {
		Set<String> features = new HashSet<>(MasterFeature.KEYS);
		features.add(MEMBER_VIEW);
		features.add(TICKET_GRANT);
		return features;
	}
}
