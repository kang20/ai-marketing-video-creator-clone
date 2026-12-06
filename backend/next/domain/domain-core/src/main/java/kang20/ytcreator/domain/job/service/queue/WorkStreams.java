package kang20.ytcreator.domain.job.service.queue;

import java.util.Locale;

public record WorkStreams(String workStream, String doneStream, long workMaxLength) {
	private static final String PRODUCT = "{product}";

	public String workOf(String product) {
		return workStream.replace(PRODUCT, product.toLowerCase(Locale.ROOT));
	}

	public String doneOf(String product) {
		return doneStream.replace(PRODUCT, product.toLowerCase(Locale.ROOT));
	}
}
