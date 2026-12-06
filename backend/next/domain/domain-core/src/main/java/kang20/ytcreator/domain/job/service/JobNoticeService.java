package kang20.ytcreator.domain.job.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;
import kang20.ytcreator.domain.job.model.Job;
import kang20.ytcreator.domain.job.model.NoticedJob;
import kang20.ytcreator.domain.job.model.chain.ChainSpec;
import kang20.ytcreator.domain.job.service.implement.JobChains;
import kang20.ytcreator.domain.job.service.implement.JobNoticeResolver;
import kang20.ytcreator.domain.job.service.implement.JobReader;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class JobNoticeService {
	private final JobChains jobChains;
	private final JobReader jobReader;
	private final JobNoticeResolver jobNoticeResolver;

	public List<NoticedJob> enteredBetween(LocalDateTime from, LocalDateTime to) {
		return jobChains.all().stream()
			.map(JobChain::spec)
			.flatMap(spec -> enteredNoticeStates(spec, from, to))
			.flatMap(job -> jobNoticeResolver.ofCurrentState(job).map(notice -> NoticedJob.of(job, notice)).stream())
			.toList();
	}

	private Stream<Job> enteredNoticeStates(ChainSpec spec, LocalDateTime from, LocalDateTime to) {
		return spec.noticeStates().stream()
			.flatMap(state -> jobReader.enteredBetween(spec.product(), state, from, to).stream());
	}
}
