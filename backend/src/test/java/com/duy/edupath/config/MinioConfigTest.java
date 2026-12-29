package com.duy.edupath.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.duy.edupath.common.MinioStorageService;
import io.minio.MinioClient;
import java.net.URI;
import org.junit.jupiter.api.Test;

class MinioConfigTest {
    @Test
    void signsDownloadsWithPublicEndpointWithoutConnectingToIt() throws Exception {
        MinioClient presignClient = new MinioConfig().minioPresignClient(
                "http://localhost:9000", "test-access", "test-secret", "us-east-1");
        MinioStorageService storage = new MinioStorageService(mock(MinioClient.class), presignClient, "documents");
        URI url = URI.create(storage.createDownloadUrl("notes.pdf"));
        assertThat(url.getHost()).isEqualTo("localhost");
        assertThat(url.getPort()).isEqualTo(9000);
        assertThat(url.getPath()).isEqualTo("/documents/notes.pdf");
        assertThat(url.getQuery()).contains("X-Amz-Signature=", "X-Amz-Expires=900");
    }
}
