/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.wm;

import dev.l3g7.griefer_utils.core.api.bridges.Bridge.Fallback;
import dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.Linux.WindowManager;
import dev.l3g7.griefer_utils.core.api.util.io.IO;
import dev.l3g7.griefer_utils.core.api.util.io.ReadOperation;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.concurrent.TimeoutException;

import static java.util.concurrent.TimeUnit.SECONDS;

/**
 * A WM that is accessed with a CLI and needs a sandbox escape when running under Flatpak.
 */
@Fallback
public abstract class CLIWindowManager implements WindowManager {

	private static final boolean NEEDS_SANDBOX_ESCAPE = Files.exists(Paths.get("/.flatpak-info"));

	public static ReadOperation shell(String command) throws InterruptedException, TimeoutException, IOException {
		return shell(false, command);
	}

	public static ReadOperation shell(boolean allowFailure, String command) throws InterruptedException, TimeoutException, IOException {
		if (NEEDS_SANDBOX_ESCAPE)
			command = "flatpak-spawn --host " + command;

		var proc = new ProcessBuilder()
			.command("sh", "-c", command)
			.start();

		if (!proc.waitFor(1, SECONDS))
			throw new TimeoutException();

		if (!allowFailure && proc.exitValue() != 0)
			throw new IllegalStateException("Exit value " + proc.exitValue());

		return IO.read(proc.getInputStream());
	}

	private static boolean canEscapeSandbox() {
		try {
			Process proc = new ProcessBuilder("flatpak-spawn", "--host", "true")
				.start();

			return proc.waitFor(1, SECONDS) && proc.exitValue() == 0;
		} catch (IOException | InterruptedException e) {
			return false;
		}
	}

	@Override
	public @Nullable String getWindowMaximizeErrorMessage() {
		if (!NEEDS_SANDBOX_ESCAPE || canEscapeSandbox())
			return null;

		String appId = System.getenv("FLATPAK_ID");
		if (appId == null)
			return "Flatpak-Sandboxing aktiv (Siehe Wiki)";
		else
			return "Flatpak-Sandboxing aktiv" + " (Siehe Wiki; App ID: " + appId + ")";
	}

	@Override
	public void maximizeWindow() {
		try {
			maximizeWindow0();
		} catch (InterruptedException | TimeoutException | IOException e) {
			throw new RuntimeException(e);
		}
	}

	protected abstract void maximizeWindow0() throws InterruptedException, TimeoutException, IOException;

}
