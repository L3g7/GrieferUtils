/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.gui.integrations.griefer_info;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.l3g7.griefer_utils.core.api.BugReporter;
import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.util.io.IO;
import dev.l3g7.griefer_utils.core.events.StaticDataReceiveEvent;
import dev.l3g7.griefer_utils.core.events.network.ServerEvent.GrieferGamesJoinEvent;
import dev.l3g7.griefer_utils.core.util.ItemUtil;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.botshops.BotShop;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.botshops.GuiBotShops;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.farms.Farm;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.farms.GuiFarms;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.farms.SpawnerType;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.freestuff.FreeStuff;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.freestuff.GuiFreestuff;
import dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.freestuff.ItemFilter;
import net.minecraft.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map.Entry;

import static dev.l3g7.griefer_utils.core.util.MinecraftUtil.mc;
import static dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.botshops.BotShop.BOT_SHOPS;
import static dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.farms.Farm.FARMS;
import static dev.l3g7.griefer_utils.features.gui.integrations.griefer_info.freestuff.FreeStuff.FREE_STUFF;

public class DataHandler {

	private static StaticDataReceiveEvent staticDataReceiveEvent;

	@EventListener
	private static void onServerJoin(GrieferGamesJoinEvent event) {
		if (staticDataReceiveEvent != null) {
			// Retry
			onStaticData(staticDataReceiveEvent);
			staticDataReceiveEvent = null;
		}
	}

	@EventListener
	private static void onStaticData(StaticDataReceiveEvent event) {
		GrieferInfoItems grieferInfoItems = event.read("grieferInfoItems", GrieferInfoItems.class);

		for (Entry<String, GrieferInfoItem> itemEntry : grieferInfoItems.entrySet()) {
			ItemStack stack = ItemUtil.deserializeNow(itemEntry.getValue().stack);
			if (stack == null) {
				if (staticDataReceiveEvent != null)
					BugReporter.reportError("Could not deserialize GI item " + itemEntry.getKey() + ": " + itemEntry.getValue().stack + " returned null");
				staticDataReceiveEvent = event;
				ItemFilter.FILTER.clear();
				return;
			}

			ItemFilter itemFilter = new ItemFilter(itemEntry.getKey(), stack, itemEntry.getValue().customName);
			ItemFilter.FILTER.put(itemEntry.getKey(), itemFilter);

			int compactCategories = itemEntry.getValue().categories;
			for (int i = 0; i < ItemFilter.CATEGORIES.size(); i++)
				if ((compactCategories & 1 << i) != 0)
					ItemFilter.CATEGORIES.get(i).itemFilters.add(itemFilter);
		}

		IO.read("https://griefer.info/grieferutils/farm-meta").asJsonObject(response -> {
			for (JsonElement entry : response.getAsJsonArray("entity")) {
				JsonObject entity = entry.getAsJsonObject();
				String id = entity.get("id").getAsString();
				String name = entity.get("name").getAsString();
				SpawnerType type = SpawnerType.SPAWNER_TYPES.get(name);
				if (type != null)
					type.setId(id);
			}

			requestFarms();
		}).failLog();

		IO.read("https://griefer.info/grieferutils/freestuff-meta").asJsonArray(metaResponse -> {
			List<String> missingItems = new ArrayList<>();

			for (JsonElement jsonElement : metaResponse) {
				JsonObject item = jsonElement.getAsJsonObject();
				String id = item.get("id").getAsString();
				String name = item.get("name").getAsString();
				ItemFilter filter = ItemFilter.FILTER.get(name);
				if (filter != null)
					filter.setId(id);
				else
					missingItems.add(name + "," + id);
			}

			if (!missingItems.isEmpty())
				BugReporter.reportError("Missing FSM-Filter: " + String.join(";", missingItems));

			requestFreestuff();
		}).failLog();

		requestBotshops();
	}

	public static void requestFarms() {
		FARMS.clear();
		IO.read("https://griefer.info/grieferutils/farm?cb=0&passive=0&aktive=0&entity=0&order=0").asJsonArray(response -> {
			for (JsonElement entry : response)
				FARMS.add(Farm.fromJson(entry.getAsJsonObject()));

			if (mc().currentScreen instanceof GuiFarms)
				((GuiFarms) mc().currentScreen).onEntryData();
		}).failLog();
	}

	public static void requestFreestuff() {
		FREE_STUFF.clear();
		IO.read("https://griefer.info/grieferutils/freestuff?cb=0&item=0").asJsonArray(response -> {
			for (JsonElement entry : response)
				FREE_STUFF.add(FreeStuff.fromJson(entry.getAsJsonObject()));

			if (mc().currentScreen instanceof GuiFreestuff)
				((GuiFreestuff) mc().currentScreen).onEntryData();
		}).failLog();
	}

	public static void requestBotshops() {
		BOT_SHOPS.clear();
		IO.read("https://griefer.info/grieferutils/botshops?cb=0&ankauf=0&verkauf=0").asJsonArray(response -> {
			for (JsonElement entry : response)
				BOT_SHOPS.add(BotShop.fromJson(entry.getAsJsonObject()));

			if (mc().currentScreen instanceof GuiBotShops)
				((GuiBotShops) mc().currentScreen).onEntryData();
		}).failLog();
	}

	private static class GrieferInfoItems extends HashMap<String, GrieferInfoItem> {}

	public static class GrieferInfoItem {
		public String stack;
		public int categories;
		public boolean customName;
	}

}
