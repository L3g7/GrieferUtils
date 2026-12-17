/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.widgets.other;

import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.events.MessageEvent.MessageReceiveEvent;
import dev.l3g7.griefer_utils.core.events.network.ServerEvent.ServerSwitchEvent;
import dev.l3g7.griefer_utils.core.settings.types.SwitchSetting;
import dev.l3g7.griefer_utils.features.Feature.MainElement;
import dev.l3g7.griefer_utils.features.widgets.Widget.SimpleWidget;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Singleton
public class Nickname extends SimpleWidget {

	private static final Pattern NICK_PATTERN = Pattern.compile("\\[Nick] Dein neuer Name lautet nun (?<name>[^.]+)\\.");

	private String currentNickname;

	private final SwitchSetting hide = SwitchSetting.create()
		.name("Verstecken, wenn kein Nick")
		.description("Ob das Modul versteckt werden soll, wenn derzeit kein Nickname gesetzt ist.")
		.icon("glass_pane");

	@MainElement
	private final SwitchSetting enabled = SwitchSetting.create()
		.name("Nick")
		.description("Zeigt dir deinen derzeitigen Nicknamen.")
		.icon("name_tag_yellow")
		.subSettings(hide);

	@Override
	public String getValue() {
		return currentNickname == null ? "§7Nicht genickt" : currentNickname;
	}

	@Override
	public boolean isVisibleInGame() {
		return !hide.get() || currentNickname != null;
	}

	@EventListener(triggerWhenDisabled = true)
	private void onMessageReceive(MessageReceiveEvent event) {
		String unformatted = event.message.getUnformattedText();
		if (unformatted.equals("[Nick] Dein Name wurde zurückgesetzt.")) {
			this.currentNickname = null;
			return;
		}

		Matcher matcher = NICK_PATTERN.matcher(unformatted);
		if (matcher.matches())
			this.currentNickname = matcher.group("name");
	}

	@EventListener(triggerWhenDisabled = true)
	private void onServerSwitch(ServerSwitchEvent event) {
		this.currentNickname = null;
	}

}
