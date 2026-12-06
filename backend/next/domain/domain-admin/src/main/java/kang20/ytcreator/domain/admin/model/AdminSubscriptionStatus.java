package kang20.ytcreator.domain.admin.model;

import java.util.List;

public record AdminSubscriptionStatus(List<AdminSubscription> subscriptions, List<AdminSubscriptionHistory> histories) {
}
