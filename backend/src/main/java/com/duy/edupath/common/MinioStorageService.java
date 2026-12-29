package com.duy.edupath.common;

import io.minio.GetObjectArgs;
import io.minio.GetPresignedObjectUrlArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import io.minio.http.Method;
import java.io.InputStream;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class MinioStorageService {

    private final MinioClient minioClient;
    private final MinioClient presignClient;
    private final String bucket;
    private boolean bucketInitialized;

    public MinioStorageService(MinioClient minioClient,
            @Qualifier("minioPresignClient") MinioClient presignClient,
            @Value("${app.minio.bucket}") String bucket) {
        this.minioClient = minioClient;
        this.presignClient = presignClient;
        this.bucket = bucket;
    }

    public String upload(String originalFilename, String contentType, InputStream input, long size) throws Exception {
        if (size < 0) {
            throw new IllegalArgumentException("Object size must be known and non-negative.");
        }
        ensureBucket();
        String objectKey = UUID.randomUUID() + safeExtension(originalFilename);
        minioClient.putObject(PutObjectArgs.builder()
                .bucket(bucket)
                .object(objectKey)
                .stream(input, size, -1)
                .contentType(contentType)
                .build());
        return objectKey;
    }

    public InputStream download(String objectKey) throws Exception {
        return minioClient.getObject(GetObjectArgs.builder().bucket(bucket).object(objectKey).build());
    }

    public String createDownloadUrl(String objectKey) throws Exception {
        return presignClient.getPresignedObjectUrl(GetPresignedObjectUrlArgs.builder()
                .method(Method.GET)
                .bucket(bucket)
                .object(objectKey)
                .expiry(15, TimeUnit.MINUTES)
                .build());
    }

    public void delete(String objectKey) throws Exception {
        minioClient.removeObject(RemoveObjectArgs.builder().bucket(bucket).object(objectKey).build());
    }

    private String safeExtension(String filename) {
        if (filename == null) {
            return "";
        }
        int extensionIndex = filename.lastIndexOf('.');
        if (extensionIndex < 0 || extensionIndex == filename.length() - 1) {
            return "";
        }
        String extension = filename.substring(extensionIndex).toLowerCase(java.util.Locale.ROOT);
        return extension.matches("\\.[a-z0-9]{1,10}") ? extension : "";
    }

    private synchronized void ensureBucket() throws Exception {
        if (!bucketInitialized) {
            if (!minioClient.bucketExists(io.minio.BucketExistsArgs.builder().bucket(bucket).build())) {
                minioClient.makeBucket(io.minio.MakeBucketArgs.builder().bucket(bucket).build());
            }
            bucketInitialized = true;
        }
    }
}
