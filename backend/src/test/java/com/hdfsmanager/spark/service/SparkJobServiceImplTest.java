package com.hdfsmanager.spark.service;

import com.hdfsmanager.common.error.HdfsOperationException;
import com.hdfsmanager.config.HBaseProperties;
import com.hdfsmanager.config.SparkProperties;
import com.hdfsmanager.infrastructure.hdfs.HdfsFileSystemProvider;
import com.hdfsmanager.spark.dto.SparkJobRequest;
import com.hdfsmanager.spark.dto.SparkJobResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.AbstractExecutorService;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

class SparkJobServiceImplTest {

    @Test
    void springInstantiatesServiceWithDependencyConstructor() {
        try (AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext()) {
            SparkProperties sparkProperties = newSparkProperties();

            context.registerBean(SparkProperties.class, () -> sparkProperties);
            context.registerBean(HdfsFileSystemProvider.class, () -> mock(HdfsFileSystemProvider.class));
            context.registerBean(SparkJobServiceImpl.class);
            context.refresh();

            SparkJobService service = context.getBean(SparkJobService.class);

            assertThat(service).isInstanceOf(SparkJobServiceImpl.class);
            assertThat(service.isEnabled()).isTrue();
        }
    }

    @Test
    void generatesDefaultOutputPathWhenRequestOmitsOutputPath() {
        SparkProperties sparkProperties = newSparkProperties();

        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseProperties> hbasePropertiesProvider = mock(ObjectProvider.class);
        SparkJobServiceImpl service = new SparkJobServiceImpl(sparkProperties, hbasePropertiesProvider,
                mock(HdfsFileSystemProvider.class), new NoOpExecutorService());

        SparkJobRequest request = new SparkJobRequest();
        request.setInputPath("/course/logs/Zookeeper.log");
        request.setOutputPath(" ");
        request.setWriteToHBase(false);

        try {
            SparkJobResponse response = service.submitLogLevelJob(request);

            assertThat(response.getInputPath()).isEqualTo("/course/logs/Zookeeper.log");
            assertThat(response.getOutputPath()).startsWith("/course/spark-output/loglevel/Zookeeper-");
            assertThat(response.getOutputPath()).matches("/course/spark-output/loglevel/Zookeeper-\\d{8}-\\d{6}");
        } finally {
            service.shutdown();
        }
    }

    @Test
    void keepsExplicitOutputPathWhenRequestProvidesOne() {
        SparkProperties sparkProperties = newSparkProperties();

        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseProperties> hbasePropertiesProvider = mock(ObjectProvider.class);
        SparkJobServiceImpl service = new SparkJobServiceImpl(sparkProperties, hbasePropertiesProvider,
                mock(HdfsFileSystemProvider.class), new NoOpExecutorService());

        SparkJobRequest request = new SparkJobRequest();
        request.setInputPath("/course/logs/Zookeeper.log");
        request.setOutputPath("/custom/output/path");
        request.setWriteToHBase(false);

        try {
            SparkJobResponse response = service.submitLogLevelJob(request);

            assertThat(response.getOutputPath()).isEqualTo("/custom/output/path");
        } finally {
            service.shutdown();
        }
    }

    @Test
    void passesDefaultBucketMinutesToSparkSubmitCommand() {
        SparkProperties sparkProperties = newSparkProperties();

        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseProperties> hbasePropertiesProvider = mock(ObjectProvider.class);
        SparkJobServiceImpl service = new SparkJobServiceImpl(sparkProperties, hbasePropertiesProvider,
                mock(HdfsFileSystemProvider.class), new NoOpExecutorService());
        SparkJobServiceImpl.SparkJobRecord record = new SparkJobServiceImpl.SparkJobRecord(
                "job-1", "/course/logs/Zookeeper.log", "/course/spark-output/result.json", 1, null, false);

        try {
            assertThat(service.buildSparkSubmitCommand(record, false)).contains("bucket.minutes=1");
        } finally {
            service.shutdown();
        }
    }

    @Test
    void passesMaxBytesToSparkSubmitCommandWhenProvided() {
        SparkProperties sparkProperties = newSparkProperties();

        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseProperties> hbasePropertiesProvider = mock(ObjectProvider.class);
        SparkJobServiceImpl service = new SparkJobServiceImpl(sparkProperties, hbasePropertiesProvider,
                mock(HdfsFileSystemProvider.class), new NoOpExecutorService());
        SparkJobServiceImpl.SparkJobRecord record = new SparkJobServiceImpl.SparkJobRecord(
                "job-1", "/course/logs/Zookeeper.log", "/course/spark-output/result.json", 1, 52428800L, false);

        try {
            assertThat(service.buildSparkSubmitCommand(record, false)).contains("max.bytes=52428800");
        } finally {
            service.shutdown();
        }
    }

    @Test
    void rejectsResultReadBeforeJobSucceeds() {
        SparkProperties sparkProperties = newSparkProperties();

        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseProperties> hbasePropertiesProvider = mock(ObjectProvider.class);
        SparkJobServiceImpl service = new SparkJobServiceImpl(sparkProperties, hbasePropertiesProvider,
                mock(HdfsFileSystemProvider.class), new NoOpExecutorService());

        SparkJobRequest request = new SparkJobRequest();
        request.setInputPath("/course/logs/Zookeeper.log");
        request.setOutputPath("/course/spark-output/result.json");
        request.setWriteToHBase(false);

        try {
            SparkJobResponse response = service.submitLogLevelJob(request);

            assertThatThrownBy(() -> service.getLogLevelResult(response.getJobId()))
                    .isInstanceOf(HdfsOperationException.class)
                    .hasMessageContaining("only available after SUCCESS");
        } finally {
            service.shutdown();
        }
    }

    private static SparkProperties newSparkProperties() {
        SparkProperties sparkProperties = new SparkProperties();
        sparkProperties.setSparkHome("/opt/module/spark");
        sparkProperties.setHadoopConfDir("/opt/module/hadoop/etc/hadoop");
        sparkProperties.setJobJar("/home/hadoop/spark-jobs/hdfs-analysis-spark.jar");
        sparkProperties.setRequireYarnHealthy(false);
        return sparkProperties;
    }

    private static final class NoOpExecutorService extends AbstractExecutorService {

        private boolean shutdown;

        @Override
        public void shutdown() {
            shutdown = true;
        }

        @Override
        public List<Runnable> shutdownNow() {
            shutdown = true;
            return Collections.emptyList();
        }

        @Override
        public boolean isShutdown() {
            return shutdown;
        }

        @Override
        public boolean isTerminated() {
            return shutdown;
        }

        @Override
        public boolean awaitTermination(long timeout, TimeUnit unit) {
            return shutdown;
        }

        @Override
        public void execute(Runnable command) {
            // Intentionally skip external spark-submit execution in unit tests.
        }
    }
}
