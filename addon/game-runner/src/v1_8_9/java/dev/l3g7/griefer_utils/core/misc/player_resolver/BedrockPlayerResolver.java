/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.misc.player_resolver;

import com.google.gson.JsonObject;
import dev.l3g7.griefer_utils.core.api.util.io.HttpGetOperation;
import dev.l3g7.griefer_utils.core.api.util.io.IO;
import dev.l3g7.griefer_utils.core.misc.player_resolver.xbox.XboxProfile;
import dev.l3g7.griefer_utils.core.misc.player_resolver.xbox.XboxProfileResolver;

import static dev.l3g7.griefer_utils.core.misc.player_resolver.PlayerResolver.Result.FOUND;

/**
 * Resolution strategy:
 * 1. Resolve using mc-api.io
 * 2. If this fails, resolve using playerdb.co and GeyserMC
 * 3. If this fails, resolve using official XBOX API and GeyserMC
 */
class BedrockPlayerResolver extends PlayerResolver {

	protected static Result load(PlayerListEntry entry) {
		return Result.get(() -> {
			tryLoadFromMcAPI(entry);
			tryLoadFromPlayerDB(entry);
			return loadFromXbox(entry);
		});
	}

	private static void tryLoadFromMcAPI(PlayerListEntry entry) {
		Result.tryLoad(() -> {
			HttpGetOperation op = entry.id == null
				? IO.read("https://mc-api.io/profile/" + entry.name.substring(1) + "/BEDROCK")
				: IO.read("https://mc-api.io/profile/" + entry.id);

			checkHttpCode(op);

			JsonObject profile = op.asJsonObject();
			entry.name = "!" + profile.get("name").getAsString();
			entry.id = profile.get("xuid").getAsString();

			String url = profile.getAsJsonObject("decodedTexture").getAsJsonObject("textures").getAsJsonObject("SKIN").get("url").getAsString();
			loadSkin(entry, url);
		});
	}

	/**
	 * PlayerDB for name and XUID, GeyserMC for skin.
	 */
	private static void tryLoadFromPlayerDB(PlayerListEntry entry) {
		Result.tryLoad(() -> {
			JsonObject data = IO.read("https://playerdb.co/api/player/xbox/" + getNameOrUUID(entry))
				.asJsonObject();

			if (data.get("code").getAsString().equals("xbox.not_found"))
				throw ERR_NOT_FOUND;

			if (!data.get("code").getAsString().equals("player.found"))
				throw ERR_INVALID;

			JsonObject profile = data.getAsJsonObject("data").getAsJsonObject("player");

			entry.id = profile.get("id").getAsString();
			entry.name = "!" + profile.get("username").getAsString().replace(' ', '+');

			JsonObject skin = IO.read("https://api.geysermc.org/v2/skin/" + entry.id).asJsonObject();
			if (skin.has("texture_id")) {
				String textureId = skin.get("texture_id").getAsString();
				loadSkin(entry, "https://textures.minecraft.net/texture/" + textureId);
			}
		});
	}

	/**
	 * XBOX API for name and XUID, GeyserMC for skin.
	 */
	private static Result loadFromXbox(PlayerListEntry entry) {
		return Result.get(() -> {
			if (!XboxProfileResolver.isAvailable())
				throw ERR_INVALID;

			XboxProfile profile = entry.id == null
				? XboxProfileResolver.getProfileByGamerTag(entry.name.substring(1))
				: XboxProfileResolver.getProfileByXUID(entry.id);

			if (profile == null)
				throw ERR_NOT_FOUND;

			entry.id = profile.id;
			entry.name = "!" + profile.displayName.replace(' ', '+');

			JsonObject skin = IO.read("https://api.geysermc.org/v2/skin/" + entry.id).asJsonObject();
			if (skin.has("texture_id")) {
				String textureId = skin.get("texture_id").getAsString();
				loadSkin(entry, "https://textures.minecraft.net/texture/" + textureId);
			}

			return FOUND;
		});
	}

}
