package kang20.ytcreator.domain.job.model.chain;

import static java.util.Objects.requireNonNull;

import java.util.Map;
import java.util.function.BiFunction;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.job.Notice;

public record NoticeSpec(Notice key, BiFunction<Object, Job, Map<String, String>> variables) {

	public NoticeSpec {
		requireNonNull(key);
	}

	public static NoticeSpec of(Notice key) {
		return new NoticeSpec(key, null);
	}

	@SuppressWarnings("unchecked")
	public static <C> NoticeSpec of(Notice key, BiFunction<C, Job, Map<String, String>> variables) {
		return new NoticeSpec(key, (BiFunction<Object, Job, Map<String, String>>) requireNonNull(variables));
	}

	public JobNotice resolve(Object chain, Job job) {
		if (variables == null) {
			return JobNotice.of(key);
		}
		return new JobNotice(key, variables.apply(chain, job));
	}
}
