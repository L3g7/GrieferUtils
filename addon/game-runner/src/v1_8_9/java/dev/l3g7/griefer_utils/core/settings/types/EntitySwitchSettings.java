/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.settings.types;

import dev.l3g7.griefer_utils.core.api.reflection.Reflection;
import dev.l3g7.griefer_utils.core.settings.BaseSetting;
import dev.l3g7.griefer_utils.features.Feature;
import dev.l3g7.griefer_utils.features.render.ShowInvisibleEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.boss.EntityDragon;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.item.EntityFallingBlock;
import net.minecraft.entity.monster.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.player.EntityPlayer;

import java.util.*;

import static com.google.common.base.CaseFormat.LOWER_UNDERSCORE;
import static com.google.common.base.CaseFormat.UPPER_CAMEL;
import static dev.l3g7.griefer_utils.features.render.ShowInvisibleEntities.ToggleMode.*;

public class EntitySwitchSettings {

	private static final Map<Class<?>, String> CLASS_TO_STRING_MAPPING = Reflection.get(EntityList.class, "classToStringMapping");

	public final Map<Class<? extends Entity>, SwitchSetting> entities = new HashMap<>();

	private String configKey;

	private boolean togglingAll; // NOTE refactor
	private final DropDownSetting<ShowInvisibleEntities.ToggleMode> toggleAll = DropDownSetting.create(ShowInvisibleEntities.ToggleMode.class)
		.name("Alle umschalten")
		.description("Schaltet alle Entities auf einmal an oder aus.")
		.icon("loop")
		.defaultValue(ALL_OFF)
		.callback(v -> {
			if (v == CUSTOM)
				return;

			togglingAll = true;
			for (SwitchSetting setting : entities.values())
				setting.set(v == ALL_ON);
			togglingAll = false;
		});

	public void init(Feature feature) {
		this.configKey = feature.getConfigKey();
		BaseSetting<?> parent = feature.getMainElement();

		parent.subSettings(Arrays.asList(toggleAll, HeaderSetting.create())); // hotfix to prevent toggleAll from being saved
		add(EntityArmorStand.class, "Armorstand");
		add(EntityBat.class, "Fledermaus");
		add(EntityBlaze.class, "Blaze");
		add(EntityCaveSpider.class, "Höhlenspinne");
		add(EntityChicken.class, "Huhn");
		add(EntityCow.class, "Kuh");
		add(EntityCreeper.class, "Creeper");
		add(EntityDragon.class, "Enderdrache");
		add(EntityEnderman.class, "Enderman");
		add(EntityEndermite.class, "Endermite");
		entities.put(EntityFallingBlock.class, SwitchSetting.create()
			.name("Block")
			.config(configKey + ".entities.falling_block")
			.icon("brick")
			.callback(this::updateGlobalToggle));
		add(EntityGhast.class, "Ghast");
		add(EntityGiantZombie.class, "Riese");
		add(EntityGuardian.class, "Guardian");
		add(EntityHorse.class, "Pferd");
		add(EntityIronGolem.class, "Eisengolem");
		add(EntityMagmaCube.class, "Magmawürfel");
		add(EntityMooshroom.class, "Pilzkuh");
		add(EntityOcelot.class, "Ozelot");
		add(EntityPig.class, "Schwein");
		add(EntityPigZombie.class, "Schweinezombie");
		entities.put(EntityPlayer.class, SwitchSetting.create()
			.name("Spieler")
			.config(configKey + ".entities.spieler")
			.icon("steve")
			.callback(this::updateGlobalToggle));
		add(EntityRabbit.class, "Hase");
		add(EntitySheep.class, "Schaf");
		add(EntitySilverfish.class, "Silberfischchen");
		add(EntitySkeleton.class, "Skelett");
		add(EntitySlime.class, "Slime");
		add(EntitySnowman.class, "Schneegolem");
		add(EntitySpider.class, "Spinne");
		add(EntitySquid.class, "Tintenfisch");
		add(EntityVillager.class, "Dorfbewohner");
		add(EntityWitch.class, "Hexe");
		add(EntityWolf.class, "Wolf");
		add(EntityZombie.class, "Zombie");

		List<BaseSetting<?>> settings = new ArrayList<>(entities.values());
		settings.sort(Comparator.comparing(BaseSetting::name));
		parent.subSettings(settings);

		updateGlobalToggle();
	}

	private void add(Class<? extends Entity> entity, String name) {
		entities.put(entity, SwitchSetting.create()
			.name(name)
			.config(this.configKey + ".entities." + UPPER_CAMEL.to(LOWER_UNDERSCORE, name))
			.icon("mob_icons/faithless/" + CLASS_TO_STRING_MAPPING.get(entity).toLowerCase())
			.defaultValue(entity == EntityPlayer.class)
			.callback(this::updateGlobalToggle));
	}

	private void updateGlobalToggle() {
		if (togglingAll)
			return;

		boolean enabled = entities.values().iterator().next().get();
		boolean allEqual = entities.values().stream().allMatch(s -> s.get() == enabled);

		toggleAll.set(!allEqual ? CUSTOM : enabled ? ALL_ON : ALL_OFF);
	}

	public Boolean isEnabled(Entity entity) {
		Class<?> entityClass = entity.getClass();

		do {
			if (entities.containsKey(entityClass))
				return entities.get(entityClass).get();
		} while ((entityClass = entityClass.getSuperclass()) != null);

		return null;
	}

}
