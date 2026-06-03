package com.hdfsmanager.loganalysis.service;

import com.hdfsmanager.metadata.service.HBaseMetadataService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class LogAnalysisServiceImplTest {

    @Test
    void matchesCaseInsensitiveLevelWordsInNonStandardLogLines() throws Exception {
        @SuppressWarnings("unchecked")
        ObjectProvider<HBaseMetadataService> metadataServiceProvider = mock(ObjectProvider.class);
        LogAnalysisServiceImpl service = new LogAnalysisServiceImpl(null, metadataServiceProvider);

        assertThat(service.matchLevel("2026-05-16 16:20:00 warning datanode block report delayed"))
                .isEqualTo("WARN");
        assertThat(service.matchLevel("2026-05-16 16:20:01 info namenode started"))
                .isEqualTo("INFO");
    }
}

