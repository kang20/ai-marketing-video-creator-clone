package kang20.ytcreator.api.job.controller;

import kang20.ytcreator.api.job.dto.JobListResponse;
import kang20.ytcreator.api.job.dto.JobResponse;
import kang20.ytcreator.api.support.auth.CurrentUser;
import kang20.ytcreator.api.support.response.ApiResponse;
import kang20.ytcreator.domain.job.service.JobService;
import kang20.ytcreator.model.auth.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class JobController {
	private final JobService jobService;

	@GetMapping("/api/v1/jobs/{jobId}")
	public ApiResponse<JobResponse> find(@CurrentUser UserContext user, @PathVariable Long jobId) {
		return ApiResponse.success(JobResponse.of(jobService.detail(user, jobId)));
	}

	@GetMapping("/api/v1/jobs")
	public ApiResponse<JobListResponse> list(@CurrentUser UserContext user) {
		return ApiResponse.success(JobListResponse.of(jobService.list(user)));
	}
}
