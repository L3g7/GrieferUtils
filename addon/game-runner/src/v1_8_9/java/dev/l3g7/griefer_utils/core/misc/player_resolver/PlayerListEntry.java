/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.misc.player_resolver;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.l3g7.griefer_utils.core.api.util.StringUtil;
import dev.l3g7.griefer_utils.core.settings.types.list.ListEntry;
import net.minecraft.util.ResourceLocation;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import static dev.l3g7.griefer_utils.core.api.misc.Constants.UNFORMATTED_PLAYER_NAME_PATTERN;

public class PlayerListEntry implements ListEntry {

	private final static Pattern UUID_PATTERN = Pattern.compile("^[\\da-f]{8}-(?:[\\da-f]{4}-){3}[\\da-f]{12}$");

	protected static final Map<String, PlayerListEntry> NAME_LOOKUP_MAP = new ConcurrentHashMap<>();
	protected static final Map<String, PlayerListEntry> UUID_LOOKUP_MAP = new ConcurrentHashMap<>();
	public static final PlayerListEntry INVALID_PLAYER = new PlayerListEntry();

	/**
	 * The uuid / xuid of the player
	 */
	protected String id;
	protected String name;

	protected ResourceLocation skin = null;

	/**
	 * True if the entry's name and id are set.
	 */
	protected boolean isValid = false;
	protected boolean isLoaded;

	public PlayerListEntry() {
		isLoaded = true;
	}

	protected PlayerListEntry(String name, String id) {
		this.name = name;
		this.id = id;
		this.isLoaded = false;
	}

	public static PlayerListEntry fromName(String name) {
		if (!UNFORMATTED_PLAYER_NAME_PATTERN.matcher(name).matches())
			return INVALID_PLAYER;

		return lookup(name, false);
	}

	public static PlayerListEntry fromUUID(String uuid) {
		uuid = StringUtil.normalizeUUID(uuid);
		if (!UUID_PATTERN.matcher(uuid).matches())
			return INVALID_PLAYER;

		return lookup(uuid, true);
	}

	private static PlayerListEntry lookup(String key, boolean isUuid) {
		Map<String, PlayerListEntry> lookupMap = isUuid ? UUID_LOOKUP_MAP : NAME_LOOKUP_MAP;
		PlayerListEntry cached = lookupMap.get(key);
		if (cached != null)
			return cached;

		PlayerListEntry entry = new PlayerListEntry(isUuid ? null : key, isUuid ? key : null);
		cached = lookupMap.putIfAbsent(key, entry);
		if (cached != null)
			return cached;

		PlayerResolver.resolve(entry);
		return entry;
	}

	public String getId() {
		return id;
	}

	@Override
	public String getName() {
		return name == null ? "§cNutzer konnte nicht geladen werden!" : name;
	}

	public boolean isJava() {
		return id == null ? !name.startsWith("!") : id.contains("-");
	}

	public ResourceLocation getSkin() {
		return skin;
	}

	public boolean isValid() {
		return isValid;
	}

	public boolean isLoaded() {
		return isLoaded;
	}

	public void copyFrom(PlayerListEntry entry) {
		this.id = entry.id;
		this.name = entry.name;
		this.skin = entry.skin;
		this.isValid = entry.isValid;
		this.isLoaded = entry.isLoaded;
	}

	@Override
	public void load(JsonElement data) {
		this.name = null;
		this.id = data.getAsString();
		this.isLoaded = false;
		PlayerResolver.resolve(this);
	}

	@Override
	public JsonElement encode() {
		return new JsonPrimitive(this.id);
	}

}
