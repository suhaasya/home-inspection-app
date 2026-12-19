package com.homeinspection.media;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.ResponseBytes;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MediaStorageServiceTest {

    @Mock
    private S3Client s3Client;

    @Mock
    private S3Presigner s3Presigner;

    private MediaStorageService service;

    @BeforeEach
    void setUp() {
        StorageProperties properties = new StorageProperties(
                "http://localhost:9000",
                "http://localhost:9000",
                "home-inspection-media",
                "minioadmin",
                "minioadmin",
                "us-east-1",
                15,
                true,
                false
        );
        service = new MediaStorageService(s3Client, s3Presigner, properties);
    }

    @Test
    void uploadsObjectToConfiguredBucket() {
        byte[] bytes = "hello".getBytes(StandardCharsets.UTF_8);
        service.upload("company/logo/cmp_01.png", new ByteArrayInputStream(bytes), "image/png", bytes.length);

        verify(s3Client).putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void generatesPresignedGetUrlAndReturnsNullForBlankKey() throws Exception {
        assertThat(service.generatePresignedGetUrl(null)).isNull();
        assertThat(service.generatePresignedGetUrl("  ")).isNull();

        PresignedGetObjectRequest presigned = mock(PresignedGetObjectRequest.class);
        when(presigned.url()).thenReturn(URI.create("http://localhost:9000/home-inspection-media/test.jpg?sig=1").toURL());
        when(s3Presigner.presignGetObject(any(GetObjectPresignRequest.class))).thenReturn(presigned);

        String url = service.generatePresignedGetUrl("test.jpg");
        assertThat(url).isEqualTo("http://localhost:9000/home-inspection-media/test.jpg?sig=1");
    }

    @Test
    void downloadsBytesAndDeletesObject() {
        byte[] expected = "pdf-bytes".getBytes(StandardCharsets.UTF_8);
        when(s3Client.getObjectAsBytes(any(GetObjectRequest.class)))
                .thenReturn(ResponseBytes.fromByteArray(GetObjectResponse.builder().build(), expected));

        assertThat(service.downloadBytes("reports/pdf_01.pdf")).isEqualTo(expected);

        service.delete("reports/pdf_01.pdf");
        verify(s3Client).deleteObject(any(DeleteObjectRequest.class));
    }
}
