/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.api.misc;

/**
 * An immutable two-dimensional vector.
 */
public record Vec2d(double x, double y) {

	public Vec2d add(Vec2d other) {
		return new Vec2d(x + other.x, y + other.y);
	}

	public Vec2d sub(Vec2d other) {
		return new Vec2d(x - other.x, y - other.y);
	}

	public Vec2d mul(double factor) {
		return new Vec2d(x * factor, y * factor);
	}

	public double length() {
		return Math.sqrt(x * x + y * y);
	}

	public double angle() {
		return Math.atan2(y, x);
	}

}
