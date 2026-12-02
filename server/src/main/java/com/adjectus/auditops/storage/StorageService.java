package com.adjectus.auditops.storage;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.ResponseInputStream;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.http.AbortableInputStream;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.GetObjectResponse;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.GetObjectPresignRequest;

@Service
public class StorageService {
  private static final Logger log = LoggerFactory.getLogger(StorageService.class);

  private final S3Client s3Client;
  private final S3Presigner s3Presigner;
  private final String bucket;
  private final String endpoint;
  private final String region;
  private final boolean inMemory;
  private final Map<String, byte[]> inMemoryStorage = new ConcurrentHashMap<>();

  @Autowired(required = false)
  private PdfCompressionService pdfCompressionService;

  public StorageService(
      @Value("${storage.minio.endpoint:}") String endpoint,
      @Value("${storage.minio.access-key:}") String accessKey,
      @Value("${storage.minio.secret-key:}") String secretKey,
      @Value("${storage.minio.bucket:proforma-invoices}") String bucket,
      @Value("${storage.minio.region:us-east-1}") String region) {
    this.endpoint = (endpoint != null && !endpoint.isBlank()) ? endpoint.trim() : null;
    this.bucket = bucket;
    this.region = (region != null && !region.isBlank()) ? region.trim() : "us-east-1";
    this.inMemory = "in-memory".equalsIgnoreCase(this.endpoint);

    if (this.inMemory) {
      this.s3Client = null;
      this.s3Presigner = null;
      log.info("StorageService initialized in IN-MEMORY mode for bucket '{}'.", this.bucket);
      return;
    }

    var s3Builder = S3Client.builder().region(Region.of(this.region));
    var presignerBuilder = S3Presigner.builder().region(Region.of(this.region));

    if (this.endpoint != null && !this.endpoint.isBlank()) {
      URI endpointUri = URI.create(this.endpoint);
      s3Builder.endpointOverride(endpointUri);
      s3Builder.serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build());
      presignerBuilder.endpointOverride(endpointUri);
      presignerBuilder.serviceConfiguration(
          S3Configuration.builder().pathStyleAccessEnabled(true).build());
    }

    if (accessKey != null && !accessKey.isBlank() && secretKey != null && !secretKey.isBlank()) {
      var creds =
          StaticCredentialsProvider.create(
              AwsBasicCredentials.create(accessKey.trim(), secretKey.trim()));
      s3Builder.credentialsProvider(creds);
      presignerBuilder.credentialsProvider(creds);
    } else {
      // Default for AWS ECS (Task Role, Web Identity, EC2 Instance metadata)
      var defaultCreds = DefaultCredentialsProvider.create();
      s3Builder.credentialsProvider(defaultCreds);
      presignerBuilder.credentialsProvider(defaultCreds);
    }

    this.s3Client = s3Builder.build();
    this.s3Presigner = presignerBuilder.build();
  }

  @PreDestroy
  public void destroy() {
    if (s3Presigner != null) {
      try {
        s3Presigner.close();
      } catch (Exception ignored) {
      }
    }
    if (s3Client != null) {
      try {
        s3Client.close();
      } catch (Exception ignored) {
      }
    }
  }

  @PostConstruct
  public void init() {
    if (inMemory) {
      log.info("StorageService running in in-memory mode; skipping bucket verification.");
      return;
    }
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
      log.warn(
          "Unable to connect to MinIO on startup: {}. Will retry on file upload.", e.getMessage());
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
          """
              .formatted(bucket);
      s3Client.putBucketPolicy(
          PutBucketPolicyRequest.builder().bucket(bucket).policy(policy).build());
      log.info("Set public read policy on bucket '{}'.", bucket);
    } catch (Exception e) {
      log.warn("Could not set public read policy on bucket '{}': {}", bucket, e.getMessage());
    }
  }

  public String upload(MultipartFile file, String folder) throws IOException {
    if (file == null || file.isEmpty()) {
      return null;
    }

    if (pdfCompressionService != null) {
      if (isPdfFolder(folder)) {
        file = pdfCompressionService.validateAndCompressPdf(file, folder);
      } else if ("variance-reports".equals(folder)) {
        if (file.getSize() > 5L * 1024 * 1024) {
          double sizeMb = (double) file.getSize() / (1024 * 1024);
          throw new ResponseStatusException(
              HttpStatus.BAD_REQUEST,
              String.format(
                  "Variance report file '%s' exceeds the 5 MB limit (%.2f MB).",
                  file.getOriginalFilename(),
                  sizeMb));
        }
      }
    }

    String originalFilename = file.getOriginalFilename();
    String safeFilename =
        originalFilename != null ? originalFilename.replaceAll("[^a-zA-Z0-9._-]", "_") : "file";
    String key = folder + "/" + UUID.randomUUID() + "-" + safeFilename;

    if (inMemory) {
      inMemoryStorage.put(key, file.getBytes());
      String url = getUrl(key);
      registerRollbackDelete(url);
      log.info("[In-Memory] Uploaded file '{}' ({} bytes) to '{}'", safeFilename, file.getSize(), url);
      return url;
    }

    PutObjectRequest putObjectRequest =
        PutObjectRequest.builder()
            .bucket(bucket)
            .key(key)
            .contentType(file.getContentType())
            .build();

    s3Client.putObject(
        putObjectRequest, RequestBody.fromInputStream(file.getInputStream(), file.getSize()));
    String url = getUrl(key);
    registerRollbackDelete(url);
    log.info("Uploaded file '{}' ({} bytes, content-type: {}) to '{}'", safeFilename, file.getSize(), file.getContentType(), url);
    return url;
  }

  public boolean isPdfFolder(String folder) {
    if (folder == null) return false;
    return folder.equals("brand-agreements")
        || folder.equals("vendor-documents")
        || folder.equals("invoices")
        || folder.equals("purchase-orders")
        || folder.equals("sign-offs")
        || folder.equals("sign-off-copies")
        || folder.equals("billing-bills");
  }

  public String extractKey(String url) {
    if (url == null || url.isBlank()) return null;
    if (url.startsWith("http://") || url.startsWith("https://")) {
      try {
        URI uri = URI.create(url);
        String path = uri.getPath();
        if (path != null) {
          while (path.startsWith("/")) {
            path = path.substring(1);
          }
          if (path.startsWith(bucket + "/")) {
            path = path.substring(bucket.length() + 1);
          }
          return path;
        }
      } catch (Exception e) {
        // fallback to substring search below
      }
    }
    String prefix = "/" + bucket + "/";
    int idx = url.indexOf(prefix);
    if (idx != -1) {
      return url.substring(idx + prefix.length());
    }
    return url;
  }

  public String generatePresignedUrl(String keyOrUrl, Duration duration) {
    if (keyOrUrl == null || keyOrUrl.isBlank()) {
      return null;
    }
    if (inMemory || s3Presigner == null) {
      return null;
    }
    try {
      String key = extractKey(keyOrUrl);
      if (key == null || key.isBlank()) return null;
      GetObjectRequest getObjectRequest =
          GetObjectRequest.builder().bucket(bucket).key(key).build();
      GetObjectPresignRequest presignRequest =
          GetObjectPresignRequest.builder()
              .signatureDuration(duration != null ? duration : Duration.ofHours(24))
              .getObjectRequest(getObjectRequest)
              .build();
      return s3Presigner.presignGetObject(presignRequest).url().toString();
    } catch (Exception e) {
      log.warn("Could not generate presigned URL for key '{}': {}", keyOrUrl, e.getMessage());
      return null;
    }
  }

  public String getPresignedUrl(String keyOrUrl) {
    return generatePresignedUrl(keyOrUrl, null);
  }

  public String generatePresignedUrl(String keyOrUrl) {
    return generatePresignedUrl(keyOrUrl, null);
  }

  public byte[] download(String keyOrUrl) {
    String key = extractKey(keyOrUrl);
    if (inMemory) {
      byte[] data = inMemoryStorage.get(key);
      if (data == null) {
        throw new RuntimeException("File not found in in-memory storage: " + key);
      }
      return data;
    }
    return s3Client
        .getObjectAsBytes(GetObjectRequest.builder().bucket(bucket).key(key).build())
        .asByteArray();
  }

  public ResponseInputStream<GetObjectResponse> getObjectStream(String keyOrUrl) {
    String key = extractKey(keyOrUrl);
    if (inMemory) {
      byte[] data = inMemoryStorage.get(key);
      if (data == null) {
        throw new RuntimeException("File not found in in-memory storage: " + key);
      }
      GetObjectResponse response = GetObjectResponse.builder().contentLength((long) data.length).build();
      return new ResponseInputStream<>(response, AbortableInputStream.create(new ByteArrayInputStream(data)));
    }
    return s3Client.getObject(GetObjectRequest.builder().bucket(bucket).key(key).build());
  }

  public void delete(String keyOrUrl) {
    if (keyOrUrl == null || keyOrUrl.isBlank()) return;
    try {
      String key = extractKey(keyOrUrl);
      if (inMemory) {
        inMemoryStorage.remove(key);
        return;
      }
      s3Client.deleteObject(DeleteObjectRequest.builder().bucket(bucket).key(key).build());
      log.info("Deleted object with key '{}' from bucket '{}'", key, bucket);
    } catch (Exception e) {
      log.warn("Failed to delete object from storage: {}", keyOrUrl, e);
    }
  }

  /**
   * Registers a transaction synchronization so an uploaded file is deleted from storage if the
   * enclosing database transaction rolls back.
   */
  public void registerRollbackDelete(String keyOrUrl) {
    if (keyOrUrl == null || keyOrUrl.isBlank()) {
      return;
    }
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
              if (status != STATUS_COMMITTED) {
                delete(keyOrUrl);
              }
            }
          });
    }
  }

  /**
   * Deletes an object from storage after the active transaction commits (or immediately if no
   * transaction is active). Avoids removing a referenced file if the transaction later rolls back.
   */
  public void deleteAfterCommit(String keyOrUrl) {
    if (keyOrUrl == null || keyOrUrl.isBlank()) {
      return;
    }
    if (TransactionSynchronizationManager.isSynchronizationActive()) {
      TransactionSynchronizationManager.registerSynchronization(
          new TransactionSynchronization() {
            @Override
            public void afterCommit() {
              delete(keyOrUrl);
            }
          });
    } else {
      delete(keyOrUrl);
    }
  }

  /** Schedules deletion of {@code oldUrl} after commit when replaced by a different {@code newUrl}. */
  public void deleteIfReplaced(String oldUrl, String newUrl) {
    if (oldUrl != null && !oldUrl.isBlank() && !isSameObject(oldUrl, newUrl)) {
      deleteAfterCommit(oldUrl);
    }
  }

  /** Returns true when both strings refer to the same stored object key. */
  public boolean isSameObject(String urlA, String urlB) {
    if (urlA == null || urlB == null) {
      return java.util.Objects.equals(urlA, urlB);
    }
    if (urlA.equals(urlB)) {
      return true;
    }
    String keyA = extractKey(urlA);
    String keyB = extractKey(urlB);
    return keyA != null && keyA.equals(keyB);
  }

  /** Strips presigned query parameters (e.g. X-Amz-Signature) back to the canonical URL. */
  public String stripPresignedQuery(String keyOrUrl) {
    if (keyOrUrl == null || keyOrUrl.isBlank()) {
      return null;
    }
    if (keyOrUrl.contains("X-Amz-")) {
      String key = extractKey(keyOrUrl);
      return key != null ? getUrl(key) : keyOrUrl;
    }
    return keyOrUrl;
  }

  public String getUrl(String key) {
    if (key == null) return null;
    if (inMemory) {
      return "http://localhost:8081/" + bucket + "/" + key;
    }
    if (endpoint != null && !endpoint.isBlank()) {
      return endpoint + "/" + bucket + "/" + key;
    }
    return "https://" + bucket + ".s3." + region + ".amazonaws.com/" + key;
  }

  public String getBucket() {
    return bucket;
  }
}
