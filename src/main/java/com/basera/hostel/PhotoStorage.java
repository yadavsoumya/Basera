package com.basera.hostel;

import java.net.URI;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;

/** Photo files in a private Supabase Storage bucket, reached through its S3-compatible address. */
@Component
class PhotoStorage {

	private final S3Client s3;

	private final String bucket;

	PhotoStorage(@Value("${basera.storage.endpoint}") String endpoint, @Value("${basera.storage.region}") String region,
			@Value("${basera.storage.access-key}") String accessKey,
			@Value("${basera.storage.secret-key}") String secretKey, @Value("${basera.storage.bucket}") String bucket) {
		this.bucket = bucket;
		this.s3 = endpoint.isBlank() ? null : S3Client.builder()
			.endpointOverride(URI.create(endpoint))
			.region(Region.of(region))
			.credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(accessKey, secretKey)))
			.forcePathStyle(true)
			// AWS-only chunking and checksum headers, which other S3-compatible services may not understand.
			.serviceConfiguration(options -> options.chunkedEncodingEnabled(false))
			.requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
			.responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
			.build();
	}

	boolean isReady() {
		return s3 != null;
	}

	void save(String path, String contentType, byte[] content) {
		s3.putObject(request -> request.bucket(bucket).key(path).contentType(contentType),
				RequestBody.fromBytes(content));
	}

	byte[] load(String path) {
		return s3.getObjectAsBytes(request -> request.bucket(bucket).key(path)).asByteArray();
	}

	void delete(String path) {
		s3.deleteObject(request -> request.bucket(bucket).key(path));
	}

}
