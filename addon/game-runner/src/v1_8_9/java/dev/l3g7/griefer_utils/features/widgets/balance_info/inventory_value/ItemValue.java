/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.widgets.balance_info.inventory_value;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.l3g7.griefer_utils.core.settings.BaseSetting;
import dev.l3g7.griefer_utils.core.settings.types.NumberSetting;
import dev.l3g7.griefer_utils.core.settings.types.list.ListEntry;
import dev.l3g7.griefer_utils.core.util.ItemUtil;
import dev.l3g7.griefer_utils.core.util.ItemUtil.ItemReference;
import dev.l3g7.griefer_utils.features.chat.outgoing.Calculator;
import net.minecraft.item.ItemStack;

import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.l3g7.griefer_utils.core.api.misc.Constants.DECIMAL_FORMAT_98;

public class ItemValue implements ListEntry {

	/**
	 * A pattern matching all obfuscated parts of a formatted text to prevent their detection.
	 */
	private static final Pattern OBFUSCATED_TEXT_PATTERN = Pattern.compile("§k.+?(?:§[^lonmk]|$)");
	private static final Pattern VALUE_PATTERN = Pattern.compile("\\b([\\d,.k]+)\\b");

	private transient ItemReference stack;

	protected final NumberSetting value = NumberSetting.create()
		.name("Wert")
		.icon("coin");

	ItemValue() {}

	ItemValue(ItemStack stack) {
		this.stack = ItemReference.of(stack.copy());
		this.stack.normalize(item -> item.stackSize = 1);
	}

	public boolean appliesTo(ItemStack stack) {
		if (stack == null)
			return false;

		ItemStack is = stack.copy();
		is.stackSize = 1;

		String nbt = ItemUtil.serialize(is);
		return nbt.equals(this.stack.serialize()); // NOTE: better comparison
	}

	public static long autoDetect(ItemStack stack) {
		List<String> lore = ItemUtil.getLore(stack);
		if (lore.size() < 3)
			return 0;

		if (!lore.get(lore.size() - 1).startsWith("§7Signiert von"))
			return 0;

		long detectedValue = 0;
		for (String string : new String[]{lore.get(lore.size() - 2), lore.get(lore.size() - 3), stack.getDisplayName()}) {
			for (String part : OBFUSCATED_TEXT_PATTERN.split(string)) {
				part = part.replaceAll("§.", "").trim();
				if (part.isEmpty())
					continue;

				part = part.toLowerCase()
					.replaceAll("(?<=\\d)\\.(\\d{3})", "$1")
					.replaceAll(" ?mio", "m")
					.replace("m", "kk");

				Matcher matcher = VALUE_PATTERN.matcher(part);
				while (matcher.find()) {
					String result = matcher.group(1);

					try {
						double value = Calculator.calculate(result, false);
						if (Double.isNaN(value) || value > 1_000_000_000 || value < 0)
							continue;

						detectedValue = Math.max((long) value, detectedValue);
					} catch (NumberFormatException ignored) {}
				}
			}
		}

		return detectedValue;
	}

	@Override
	public List<BaseSetting<?>> toSettings() {
		return Collections.singletonList(value);
	}

	@Override
	public void load(JsonElement element) {
		JsonObject data = element.getAsJsonObject();
		this.stack = ItemUtil.deserialize(data.get("nbt").getAsString());
		this.value.set(data.get("value").getAsInt());
	}

	@Override
	public JsonElement encode() {
		JsonObject data = new JsonObject();
		data.addProperty("nbt", this.stack.serialize());
		data.addProperty("value", value.get());
		return data;
	}

	@Override
	public String getName() {
		return stack.load().getDisplayName();
	}

	@Override
	public ItemStack itemIcon() {
		return stack.load();
	}

	@Override
	public String subtext() {
		return DECIMAL_FORMAT_98.format(value.get()) + "$";
	}

}
