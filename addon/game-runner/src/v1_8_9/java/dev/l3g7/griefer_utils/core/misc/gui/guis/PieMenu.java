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
import dev.l3g7.griefer_utils.core.api.misc.primitives.functions.Function;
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
	private boolean isAnimationEnabled;

	private float lockedYaw = 0f;
	private float lockedPitch = 0f;
	private final Curve openAnimation = Curve.withDuration(400);
	protected boolean open = false;
	private Runnable hoveredRunnable = null;

	public PieMenu() {
		EventRegisterer.register(this);
	}

	public void open(boolean animation, List<Pair<String, List<Pair<String, Runnable>>>> allPages) {
		if (open)
			return;

		isAnimationEnabled = animation;
		open = true;
		openAnimation.start();
		hoveredRunnable = null;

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

		double innerRadius = INNER_RADIUS * (2/3d + 1/3d * interpolate(openAnimation, 1));

		// Draw player name
		DrawUtils.drawCenteredString(name(), screenMiddle.x(), screenMiddle.y() - innerRadius / 2.5);

		// Draw skull
		double skullScale = interpolate(openAnimation, 20 + innerRadius / 2);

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

		boolean isOpenAnimationFinished = !isAnimationEnabled || openAnimation.percentageOfTimePassed() > 0.8;
		if (isOpenAnimationFinished && entryCount > 0 && relativeCursor.length() > 20) {
			double cursorAngle = Math.toDegrees(relativeCursor.angle()) + 180;
			double entrySize = 360d / entryCount;
			selectedEntry = (int) ((cursorAngle + entrySize / 2) / entrySize) % entryCount;
		}

		hoveredRunnable = null;
		for (int i = 0; i < entryCount; i++) {
			PageEntry entry = currentPage.getValue().get(i);
			boolean isHovered = i == selectedEntry;
			entry.selectionData().setSelected(isHovered);
			drawEntry(entry, screenMiddle, innerRadius, isHovered);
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
		double pageInfoY = screenMiddle.y() + innerRadius * 1.25;
		DrawUtils.drawCenteredString(currentPage.getKey(), screenMiddle.x(), pageInfoY);

		// Draw page position
		int currentPage = allPages.isEmpty() ? 0 : page + 1;
		pageInfoY += mc().fontRendererObj.FONT_HEIGHT * 1.5;
		DrawUtils.drawCenteredString(currentPage + "/" + allPages.size(), screenMiddle.x(), pageInfoY);

		GlStateManager.popMatrix();
	}

	private void drawEntry(PageEntry entry, Vec2d screenMiddle, double innerRadius, boolean isHovered) {
		double animationShift = Math.toRadians(45 - interpolate(openAnimation, 45));
		double angleRadians = Math.toRadians(entry.angle()) - animationShift;

		double size = 1 + interpolate(entry.selectionData().currentAnimation(), HOVER_SCALE - 1);

		Minecraft.getMinecraft().getTextureManager().bindTexture(MISC_MENU_POINT);
		RenderUtil.glColor(new Color(isHovered ? 0x33FF33 : 0x3BB3FF));
		double tagSize = 9 * size;
		DrawUtils.drawTexture(
			screenMiddle.x() + innerRadius * Math.cos(angleRadians) - tagSize/2d,
			screenMiddle.y() + innerRadius * Math.sin(angleRadians) - tagSize/2d,
			256, 256, tagSize, tagSize, Float.NaN
		);

		double paddingToTag = 12 * size;
		drawUnitTitle(
			entry,
			screenMiddle.x() + (innerRadius + paddingToTag) * Math.cos(angleRadians),
			screenMiddle.y() + (innerRadius + paddingToTag) * Math.sin(angleRadians),
			isHovered
		);

		GL11.glLineWidth(2);
		GlStateManager.enableAlpha();
		GlStateManager.enableBlend();
	}

	private void drawUnitTitle(PageEntry entry, double x, double y, boolean hover) {
		int stringWidth = DrawUtils.getStringWidth(entry.name());
		int fontHeight = mc().fontRendererObj.FONT_HEIGHT;

		// Setup
		double size = 1 + interpolate(entry.selectionData().currentAnimation(), HOVER_SCALE - 1);

		GlStateManager.pushMatrix();
		GlStateManager.scale(size, size, size);
		x /= size;
		y /= size;

		x -= stringWidth * entry.quadrant().xOffsetScale;
		y -= fontHeight * entry.quadrant().yOffsetScale;

		// Text background
		double padding = 3;
		double left = x - padding;
		double top = y - padding;
		double right = x + stringWidth + padding;
		double bottom = y + fontHeight + padding;
		DrawUtils.drawRect(left, top, right, bottom, 0x64141414);
		DrawUtils.drawRectBorder(left, top, right, bottom, hover ? Integer.MAX_VALUE : Integer.MIN_VALUE, 1);

		// Text
		mc().fontRendererObj.drawString(entry.name(), (float) x, (float) y, 0xFFFFFF, true);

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

	private double interpolate(Curve curve, double value) {
		return isAnimationEnabled ? curve.interpolate(value) : curve.getEndValue(value);
	}

	private record PageEntry(String name, Runnable onExecute, double angle, Quadrant quadrant, SelectionData selectionData) {

		public PageEntry(String name, Runnable onExecute, double angle) {
			this(name, onExecute, angle, Quadrant.values()[(int) Math.round(angle / 90) % 4], new SelectionData());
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

	private static class SelectionData {
		private final Curve selectAnimation = Curve.withDuration(250);
		private final Curve deselectAnimation = Curve.withDuration(250).reversed();
		private boolean isSelected = false;

		public void setSelected(boolean isSelected) {
			if (isSelected == this.isSelected)
				return;

			this.isSelected = isSelected;
			currentAnimation().start();
		}

		private Curve currentAnimation() {
			return isSelected ? selectAnimation : deselectAnimation;
		}

	}

	private static class Curve {

		public static Curve withDuration(long duration) {
			return new Curve(time -> {
				return Math.sin(time / 2d * Math.PI);
			}, duration);
		}

		/**
		 * Input: Percentage of time passed, 0 to 1
		 * Output: Factor, in the range of 0 to 1
		 */
		private final Function<Double, Double> interpolationFn;
		private final long duration;
		private long startTime;

		private Curve(Function<Double, Double> interpolationFn, long duration) {
			this.interpolationFn = interpolationFn;
			this.duration = duration;
		}

		public void start() {
			this.startTime = System.currentTimeMillis();
		}

		public Curve reversed() {
			return new Curve(time -> this.interpolationFn.apply(1 - time), this.duration);
		}

		public double percentageOfTimePassed() {
			long passedTime = System.currentTimeMillis() - this.startTime;
			if (passedTime > this.duration)
				return 1; // Animation finished

			return ((double) passedTime) / duration;
		}

		public double interpolate(double value) {
			return interpolationFn.apply(percentageOfTimePassed()) * value;
		}

		public double getEndValue(double value) {
			return interpolationFn.apply(1d) * value;
		}

	}

}