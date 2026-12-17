/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.player;

import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.api.misc.AvatarRenderer;
import dev.l3g7.griefer_utils.core.api.reflection.Reflection;
import dev.l3g7.griefer_utils.core.events.AccountSwitchEvent;
import dev.l3g7.griefer_utils.core.events.TickEvent.ClientTickEvent;
import dev.l3g7.griefer_utils.core.misc.player_resolver.PlayerListEntry;
import dev.l3g7.griefer_utils.core.settings.types.SwitchSetting;
import dev.l3g7.griefer_utils.features.Feature;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.ITextureObject;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.opengl.Display;
import org.lwjgl.system.MemoryStack;

import java.awt.image.BufferedImage;
import java.nio.Buffer;
import java.nio.ByteBuffer;

import static dev.l3g7.griefer_utils.core.api.bridges.Bridge.Version.LABY_3;
import static dev.l3g7.griefer_utils.core.api.event_bus.Priority.LOW;
import static dev.l3g7.griefer_utils.core.util.MinecraftUtil.mc;

@Singleton
public class AccountWindowIcon extends Feature {

	private static final int[] ICON_SIZES = { 128, 64, 48, 32, 24, 16 };

	@MainElement
	private final SwitchSetting enabled = SwitchSetting.create()
		.name("Spielerkopf als Fenster-Icon")
		.description("Ersetzt Minecrafts Icon mit dem Kopf des derzeitigen Accounts.")
		.icon("steve")
		.since("2.5-BETA-1")
		.callback(isActive -> {
			if (isActive) {
				startSetIcon();
			} else {
				Reflection.invoke(mc(), "setWindowIcon");
			}
		});

	private boolean hasSetIcon = false;
	private PlayerListEntry playerListEntry = null;

	@Override
	public void init() {
		if (isEnabled())
			startSetIcon();
	}

	@EventListener
	private void onAccountSwitch(AccountSwitchEvent event) {
		startSetIcon();
	}

	private void startSetIcon() {
		playerListEntry = PlayerListEntry.fromUUID(mc().getSession().getPlayerID());
		hasSetIcon = false;
	}

	@EventListener(priority = LOW)
	private void checkSkinLoad(ClientTickEvent event) {
		if (hasSetIcon || playerListEntry == null || playerListEntry.getSkin() == null)
			return;

		ITextureObject textureObject = mc().getTextureManager().getTexture(playerListEntry.getSkin());
		int[] skinData = ((DynamicTexture) textureObject).getTextureData();
		BufferedImage skin = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
		skin.setRGB(0, 0, 64, 64, skinData, 0, 64);

		ByteBuffer[] icons = new ByteBuffer[ICON_SIZES.length];
		for (int i = 0; i < ICON_SIZES.length; i++) {
			BufferedImage avatar = AvatarRenderer.renderAvatar(skin, ICON_SIZES[i]);

			// Convert to ByteBuffer
			int[] avatarData = avatar.getRGB(0, 0, avatar.getWidth(), avatar.getHeight(), null, 0, avatar.getWidth());
			ByteBuffer buf = icons[i] = ByteBuffer.allocateDirect(4 * avatarData.length);
			for(int pixel : avatarData)
				buf.putInt(pixel << 8 | pixel >> 24 & 255);
			((Buffer) buf).flip();
		}

		setIcon(icons);
		hasSetIcon = true;
	}

	private static void setIcon(ByteBuffer... icons) {
		if (LABY_3.isActive()) {
			Display.setIcon(icons);
			return;
		}

		try (MemoryStack stack = MemoryStack.stackPush()) {
			GLFWImage.Buffer images = GLFWImage.malloc(icons.length, stack);
			for (int i = 0; i < icons.length; i++) {
				int iconSize = (int) Math.sqrt(icons[i].remaining() / 4d);
				images.get(i).set(iconSize, iconSize, icons[i]);
			}

			GLFW.glfwSetWindowIcon(Display.getWindowHandle(), images);
		}
	}

}
