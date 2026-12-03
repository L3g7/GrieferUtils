/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.misc.gui.guis;

import dev.l3g7.griefer_utils.core.api.event_bus.Disableable;
import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.event_bus.EventRegisterer;
import dev.l3g7.griefer_utils.core.api.misc.Vec2d;
import dev.l3g7.griefer_utils.core.api.reflection.Reflection;
import dev.l3g7.griefer_utils.core.events.GuiScreenEvent.GuiOpenEvent;
import dev.l3g7.griefer_utils.core.events.MouseEvent;
import dev.l3g7.griefer_utils.core.events.render.RenderGameOverlayEvent;
import dev.l3g7.griefer_utils.core.events.render.ScaledResolutionInitEvent;
import dev.l3g7.griefer_utils.core.misc.CrosshairHider;
import dev.l3g7.griefer_utils.core.misc.gui.elements.laby_polyfills.DrawUtils;
import dev.l3g7.griefer_utils.core.util.render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.apache.commons.lang3.tuple.Pair;
import org.lwjgl.opengl.GL11;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static dev.l3g7.griefer_utils.core.util.MinecraftUtil.*;

public abstract class PieMenu extends Gui implements Disableable {

	private static final double INNER_RADIUS = 100;
	private static final double MAX_OUTER_RADIUS = 150;
	private static final double MAX_MOUSE_RADIUS = 40;
	private static final double HOVER_SCALE = 1.5;
	private static final int HOTBAR_HEIGHT = 24;

	public static final ResourceLocation MISC_MENU_POINT = new ResourceLocation("griefer_utils", "icons/menu_point.png");

	private List<Pair<String, List<PageEntry>>> allPages = new ArrayList<>();
	private Pair<String, List<PageEntry>> currentPage;
	private int page = 0;

	private float lockedYaw = 0f;
	private float lockedPitch = 0f;
	private long selectionStarted;
	protected boolean open = false;
	private Runnable hoveredRunnable = null;

	public PieMenu() {
		EventRegisterer.register(this);
	}

	public void open(boolean animation, List<Pair<String, List<Pair<String, Runnable>>>> allPages) {
		if (open)
			return;

		open = true;
		selectionStarted = System.currentTimeMillis();
		if (!animation)
			selectionStarted -= 1572;

		lockedYaw = player().rotationYaw;
		lockedPitch = player().rotationPitch;
		CrosshairHider.hide();

		this.allPages = allPages.stream().map(page -> {
			return Pair.of(page.getKey(), PageEntry.convert(page.getValue()));
		}).collect(Collectors.toList());

		if (!allPages.isEmpty())
			switchToPage(0);
		else
			currentPage = Pair.of("", new ArrayList<>());
	}

	public void close() {
		if (!open)
			return;

		CrosshairHider.show();
		open = false;
		if (player() == null)
			return;

		player().rotationYaw = lockedYaw;
		player().rotationPitch = lockedPitch;

		if (hoveredRunnable != null)
			hoveredRunnable.run();
	}

	@EventListener
	private void onGuiOpen(GuiOpenEvent<?> event) {
		close();
	}

	@EventListener
	public void render(RenderGameOverlayEvent event) {
		if (player() == null || player().getUniqueID() == null || player().hurtTime != 0) {
			close();
			return;
		}

		// Prevent mining / attacking
		Reflection.set(mc(), "leftClickCounter", 2);

		// Clamp gui scale
		double freeSpace = screenHeight()/2d - HOTBAR_HEIGHT;
		double scale = 1;
		if (freeSpace < MAX_OUTER_RADIUS)
			scale = freeSpace / MAX_OUTER_RADIUS;
		GlStateManager.pushMatrix();
		GlStateManager.scale(scale, scale, scale);

		Vec2d lockedCursor = new Vec2d(lockedYaw, lockedPitch);

		// If the player is looking straight up / down, set the player's cursor to the edge instead of the center
		if (lockedCursor.y() + MAX_MOUSE_RADIUS > 90)
			lockedCursor = new Vec2d(lockedCursor.x(), 90 - (float) MAX_MOUSE_RADIUS);
		else if (lockedCursor.y() - MAX_MOUSE_RADIUS < -90)
			lockedCursor = new Vec2d(lockedCursor.x(), -90 + (float) MAX_MOUSE_RADIUS);

		Vec2d screenMiddle = new Vec2d(screenWidth() / 2d, screenHeight() / 2d).mul(1 / scale);
		Vec2d relativeCursor = lockedCursor.sub(new Vec2d(player().rotationYaw, player().rotationPitch));
		Vec2d absoluteCursor = screenMiddle.sub(relativeCursor.mul(1.5));
		screenMiddle = screenMiddle.add(relativeCursor);

		// Draw player name
		DrawUtils.drawCenteredString(name(), screenMiddle.x(), screenMiddle.y() - INNER_RADIUS / 2.5);

		// Draw skull
		long timePassed = System.currentTimeMillis() - selectionStarted;
		float animation = timePassed > 270f ? 1 : (float) Math.sin(timePassed / 200f);
		float skullScale = (20f + (float) INNER_RADIUS / 2f) * animation;

		GlStateManager.pushMatrix();
		GlStateManager.translate(screenMiddle.x(), screenMiddle.y(), 0);
		GlStateManager.scale(skullScale, skullScale, skullScale);
		GlStateManager.rotate((float) (absoluteCursor.y() - screenMiddle.y()), -1, 0, 0);
		GlStateManager.rotate((float) (absoluteCursor.x() - screenMiddle.x()), 0, 1, 0);
		GlStateManager.disableLighting();
		DrawUtils.renderSkull(player().getGameProfile());
		GlStateManager.popMatrix();
		GlStateManager.pushMatrix();

		// Draw entries
		int entryCount = currentPage.getValue().size();
		int selectedEntry = -1;

		if (relativeCursor.length() > 20) {
			double cursorAngle = Math.toDegrees(relativeCursor.angle()) + 180;
			double entrySize = 360d / entryCount;
			selectedEntry = (int) ((cursorAngle + entrySize / 2) / entrySize) % entryCount;
		}

		hoveredRunnable = null;
		for (int i = 0; i < entryCount; i++) {
			PageEntry entry = currentPage.getValue().get(i);
			boolean isHovered = i == selectedEntry;
			drawEntry(entry, screenMiddle, isHovered);
			if (isHovered) {
				hoveredRunnable = entry.onExecute;
			}
		}

		GlStateManager.disableAlpha();
		GlStateManager.disableBlend();
		GlStateManager.popMatrix();

		// draw crosshair
		DrawUtils.drawRect(absoluteCursor.x(), absoluteCursor.y() - 4, absoluteCursor.x() + 1, absoluteCursor.y() + 5, Integer.MAX_VALUE);
		DrawUtils.drawRect(absoluteCursor.x() - 4, absoluteCursor.y(), absoluteCursor.x() + 5, absoluteCursor.y() + 1, Integer.MAX_VALUE);

		// Draw page title
		double pageInfoY = screenMiddle.y() + INNER_RADIUS * 1.25;
		DrawUtils.drawCenteredString(currentPage.getKey(), screenMiddle.x(), pageInfoY);

		// Draw page position
		int currentPage = allPages.isEmpty() ? 0 : page + 1;
		pageInfoY += mc().fontRendererObj.FONT_HEIGHT * 1.5;
		DrawUtils.drawCenteredString(currentPage + "/" + allPages.size(), screenMiddle.x(), pageInfoY);

		GlStateManager.popMatrix();
	}

	private void drawEntry(PageEntry entry, Vec2d screenMiddle, boolean isHovered) {
		long timePassed = System.currentTimeMillis() - (this.selectionStarted - 1072L);
		float animation = (float) (timePassed < 1572L ? Math.sin((float) timePassed / 1000f) : 1);
		double destinationShift = 0;//3.0707963267948966;
		double animationShift = destinationShift / (double) (animation * animation);

		double angleRadians = Math.toRadians(entry.angle());

		double scale = isHovered ? HOVER_SCALE : 1;

		Minecraft.getMinecraft().getTextureManager().bindTexture(MISC_MENU_POINT);
		RenderUtil.glColor(new Color(isHovered ? 0x33FF33 : 0x3BB3FF));
		double tagSize = isHovered ? 9 * HOVER_SCALE : 9;
		DrawUtils.drawTexture(
			screenMiddle.x() + PieMenu.INNER_RADIUS * Math.cos(angleRadians) - tagSize/2d,
			screenMiddle.y() + PieMenu.INNER_RADIUS * Math.sin(angleRadians) - tagSize/2d,
			256, 256, tagSize, tagSize, Float.NaN
		);

		double paddingToTag = 9 * scale;
		drawUnitTitle(
			entry.name,
			screenMiddle.x() + (PieMenu.INNER_RADIUS + paddingToTag) * Math.cos(angleRadians),
			screenMiddle.y() + (PieMenu.INNER_RADIUS + paddingToTag) * Math.sin(angleRadians),
			isHovered, entry.quadrant()
		);

		GL11.glLineWidth(2);
		GlStateManager.enableAlpha();
		GlStateManager.enableBlend();
	}

	private void drawUnitTitle(String displayName, double x, double y, boolean hover, Quadrant quadrant) {
		int stringWidth = DrawUtils.getStringWidth(displayName);
		int fontHeight = mc().fontRendererObj.FONT_HEIGHT;

		// Setup
		x -= stringWidth * quadrant.xOffsetScale;
		y -= fontHeight * quadrant.yOffsetScale;

		double size = hover ? HOVER_SCALE : 1;

		GlStateManager.pushMatrix();
		GlStateManager.scale(size, size, size);
		x /= size;
		y /= size;

		// Text background
		double padding = 3;
		double left = x - padding;
		double top = y - padding;
		double right = x + stringWidth + padding;
		double bottom = y + fontHeight + padding;
		DrawUtils.drawRect(left, top, right, bottom, 0x64141414);
		DrawUtils.drawRectBorder(left, top, right, bottom, hover ? Integer.MAX_VALUE : Integer.MIN_VALUE, 1);

		// Text
		mc().fontRendererObj.drawString(displayName, (float) x, (float) y, 0xFFFFFF, true);

		GlStateManager.popMatrix();
	}

	@EventListener
	public void lockMouseMovementInCircle(ScaledResolutionInitEvent event) {
		if (player() == null)
			return;

		float centerX = this.lockedYaw;
		float centerY = this.lockedPitch;

		if (centerY + MAX_MOUSE_RADIUS > 90)
			centerY = 90 - (float) MAX_MOUSE_RADIUS;
		if (centerY - MAX_MOUSE_RADIUS < -90)
			centerY = (float) (-90 + MAX_MOUSE_RADIUS);

		double distanceY = centerY - player().rotationPitch;
		double distanceX = centerX - player().rotationYaw;
		double distance = Math.sqrt(distanceX * distanceX + distanceY * distanceY);

		if (!(distance > MAX_MOUSE_RADIUS))
			return;

		double fromOriginToObjectX = player().rotationYaw - centerX;
		double fromOriginToObjectY = player().rotationPitch - centerY;
		double multiplier = MAX_MOUSE_RADIUS / distance;
		player().rotationYaw = player().prevRotationYaw = (float) (centerX + fromOriginToObjectX * multiplier);
		player().rotationPitch = player().prevRotationPitch = (float) (centerY + fromOriginToObjectY * multiplier);
	}

	@EventListener
	public void onMouseInput(MouseEvent event) {
		if (event.dwheel != 0) {
			switchToPage(page + (event.dwheel > 0 ? -1 : 1));
			event.cancel();
			return;
		}

		if (!event.buttonstate)
			return;

		if (event.button > 1)
			return;

		switchToPage(page + (event.button == 0 ? -1 : 1));
		event.cancel();
	}

	private void switchToPage(int target) {
		if (allPages.isEmpty())
			return;

		page = MathHelper.clamp_int(target, 0, allPages.size() - 1);
		currentPage = allPages.get(page);
	}

	@Override
	public boolean isEnabled() {
		return open;
	}

	private record PageEntry(String name, Runnable onExecute, double angle) {

		public Quadrant quadrant() {
			return Quadrant.values()[(int) (angle / 90)];
		}

		public static List<PageEntry> convert(List<Pair<String, Runnable>> entries) {
			double anglePerEntry = 360d / entries.size();

			List<PageEntry> result = new ArrayList<>(entries.size());
			for (int i = 0; i < entries.size(); i++) {
				Pair<String, Runnable> entry = entries.get(i);
				double angle = anglePerEntry * i;
				result.add(new PageEntry(entry.getKey(), entry.getRight(), angle));
			}

			return result;
		}

	}

	private enum Quadrant {
		RIGHT(0, 0.5),
		DOWN(0.5, 0),
		LEFT(1, 0.5),
		UP(0.5, 1);

		public final double xOffsetScale;
		public final double yOffsetScale;

		Quadrant(double xOffsetScale, double yOffsetScale) {
			this.xOffsetScale = xOffsetScale;
			this.yOffsetScale = yOffsetScale;
		}
	}

}