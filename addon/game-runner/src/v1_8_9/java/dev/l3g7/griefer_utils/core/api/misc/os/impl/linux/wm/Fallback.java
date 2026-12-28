/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.wm;

import dev.l3g7.griefer_utils.core.api.BugReporter;
import dev.l3g7.griefer_utils.core.api.bridges.Bridge;
import dev.l3g7.griefer_utils.core.api.bridges.Bridge.ExclusiveTo;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.Linux;
import dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.Linux.WindowManager;
import dev.l3g7.griefer_utils.core.misc.TickScheduler;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.Display;

import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.LABY_3;
import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.LABY_4;
import static org.lwjgl.glfw.GLFW.GLFW_PLATFORM_X11;

public class Fallback {

	@Bridge
	@Singleton
	@ExclusiveTo(LABY_3)
	public static class Laby3 implements WindowManager {

		@Override
		public @Nullable String getWindowMaximizeErrorMessage() {
			return "Maximierung ist für " + Linux.getWMString() + " nur mit LabyMod 4 implementiert.";
		}

		@Override
		public void maximizeWindow() {}
	}

	@Bridge
	@Singleton
	@ExclusiveTo(LABY_4)
	public static class Laby4 implements WindowManager {

		private static final String[] KNOWN_SAFE_DES = new String[]{
			"xfce", "lxde", "lxqt", "mate",
			"kde", // Plasma
			"dde", "deepin", // Deepin
			"cosmic", // PopOS
		};

		private static final String[] KNOWN_SAFE_DE_BASES = new String[]{
			"gnome", "unity", // Ubuntu
			"cinnamon", // Mint
		};

		@Override
		public @Nullable String getWindowMaximizeErrorMessage() {
			boolean isX11OrXWayland = GLFW.glfwGetPlatform() == GLFW_PLATFORM_X11;
			String desktop = System.getenv("XDG_CURRENT_DESKTOP").toLowerCase();

			// Check if WM / DE is known to work
			if (isX11OrXWayland) {
				for (String knownSafeDE : KNOWN_SAFE_DES)
					if (desktop.equals(knownSafeDE))
						return null;

				for (String knownSafeDE : KNOWN_SAFE_DE_BASES)
					if (desktop.contains(knownSafeDE))
						return null;
			}

			BugReporter.reportError("Unsupported WM: " + Linux.getWMString());
			return "Maximierung ist für " + Linux.getWMString() + " nur mit LabyMod 4 implementiert.";
		}

		@Override
		public void maximizeWindow() {
			TickScheduler.sync(() -> GLFW.glfwMaximizeWindow(Display.getWindowHandle()));
		}
	}

}
