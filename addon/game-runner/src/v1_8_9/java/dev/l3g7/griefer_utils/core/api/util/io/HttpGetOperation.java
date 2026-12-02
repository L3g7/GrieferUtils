/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.util.io;

import dev.l3g7.griefer_utils.core.api.misc.CustomSSLSocketFactoryProvider;
import dev.l3g7.griefer_utils.core.api.misc.primitives.containers.Result;

import javax.net.ssl.HttpsURLConnection;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashMap;
import java.util.Map;

/**
 * A wrapper class for reading the contents of a URL using HTTP GET.
 */
public class HttpGetOperation extends ReadOperation {

	private final String url;
	private final Map<String, String> headers = new HashMap<>();
	private HttpURLConnection connection = null;

	HttpGetOperation(String url) {
		this.url = url;
	}

	private HttpURLConnection open() throws URISyntaxException, IOException {
		if (connection != null)
			return connection;

		connection = (HttpURLConnection) new URI(url).toURL().openConnection();

		if (connection instanceof HttpsURLConnection)
			((HttpsURLConnection) connection).setSSLSocketFactory(CustomSSLSocketFactoryProvider.getCustomFactory());

		connection.addRequestProperty("User-Agent", IO.getUserAgent());
		headers.forEach(connection::addRequestProperty);
		connection.setConnectTimeout(10000);
		return connection;
	}

	@Override
	protected String getType() {
		return "HTTP GET";
	}

	public HttpGetOperation withRequestHeader(String name, String value) {
		if (connection != null)
			throw new IllegalStateException("Cannot set headers after read!");

		headers.put(name, value);
		return this;
	}

	/**
	 * @return the HTTP response code, or -1 if the request failed.
	 */
	public int getResponseCode() {
		return Result.tryGet(this::open)
			.map(HttpURLConnection::getResponseCode)
			.unwrapOr(-1);
	}

	@Override
	protected InputStream getIn() throws Exception {
		return open().getInputStream();
	}

	@Override
	protected long predictSize() {
		return Result.tryGet(() -> Long.parseLong(open().getHeaderField("Content-Length")))
			.unwrapOr(FALLBACK_SIZE);
	}

}
