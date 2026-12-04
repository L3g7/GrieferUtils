/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.chat.outgoing;

import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.events.MessageEvent.MessageReceiveEvent;
import dev.l3g7.griefer_utils.core.events.TickEvent.ClientTickEvent;
import dev.l3g7.griefer_utils.core.events.network.ServerEvent.ServerQuitEvent;
import dev.l3g7.griefer_utils.core.events.network.ServerEvent.ServerSwitchEvent;
import dev.l3g7.griefer_utils.core.misc.ActionBar;
import dev.l3g7.griefer_utils.core.misc.NameCache;
import dev.l3g7.griefer_utils.core.settings.types.SwitchSetting;
import dev.l3g7.griefer_utils.core.util.MinecraftUtil;
import dev.l3g7.griefer_utils.features.Feature;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static dev.l3g7.griefer_utils.core.api.misc.Constants.GLOBAL_RECEIVE_PATTERN;
import static dev.l3g7.griefer_utils.core.api.misc.Constants.PLOTCHAT_RECEIVE_PATTERN;
import static dev.l3g7.griefer_utils.core.util.MinecraftUtil.player;

@Singleton
public class SlowChatCooldown extends Feature {

	private long timeoutEnd = -1;
	private boolean isSlowChatEnabled = false;

	@MainElement
	private final SwitchSetting enabled = SwitchSetting.create()
		.name("SlowChat-Cooldown")
		.description("Zeigt dir den 10s-Cooldown nach dem Schreiben einer Nachricht bei aktiviertem SlowChat in der Actionbar an.")
		.icon("hourglass")
		.callback(enabled -> {
			if (!enabled)
				ActionBar.set(null);
		});

	@Override
	public void init() {
		getCategory().callback(enabled -> {
			if (!enabled)
				ActionBar.set(null);
		});
	}

	@EventListener(triggerWhenDisabled = true)
	public void onMessage(MessageReceiveEvent event) {
		String msg = event.message.getFormattedText();

		if (msg.equals("§r§8[§r§6GrieferGames§r§8] §r§eDu kannst nur jede 10 Sekunden schreiben.§r")) {
			isSlowChatEnabled = true;
		} else if (msg.startsWith("§r§8[§r§6Chat§r§8] §r§e§lDer Chat wurde von §r")) {
			isSlowChatEnabled = msg.endsWith("§r§e§l verlangsamt.§r");
			ActionBar.set(null);
		} else if (msg.equals("§r§cPlease do not repeat the same (or similar) message.§r")) {
			timeoutEnd = System.currentTimeMillis() + 10_000;
		} else {
			for (Pattern p : new Pattern[]{GLOBAL_RECEIVE_PATTERN, PLOTCHAT_RECEIVE_PATTERN}) {
				Matcher matcher = p.matcher(msg);
				if (!matcher.matches())
					continue;

				String name = NameCache.ensureRealName(matcher.group("name").replaceAll("§.", ""));
				if (MinecraftUtil.name().equals(name))
					timeoutEnd = System.currentTimeMillis() + 10_000;
			}
		}
	}

	@EventListener(triggerWhenDisabled = true)
	public void onServerSwitch(ServerSwitchEvent event) {
		timeoutEnd = -1;
		isSlowChatEnabled = false;
		ActionBar.set(null);
	}

	@EventListener(triggerWhenDisabled = true)
	public void onServerQuit(ServerQuitEvent event) {
		timeoutEnd = -1;
		isSlowChatEnabled = false;
		ActionBar.set(null);
	}

	@EventListener
	public void onTick(ClientTickEvent event) {
		if (player() == null || !isSlowChatEnabled)
			return;

		if (timeoutEnd < 0)
			return;

		long diff = timeoutEnd - System.currentTimeMillis();
		if (diff < 0) {
			timeoutEnd = -1;
			ActionBar.set(null);
			return;
		}

		float remainingTime = (int) Math.ceil(diff / 100f) / 10f;
		ActionBar.set("§6SlowChat-Cooldown: §e " + remainingTime + "s");
	}

}
