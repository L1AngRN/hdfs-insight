package com.hdfsmanager.spark.service;

import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;

import java.util.List;

public interface SparkJobService {

    boolean isEnabled();

    SparkJobResponse submitLogLevelJob(SparkJobRequest request);

    SparkJobResponse getJob(String jobId);

    List<SparkJobResponse> listJobs();
}
