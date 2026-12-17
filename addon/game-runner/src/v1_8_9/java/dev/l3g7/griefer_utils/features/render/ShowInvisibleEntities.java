/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.features.render;

import dev.l3g7.griefer_utils.core.api.event_bus.EventListener;
import dev.l3g7.griefer_utils.core.api.file_provider.Singleton;
import dev.l3g7.griefer_utils.core.api.misc.Named;
import dev.l3g7.griefer_utils.core.events.render.InvisibilityCheckEvent;
import dev.l3g7.griefer_utils.core.settings.types.EntitySwitchSettings;
import dev.l3g7.griefer_utils.core.settings.types.SliderSetting;
import dev.l3g7.griefer_utils.core.settings.types.SwitchSetting;
import dev.l3g7.griefer_utils.features.Feature;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Shows invisible entities.
 */
@Singleton
public class ShowInvisibleEntities extends Feature {

	private static final ShowInvisibleEntities INSTANCE = get(ShowInvisibleEntities.class);

	private final SliderSetting opacity = SliderSetting.create()
		.name("Durchsichtigkeit (%)")
		.description("Wie durchsichtig ein eigentlich unsichtbares Entity sein soll.")
		.icon("invisibility")
		.min(0).max(100)
		.defaultValue(85);

	@MainElement
	private final SwitchSetting enabled = SwitchSetting.create()
		.name("Unsichtbare Entities anzeigen")
		.description("Macht unsichtbare Entities sichtbar.")
		.icon("invisibility")
		.subSettings(opacity);

	private final EntitySwitchSettings invisibleEntities = new EntitySwitchSettings();

	@Override
	public void init() {
		invisibleEntities.init(this);
	}

	@EventListener
	public void onInvisibilityCheck(InvisibilityCheckEvent event) {
		event.invisible = !invisibleEntities.isEnabled(event.entity);
	}

	public static float getRenderModelAlpha() {
		if (!INSTANCE.isEnabled())
			return 0.15f;

		return 0.01f * (100f - INSTANCE.opacity.get());
	}

	@Mixin(RendererLivingEntity.class)
	private static class MixinRendererLivingEntity {

		@ModifyArg(method = "renderModel", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;color(FFFF)V"), index = 3)
		private float overwriteAlpha(float alpha) {
			return getRenderModelAlpha();
		}

	}

	public enum ToggleMode implements Named {
		CUSTOM(""), ALL_ON("Alle an"), ALL_OFF("Alle aus");

		private final String name;

		ToggleMode(String name) {
			this.name = name;
		}

		@Override
		public String getName() {
			return name;
		}

	}

}
