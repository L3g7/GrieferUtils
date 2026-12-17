/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.world;

import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.events.network.PacketEvent;
import dev.l3g7.griefer_utils.core.settings.types.EntitySwitchSettings;
import dev.l3g7.griefer_utils.core.settings.types.SwitchSetting;
import dev.l3g7.griefer_utils.features.Feature;
import net.minecraft.entity.Entity;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.world.World;

import static dev.l3g7.griefer_utils.core.util.MinecraftUtil.world;
import static net.minecraft.network.play.client.C02PacketUseEntity.Action.ATTACK;

@Singleton
public class PreventEntityAttack extends Feature {

	@MainElement
	private final SwitchSetting enabled = SwitchSetting.create()
		.name("Angreifen von Entities verhindern")
		.description("Verhindert Linksklicks auf eingestellte Entities")
		.icon("mob_icons/faithless/villager_1.21")
		.since("2.5-BETA-1");

	private final EntitySwitchSettings entitySettings = new EntitySwitchSettings();

	@Override
	public void init() {
		entitySettings.init(this);
	}

	@EventListener
	private void onPacketSend(PacketEvent.PacketSendEvent<C02PacketUseEntity> event) {
		if (event.packet.getAction() != ATTACK)
			return;

		World world = world();
		if (world == null)
			return;

		Entity entity = event.packet.getEntityFromWorld(world);
		if (entity == null)
			return;

		if (Boolean.TRUE.equals(entitySettings.isEnabled(entity)))
			event.cancel();
	}

}
