package com.souqsayarat.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.CreateBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.PutBucketPolicyRequest;

import java.net.URI;

@Configuration
@EnableConfigurationProperties(StorageProperties.class)
public class StorageConfig {

    private static final Logger log = LoggerFactory.getLogger(StorageConfig.class);

    /**
     * Creates a path-style S3 client for the configured S3-compatible endpoint and credentials.
     *
     * @param properties storage endpoint, region, and credentials
     * @return configured synchronous S3 client
     */
    @Bean
    S3Client s3Client(StorageProperties properties) {
        return S3Client.builder()
                .endpointOverride(URI.create(properties.endpoint()))
                .region(Region.of(properties.region()))
                .credentialsProvider(StaticCredentialsProvider.create(
                        AwsBasicCredentials.create(properties.accessKey(), properties.secretKey())))
                .forcePathStyle(true)
                .build();
    }

    /**
     * Creates a startup runner that optionally creates the image bucket and public-read policy.
     *
     * @param s3Client configured S3 client
     * @param properties bucket bootstrap settings
     * @return runner executed after application startup
     */
    @Bean
    ApplicationRunner ensureBucketExists(S3Client s3Client, StorageProperties properties) {
        return (ApplicationArguments args) -> {
            if (!properties.autoCreateBucket()) {
                // Production: the bucket is expected to already exist and its access is
                // managed by the provider. Don't try to create it or set a public policy.
                log.info("storage.s3.auto-create-bucket=false; skipping bucket bootstrap for '{}'",
                        properties.bucket());
                return;
            }
            try {
                s3Client.headBucket(HeadBucketRequest.builder().bucket(properties.bucket()).build());
            } catch (NoSuchBucketException e) {
                s3Client.createBucket(CreateBucketRequest.builder().bucket(properties.bucket()).build());
                try {
                    s3Client.putBucketPolicy(PutBucketPolicyRequest.builder()
                            .bucket(properties.bucket())
                            .policy(publicReadPolicy(properties.bucket()))
                            .build());
                } catch (AwsServiceException policyError) {
                    // Real S3-compatible providers often reject anonymous bucket policies
                    // (e.g. AWS Block Public Access). The bucket still exists; log and continue
                    // so startup isn't blocked — manage public access via the provider instead.
                    log.warn("Created bucket '{}' but could not set public-read policy ({}). "
                                    + "Configure public read access via your storage provider.",
                            properties.bucket(), policyError.getMessage());
                }
            }
        };
    }

    /**
     * Builds the S3 bucket policy allowing anonymous reads of image objects.
     *
     * @param bucket bucket name inserted into the resource ARN
     * @return JSON bucket policy
     */
    private static String publicReadPolicy(String bucket) {
        return """
                {
                  "Version": "2012-10-17",
                  "Statement": [{
                    "Effect": "Allow",
                    "Principal": "*",
                    "Action": "s3:GetObject",
                    "Resource": "arn:aws:s3:::%s/*"
                  }]
                }
                """.formatted(bucket);
    }
}
