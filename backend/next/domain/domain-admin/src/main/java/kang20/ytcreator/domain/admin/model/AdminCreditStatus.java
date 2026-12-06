package kang20.ytcreator.domain.admin.model;

import java.util.List;

public record AdminCreditStatus(long balance, List<AdminCreditGrant> grants, List<AdminCreditUsage> usages) {
}
