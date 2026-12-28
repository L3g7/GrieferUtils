/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.wm;

import dev.l3g7.griefer_utils.core.api.util.io.IO;
import dev.l3g7.griefer_utils.core.api.util.io.ReadOperation;

import java.io.IOException;
import java.util.concurrent.TimeoutException;

import static java.util.concurrent.TimeUnit.SECONDS;

public class WMUtil {

	public static ReadOperation shell(String command) throws InterruptedException, TimeoutException, IOException {
		return shell(false, command);
	}

	public static ReadOperation shell(boolean allowFailure, String command) throws InterruptedException, TimeoutException, IOException {
		var proc = new ProcessBuilder()
			.command("sh", "-c", command)
			.start();

		if (!proc.waitFor(1, SECONDS))
			throw new TimeoutException();

		if (!allowFailure && proc.exitValue() != 0)
			throw new IllegalStateException("Exit value " + proc.exitValue());

		return IO.read(proc.getInputStream());
	}

}
