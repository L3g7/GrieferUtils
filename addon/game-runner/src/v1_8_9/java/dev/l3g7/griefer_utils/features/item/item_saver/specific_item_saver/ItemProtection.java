/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.item.item_saver.specific_item_saver;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.l3g7.griefer_utils.core.settings.BaseSetting;
import dev.l3g7.griefer_utils.core.settings.types.StringSetting;
import dev.l3g7.griefer_utils.core.settings.types.SwitchSetting;
import dev.l3g7.griefer_utils.core.settings.types.list.ListEntry;
import dev.l3g7.griefer_utils.core.util.ItemUtil;
import dev.l3g7.griefer_utils.core.util.ItemUtil.ItemReference;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import java.util.Arrays;
import java.util.List;

public class ItemProtection implements ListEntry {

	private static final String[] IGNORED_TAGS = new String[] {
		"display",
		"RepairCost",
		"talisman-id"
	};

	protected static final ItemProtection UNPROTECTED = new ItemProtection();

	private transient ItemReference stack;

	private final StringSetting name = StringSetting.create()
		.name("Anzeigename")
		.description("Der Anzeigename des Eintrags. Hat keinen Einfluss auf die geschützten Items.")
		.icon("name_tag");

	private final SwitchSetting denyDrop = SwitchSetting.create()
		.name("Droppen unterbinden")
		.description("Ob das Droppen dieses Items unterbunden werden soll.")
		.icon("hopper");

	private final SwitchSetting denyItemPickup = SwitchSetting.create()
		.name("Droppen unterbinden (extrem)")
		.description("Ob das Aufnehmen dieses Items in den Maus-Cursor unterbunden werden soll.")
		.icon("shield_with_sword");

	private final SwitchSetting denyLeftClick = SwitchSetting.create()
		.name("Linksklicks unterbinden")
		.description("Ob Linksklicks mit diesem Item unterbunden werden soll.")
		.icon("weakness");

	private final SwitchSetting denyRightClick = SwitchSetting.create()
		.name("Rechtsklicks unterbinden")
		.description("Ob Rechtsklicks mit diesem Item unterbunden werden soll.")
		.icon("creeper_spawn_egg");

	{
		// if itemPickup is denied, drop must also be denied
		denyItemPickup.callback(v -> {if (v) denyDrop.set(true);});
		denyDrop.callback(v -> {if (!v) denyItemPickup.set(false);});
	}

	public ItemProtection() {}

	public ItemProtection(ItemStack stack) {
		loadFromStack(ItemReference.of(stack.copy()));
	}

	public boolean isProtected() {
		return this != UNPROTECTED;
	}

	public boolean deniesDrop() {
		return denyDrop.get();
	}

	public boolean deniesItemPickup() {
		return denyItemPickup.get();
	}

	public boolean deniesLeftClick() {
		return denyLeftClick.get();
	}

	public boolean deniesRightClick() {
		return denyRightClick.get();
	}

	public boolean appliesTo(ItemStack stack) {
		if (stack == null)
			return false;

		// Compare item
		var self = this.stack.load();
		if (self.getItem() != stack.getItem())
			return false;

		// Compare metadata
		if (!stack.isItemStackDamageable() && self.getMetadata() != stack.getMetadata())
			return false;

		// Compare NBT tags
		NBTTagCompound stackNBT = stack.getTagCompound();
		NBTTagCompound settingNBT = self.getTagCompound();

		if (stackNBT == null)
			return settingNBT == null;

		NBTTagCompound cleanedStackNBT = ItemUtil.safeCopy(stackNBT);
		for (String ignoredTag : IGNORED_TAGS)
			cleanedStackNBT.removeTag(ignoredTag);

		return cleanedStackNBT.equals(settingNBT);
	}

	@Override
	public List<BaseSetting<?>> toSettings() {
		return Arrays.asList(name, denyDrop, denyItemPickup, denyLeftClick, denyRightClick);
	}

	private void loadFromStack(ItemReference stack) {
		this.stack = stack;
		stack.normalize(item -> {
			if (item.isItemStackDamageable())
				item.setItemDamage(0);

			if (item.hasTagCompound())
				for (String ignoredTag : IGNORED_TAGS)
					item.getTagCompound().removeTag(ignoredTag);

			item.stackSize = 1;

			name.defaultValue(item.getDisplayName());

			// Deny left click if item is a tool, otherwise deny right click by default
			denyLeftClick.defaultValue(item.isItemStackDamageable());
			denyRightClick.defaultValue(!item.isItemStackDamageable());
		});
	}

	@Override
	public void load(JsonElement element) {
		JsonObject data = element.getAsJsonObject();

		loadFromStack(ItemUtil.deserialize(data.get("nbt").getAsString()));
		this.name.set(data.get("name").getAsString());

		this.denyDrop.set(data.get("deny_drop").getAsBoolean());
		this.denyItemPickup.set(data.get("deny_item_pickup").getAsBoolean());
		this.denyLeftClick.set(data.get("deny_left_click").getAsBoolean());
		this.denyRightClick.set(data.get("deny_right_click").getAsBoolean());
	}

	@Override
	public JsonElement encode() {
		JsonObject entry = new JsonObject();

		entry.addProperty("nbt", this.stack.serialize());
		entry.addProperty("name", this.name.get());

		entry.addProperty("deny_drop", this.denyDrop.get());
		entry.addProperty("deny_item_pickup", this.denyItemPickup.get());
		entry.addProperty("deny_left_click", this.denyLeftClick.get());
		entry.addProperty("deny_right_click", this.denyRightClick.get());

		return entry;
	}

	@Override
	public String getName() {
		return this.name.get();
	}

	@Override
	public ItemStack itemIcon() {
		return this.stack.load();
	}

}
