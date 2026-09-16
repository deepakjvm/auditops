package com.adjectus.silver.service;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.net.URI;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

@Service
public class StorageService {
  private static final Logger log = LoggerFactory.getLogger(StorageService.class);

  private final S3Client s3Client;
  private final String bucket;
  private final String endpoint;

  public StorageService(
      @Value("${storage.minio.endpoint:http://127.0.0.1:9000}") String endpoint,
      @Value("${storage.minio.access-key:minioadmin}") String accessKey,
      @Value("${storage.minio.secret-key:minioadmin}") String secretKey,
      @Value("${storage.minio.bucket:proforma-invoices}") String bucket,
      @Value("${storage.minio.region:us-east-1}") String region) {
    this.endpoint = endpoint;
    this.bucket = bucket;
    this.s3Client =
        S3Client.builder()
            .endpointOverride(URI.create(endpoint))
            .credentialsProvider(
                StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
            .region(Region.of(region))
            .serviceConfiguration(
                S3Configuration.builder().pathStyleAccessEnabled(true).build())
            .build();
  }

  @PostConstruct
  public void init() {
    try {
      s3Client.headBucket(HeadBucketRequest.builder().bucket(bucket).build());
      log.info("Storage bucket '{}' already exists.", bucket);
      setBucketPublicReadPolicy();
    } catch (NoSuchBucketException e) {
      createBucket();
    } catch (S3Exception e) {
      if (e.statusCode() == 404) {
        createBucket();
      } else {
        log.warn("Could not verify bucket '{}' status: {}", bucket, e.getMessage());
      }
    } catch (Exception e) {
      log.warn("Unable to connect to MinIO on startup: {}. Will retry on file upload.", e.getMessage());
    }
  }

  private void createBucket() {
    try {
      s3Client.createBucket(CreateBucketRequest.builder().bucket(bucket).build());
      log.info("Created storage bucket '{}'.", bucket);
      setBucketPublicReadPolicy();
    } catch (Exception ex) {
      log.error("Failed to create storage bucket '{}': {}", bucket, ex.getMessage());
    }
  }

  private void setBucketPublicReadPolicy() {
    try {
      String policy =
          """
          {
            "Version": "2012-10-17",
            "Statement": [
              {
                "Effect": "Allow",
                "Principal": "*",
                "Action": ["s3:GetObject"],
                "Resource": ["arn:aws:s3:::%s/*"]
              }
            ]
          }
          """.formatted(bucket);
      s3Client.putBucketPolicy(
          PutBucketPolicyRequest.builder().bucket(bucket).policy(policy).build());
      log.info("Set public read policy on bucket '{}'.", bucket);
    } catch (Exception e) {
      log.warn("Could not set public read policy on bucket '{}': {}", bucket, e.getMessage());
    }
  }

  public String upload(MultipartFile file, String folder) throws IOException {
    String originalFilename = file.getOriginalFilename();
    String safeFilename =
        originalFilename != null ? originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_") : "file";
    String key = folder + "/" + UUID.randomUUID() + "-" + safeFilename;

    PutObjectRequest putObjectRequest =
        PutObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .contentType(file.getContentType())
            .build();

    s3Client.putObject(
        putObjectRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
    return getUrl(key);
  }

  public String extractKey(String url) {
    if (url == null) return null;
    String prefix = "/" + bucket + "/";
    int idx = url.indexOf(prefix);
    if (idx != -1) {
      return url.substring(idx + prefix.length());
    }
    return url;
  }

  public byte[] download(String keyOrUrl) {
    String key = extractKey(keyOrUrl);
    return s3Client
        .getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build())
        .asByteArray();
  }

  public ResponseInputStream<GetObjectResponse> getObjectStream(String keyOrUrl) {
    String key = extractKey(keyOrUrl);
    return s3Client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
  }

  public String getUrl(String key) {
    if (key == null) return null;
    return endpoint + "/" + bucket + "/" + key;
  }

  public String getBucket() {
    return bucket;
  }
}
