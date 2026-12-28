/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc.os.impl.linux;

import dev.l3g7.griefer_utils.core.api.bridges.Bridge;
import dev.l3g7.griefer_utils.core.api.bridges.Bridge.Bridged;
import dev.l3g7.griefer_utils.core.api.bridges.Bridge.ExclusiveTo;
import dev.l3g7.griefer_utils.core.api.file_provider.FileProvider;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.api.misc.os.OS;
import dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.wm.Hyprland;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.io.File;
import java.net.URI;
import java.util.List;

import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.LINUX;

@Bridge
@Singleton
@ExclusiveTo(LINUX)
public class Linux implements OS {

	private final WindowManager windowManager;

	public Linux() {
		String desktop = System.getenv("XDG_CURRENT_DESKTOP").toLowerCase();
		if (desktop.equals("hyprland"))
			windowManager = FileProvider.getSingleton(Hyprland.class);
		else
			windowManager = FileProvider.getBridge(WindowManager.class);
	}

	public static String getWMString() {
		String sessionType = System.getenv("XDG_SESSION_TYPE");
		String desktop = System.getenv("XDG_CURRENT_DESKTOP").toLowerCase();
		return sessionType + " + " + desktop + " + " + GLFW.glfwGetPlatform();
	}

	@Override
	public @Nullable String getWindowMaximizeErrorMessage() {
		return windowManager.getWindowMaximizeErrorMessage();
	}

	@Override
	public void maximizeWindow() {
		windowManager.maximizeWindow();
	}

	@Override
	public @Nullable File chooseImageFile() {
		List<String> uris = XDGPortalImageFileChooser.chooseImageFile("Wähle ein Bild aus");
		return uris.isEmpty() ? null : new File(URI.create(uris.getFirst()));
	}

	@Bridged
	public interface WindowManager {
		@Nullable String getWindowMaximizeErrorMessage();

		void maximizeWindow();
	}

}
