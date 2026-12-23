/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc;

import dev.l3g7.griefer_utils.core.api.file_provider.FileProvider;
import dev.pymdk.awslcjsse.AwsLcJsse;
import net.minecraft.launchwrapper.Launch;

import javax.net.ssl.HttpsURLConnection;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.TrustManagerFactory;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.KeyStoreException;
import java.security.SecureRandom;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.util.UUID;

/**
 * Provides a SSLSocketFactory with modern crypto, specifically:
 * <ul>
 * <li>support for PQ (backed by aws-lc)</li>
 * <li>all TLS 1.3 cipher suites (backed by aws-lc + rustls)</li>
 * <li>updated certs (backed by webpki-roots).</li>
 * </ul>
 */
public class TLSSocketFactory {

	private static SSLSocketFactory customFactory = FallbackFactory.buildFallbackFactory();

	public static String awsLCVersion() {
		return "1.0.0";
	}

	public static String awsLCHash() {
		return "w4LAAuLs98inNLcADsnD6X/+p7DKNXvv4MyLwlSubeg=";
	}

	public static String awsLCNativeHash() {
		return switch (AwsLcJsse.platform()) {
			case "linux-aarch64" -> "qgp2271npjtZiYsBnJgv7ZuUVSp4wGnF1VC4k6heLn8=";
			case "linux-x86_64" -> "a7E1o7ecx6n9//fgnD3cAvZI//883hjVSvqXb4m8idk=";
			case "macos-aarch64" -> "qjpleY2UoQcbfOPvmIP2+qHwX24worNtVaJJvJMJ4lA=";
			case "macos-x86_64" -> "4o49R7jsf/ywsz123Wb6OvmETMshVnyseU+GY7Do8zQ=";
			case "windows-aarch64" -> "vfBmIqZRLSj3Fj5bHSSQVTftYPne2riiU4HVRv4JLwk=";
			case "windows-x86_64" -> "85a6C3CItagf127U/dc2Ts/eOmXb9ta5xjM7UxqiMBQ=";
			default -> throw new UnsupportedOperationException(AwsLcJsse.platform());
		};
	}

	public static void initializeAwsLC() {
		try {
			AwsLcJsse.initialize(Launch.assetsDir.toPath().resolve("../libraries/dev/pymdk/aws-lc-jsse/" + awsLCVersion() + "/natives/"));
			if (AwsLcJsse.isAvailable())
				customFactory = AwsLcJsse.socketFactory();
		} catch (UnsatisfiedLinkError e) {
			// Fail soft
		}
	}

	public static void upgrade(HttpURLConnection connection) {
		if (connection instanceof HttpsURLConnection conn)
			conn.setSSLSocketFactory(customFactory);
	}

	/**
	 * Provides a SSLSocketFactory which checks using certificates in resources/security/certificates/ in addition to the default ones provided by java.
	 */
	private static class FallbackFactory {
		private static SSLSocketFactory buildFallbackFactory() {
			try {
				KeyStore keyStore = getKeyStore();
				SSLContext sslContext = SSLContext.getInstance("SSL");
				TrustManagerFactory trustManagerFactory = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
				trustManagerFactory.init(keyStore);
				sslContext.init(null, trustManagerFactory.getTrustManagers(), new SecureRandom());
				return sslContext.getSocketFactory();
			} catch (GeneralSecurityException | IOException e) {
				throw new RuntimeException(e);
			}
		}

		private static KeyStore getKeyStore() throws GeneralSecurityException, IOException {
			KeyStore keyStore = KeyStore.getInstance(KeyStore.getDefaultType());
			keyStore.load(null, null);
			loadDefaultKeyStore(keyStore);

			CertificateFactory cf = CertificateFactory.getInstance("X.509");

			for (String file : FileProvider.getFiles(f -> f.endsWith(".der") && f.startsWith("assets/griefer_utils/certificates/"))) {
				try (InputStream in = FileProvider.getData(file)) {
					addCertificate(keyStore, cf.generateCertificate(in));
				}
			}

			return keyStore;
		}

		private static void loadDefaultKeyStore(KeyStore keyStore) throws GeneralSecurityException, IOException {
			String filename = System.getProperty("java.home") + "/lib/security/cacerts".replace('/', File.separatorChar);
			KeyStore defaultKeyStore = KeyStore.getInstance(KeyStore.getDefaultType());
			try (InputStream in = Files.newInputStream(Paths.get(filename))) {
				defaultKeyStore.load(in, "changeit".toCharArray());
			}

			for (TrustAnchor ta : new PKIXParameters(defaultKeyStore).getTrustAnchors())
				addCertificate(keyStore, ta.getTrustedCert());
		}

		private static void addCertificate(KeyStore keyStore, Certificate certificate) throws KeyStoreException {
			keyStore.setCertificateEntry(UUID.randomUUID().toString(), certificate);
		}
	}

}
