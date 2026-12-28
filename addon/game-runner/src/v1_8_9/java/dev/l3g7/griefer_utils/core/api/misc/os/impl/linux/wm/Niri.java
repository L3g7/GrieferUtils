/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.wm;

import com.google.gson.JsonElement;
import dev.l3g7.griefer_utils.core.api.bridges.Bridge.ExclusiveTo;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.Linux.WindowManager;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.Display;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.lang.management.ManagementFactory;
import java.util.Optional;
import java.util.concurrent.TimeoutException;
import java.util.stream.StreamSupport;

import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.LABY_3;
import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.LABY_4;
import static dev.l3g7.griefer_utils.core.api.misc.os.impl.linux.wm.WMUtil.shell;

@Singleton
public class Niri implements WindowManager {

	@Override
	public @Nullable String getWindowMaximizeErrorMessage() {
		return null;
	}

	@Override
	public void maximizeWindow() {
		try {
			String appId = "minecraft-" + ManagementFactory.getRuntimeMXBean().getName().split("@")[0];

			Optional<Long> windowId = StreamSupport.stream(shell("niri msg --json windows").asJsonArray().spliterator(), false)
				.map(JsonElement::getAsJsonObject)
				.filter(e -> e.has("app_id") && !e.get("app_id").isJsonNull()
					&& e.get("app_id").getAsString().equals(appId))
				.map(e -> e.get("id").getAsLong())
				.findAny();

			if (windowId.isEmpty())
				throw new IllegalStateException("No window match");

			String res = shell("niri msg action set-window-width --id " + windowId.get() + " 100%").asString().trim();
			if (!res.isEmpty()) // niri prints nothing on success
				throw new IllegalStateException("Response: '" + res + "'");
		} catch (InterruptedException | TimeoutException | IOException e) {
			throw new RuntimeException(e);
		}
	}

	// Set Window app ID for better window detection
	// Matching the PID does not work for every WM (kms)
	// See https://github.com/niri-wm/niri/issues/2563

	@ExclusiveTo(LABY_3)
	@Mixin(Minecraft.class)
	public static class MixinMinecraft {
		@Inject(method = "createDisplay", at = @At("HEAD"))
		void injectCreateDisplay(CallbackInfo ci) {
			String appId = "minecraft-" + ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
			System.setProperty("LWJGL_WM_CLASS", appId);
		}
	}

	@ExclusiveTo(LABY_4)
	@Mixin(Display.class)
	public static class MixinDisplay {
		@Inject(method = "create(Lorg/lwjgl/opengl/PixelFormat;)V", at = @At(value = "INVOKE", target = "Lnet/labymod/gfx_lwjgl3/client/gfx/pipeline/backend/lwjgl3/glfw/util/GLFWUtil;applyDefaultWindowHints()V", shift = At.Shift.AFTER))
		private static void injectCreateDisplay(CallbackInfo ci) {
			String appId = "minecraft-" + ManagementFactory.getRuntimeMXBean().getName().split("@")[0];
			GLFW.glfwWindowHintString(GLFW.GLFW_X11_CLASS_NAME, appId);
			GLFW.glfwWindowHintString(GLFW.GLFW_X11_INSTANCE_NAME, appId);
			GLFW.glfwWindowHintString(GLFW.GLFW_WAYLAND_APP_ID, appId);
		}
	}

}
