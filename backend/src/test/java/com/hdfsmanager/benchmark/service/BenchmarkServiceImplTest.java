package com.hdfsmanager.benchmark.service;

import com.hdfsmanager.benchmark.dto.BenchmarkRequest;
import com.hdfsmanager.benchmark.dto.BenchmarkResponse;
import com.hdfsmanager.loganalysis.dto.LogLevelAnalysisResponse;
import com.hdfsmanager.loganalysis.service.LogAnalysisService;
import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;
import com.hdfsmanager.spark.dto.SparkJobStatus;
import com.hdfsmanager.spark.service.SparkJobService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import java.time.Instant;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BenchmarkServiceImplTest {

    @Test
    void delegatesBlankSparkOutputPathToSparkServiceDefaultHandling() {
        LogAnalysisService logAnalysisService = mock(LogAnalysisService.class);
        when(logAnalysisService.analyzeLevels(eq("/course/logs/Zookeeper.log"), any(), eq("tail")))
                .thenReturn(new LogLevelAnalysisResponse("/course/logs/Zookeeper.log", 0L, "tail", 0L, 0L, 0L,
                        Collections.emptyList(), false));

        CapturingSparkJobService sparkJobService = new CapturingSparkJobService();
        @SuppressWarnings("unchecked")
        ObjectProvider<SparkJobService> sparkJobServiceProvider = mock(ObjectProvider.class);
        when(sparkJobServiceProvider.getIfAvailable()).thenReturn(sparkJobService);

        BenchmarkServiceImpl service = new BenchmarkServiceImpl(logAnalysisService, sparkJobServiceProvider);
        BenchmarkRequest request = new BenchmarkRequest();
        request.setInputPath("/course/logs/Zookeeper.log");
        request.setOutputPath(" ");
        request.setRunSpark(true);

        BenchmarkResponse response = service.runLogLevelBenchmark(request);

        assertThat(response.getDistributed()).isNotNull();
        assertThat(response.getDistributed().getStatus()).isEqualTo("SUCCESS");
        assertThat(sparkJobService.submittedRequest.get()).isNotNull();
        assertThat(sparkJobService.submittedRequest.get().getOutputPath()).isEqualTo(" ");
    }

    private static final class CapturingSparkJobService implements SparkJobService {

        private final AtomicReference<SparkJobRequest> submittedRequest = new AtomicReference<>();

        @Override
        public boolean isEnabled() {
            return true;
        }

        @Override
        public SparkJobResponse submitLogLevelJob(SparkJobRequest request) {
            submittedRequest.set(request);
            return response(SparkJobStatus.SUCCESS);
        }

        @Override
        public SparkJobResponse getJob(String jobId) {
            return response(SparkJobStatus.SUCCESS);
        }

        @Override
        public java.util.List<SparkJobResponse> listJobs() {
            return Collections.emptyList();
        }

        private SparkJobResponse response(SparkJobStatus status) {
            Instant now = Instant.now();
            return new SparkJobResponse("job-1", "application_1_1", status, "/course/logs/Zookeeper.log",
                    "/course/spark-output/loglevel/Zookeeper-20260604-144700", now, now, now, 10L, null, null, null);
        }
    }
}
