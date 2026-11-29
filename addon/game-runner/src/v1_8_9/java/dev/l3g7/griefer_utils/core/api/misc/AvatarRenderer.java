/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc;

import java.awt.image.BufferedImage;

public class AvatarRenderer {

	public static BufferedImage renderAvatar(BufferedImage skin) {
		return renderAvatar(skin, 180);
	}

	public static BufferedImage renderAvatar(BufferedImage skin, int targetSize) {
		BufferedImage avatar = new BufferedImage(90, 90, BufferedImage.TYPE_INT_ARGB);
		blit(skin, avatar, 56, 8, 8, 8, 0, 0, 90, 90); // bottom layer
		blit(skin, avatar, 8, 8, 8, 8, 5, 5, 80, 80);  // main layer

		BufferedImage topLayer = new BufferedImage(90, 90, BufferedImage.TYPE_INT_ARGB);
		blit(skin, topLayer, 40, 8, 8, 8, 0, 0, 90, 90);
		composite(topLayer, avatar);

		return nearestNeighborResize(avatar, targetSize, targetSize);
	}

	/**
	 * Copies a section of src to dst, scaling it and replacing the destination pixels.
	 */
	private static void blit(BufferedImage src, BufferedImage dst,
	                         int srcX, int srcY, int srcW, int srcH,
	                         int dstX, int dstY, int dstW, int dstH) {
		BufferedImage section = src.getSubimage(srcX, srcY, srcW, srcH);
		BufferedImage scaled = nearestNeighborResize(section, dstW, dstH);

		int[] pixels = scaled.getRGB(0, 0, dstW, dstH, null, 0, dstW);
		dst.setRGB(dstX, dstY, dstW, dstH, pixels, 0, dstW);
	}

	private static BufferedImage nearestNeighborResize(BufferedImage src, int width, int height) {
		BufferedImage dst = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

		double xRatio = (double) src.getWidth() / width;
		double yRatio = (double) src.getHeight() / height;

		for (int y = 0; y < height; y++) {
			int srcY = (int) (y * yRatio);
			for (int x = 0; x < width; x++) {
				int srcX = (int) (x * xRatio);
				dst.setRGB(x, y, src.getRGB(srcX, srcY));
			}
		}
		return dst;
	}

	/**
	 * Draws src on top of dst, respecting alpha.
	 */
	private static void composite(BufferedImage src, BufferedImage dst) {
		for (int y = 0; y < src.getHeight(); y++) {
			for (int x = 0; x < src.getWidth(); x++) {
				int s = src.getRGB(x, y);
				int a = s >>> 24;

				if (a == 255) {
					// just paste color
					dst.setRGB(x, y, s);
				} else if (a != 0) {
					// blend colors
					int d = dst.getRGB(x, y);
					int r = blend((d >> 16) & 0xFF, (s >> 16) & 0xFF, a);
					int g = blend((d >> 8) & 0xFF, (s >> 8) & 0xFF, a);
					int b = blend(d & 0xFF, s & 0xFF, a);
					dst.setRGB(x, y, 0xFF000000 | (r << 16) | (g << 8) | b);
				}
			}
		}
	}

	private static int blend(int dst, int src, int alpha) {
		return (dst * (255 - alpha) + src * alpha) / 255;
	}

}
