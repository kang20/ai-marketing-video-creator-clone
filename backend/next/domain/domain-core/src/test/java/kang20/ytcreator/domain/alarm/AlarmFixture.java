package kang20.ytcreator.domain.alarm;

import java.util.concurrent.atomic.AtomicLong;
import kang20.ytcreator.domain.job.model.event.JobNotice;
import kang20.ytcreator.model.job.Notice;

public final class AlarmFixture {

	public static final String TEMPLATE_CODE = "ytc-script-ready";

	public static final JobNotice SCRIPT_READY = JobNotice.of(Notice.SCRIPT_READY);

	public static final JobNotice VIDEO_READY = JobNotice.of(Notice.VIDEO_READY);

	public static final JobNotice JOB_FAILED = JobNotice.of(Notice.JOB_FAILED);

	private static final AtomicLong JOB_SEQ = new AtomicLong(900_000L);

	private AlarmFixture() {
	}

	public static Long newJobId() {
		return JOB_SEQ.incrementAndGet();
	}
}
