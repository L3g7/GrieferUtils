/*
 * This file is part of GrieferUtils (https://github.com/L3g7/GrieferUtils).
 * Copyright (c) L3g7.
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 */

package dev.l3g7.griefer_utils.core.util;

import dev.l3g7.griefer_utils.core.api.util.Util;
import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.*;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.function.Consumer;

import static net.minecraft.init.Blocks.*;
import static net.minecraftforge.common.util.Constants.NBT.TAG_LIST;

/**
 * A utility class for item processing.
 */
public class ItemUtil {

	private static final ItemStack FALLBACK = createItem(barrier, 0, "§4Fehler");
	public static ItemStack MISSING_TEXTURE = new ItemStack(Blocks.stone, 1, 10000);

	public static final List<ItemStack> ALL_ITEMS = Util.tryFatal(() -> {
		ArrayList<ItemStack> items = new ArrayList<>();
		for (Item item : Item.itemRegistry) {
			if (item == null
				|| item == Item.getItemFromBlock(Blocks.farmland) // Has no model
				|| item == Item.getItemFromBlock(Blocks.lit_furnace)) // Has no model
				continue;

			item.getSubItems(item, CreativeTabs.tabAllSearch, items);
		}

		items.add(new ItemStack(Items.potionitem));
		items.sort(Comparator.comparing(ItemStack::getDisplayName));
		return items;
	});

	public static final List<ItemStack> CB_ITEMS = Util.tryFatal(() -> {
		ArrayList<ItemStack> citybuilds = new ArrayList<>();
		citybuilds.add(createItem(Items.nether_star, 0, "Egal"));

		Block[] blocks = new Block[]{diamond_block, emerald_block, gold_block, redstone_block, lapis_block, coal_block,
			emerald_ore, redstone_ore, diamond_ore, gold_ore, iron_ore, coal_ore, lapis_ore, bedrock, gravel, obsidian,
			barrier, iron_block, barrier, prismarine, mossy_cobblestone, brick_block};

		for (int i = 0; i < blocks.length; i++)
			citybuilds.add(createItem(blocks[i], 0, "CB" + (i + 1)));

		citybuilds.set(17, createItem(stone, 6, "CB17"));
		citybuilds.set(19, createItem(prismarine, 2, "CB19"));
		citybuilds.add(createItem(sapling, 5, "Nature"));
		citybuilds.add(createItem(sapling, 3, "Extreme"));
		citybuilds.add(createItem(netherrack, 0, "CBE"));
		citybuilds.add(createItem(Items.water_bucket, 0, "Wasser"));
		citybuilds.add(createItem(Items.lava_bucket, 0, "Lava"));
		citybuilds.add(createItem(beacon, 0, "Event"));
		return citybuilds;
	});

	// Item creation

	public static ItemStack createItem(Item item, int variant, String name) {return createItem(new ItemStack(item, 1, variant), false, name);}

	public static ItemStack createItem(Item item, int variant, boolean enchanted) {return createItem(new ItemStack(item, 1, variant), enchanted, null);}

	public static ItemStack createItem(Block block, int variant, boolean enchanted) {return createItem(new ItemStack(block, 1, variant), enchanted, null);}

	public static ItemStack createItem(Block block, int variant, String name) {return createItem(new ItemStack(block, 1, variant), false, name);}

	public static ItemStack createItem(ItemStack stack, boolean enchanted, String name) {
		if (enchanted) {
			stack.setTagCompound(new NBTTagCompound());
			stack.getTagCompound().setTag("ench", new NBTTagList());
		}

		if (name != null)
			stack.setStackDisplayName(name);

		return stack;
	}

	// Lore

	private static NBTTagList getLoreNBT(ItemStack itemStack) {
		if (itemStack == null)
			return null;

		NBTTagCompound tag = itemStack.getTagCompound();
		if (tag == null || !tag.hasKey("display", 10))
			return null;

		NBTTagCompound nbt = tag.getCompoundTag("display");
		if (nbt.getTagId("Lore") != 9)
			return null;

		return nbt.getTagList("Lore", 8);
	}

	public static @NotNull List<String> getLore(ItemStack itemStack) {
		List<String> lore = new ArrayList<>();

		NBTTagList tagList = getLoreNBT(itemStack);
		if (tagList == null || tagList.tagCount() < 1)
			return lore;

		for (int i = 0; i < tagList.tagCount(); i++)
			lore.add(tagList.getStringTagAt(i));

		return lore;
	}

	public static @NotNull String getLoreAtIndex(ItemStack itemStack, int index) {
		NBTTagList tagList = getLoreNBT(itemStack);
		return tagList != null && tagList.tagCount() > index ? tagList.getStringTagAt(index) : "";
	}

	public static @NotNull String getLastLore(ItemStack itemStack) {
		NBTTagList tagList = getLoreNBT(itemStack);
		return tagList != null && tagList.tagCount() > 0 ? tagList.getStringTagAt(tagList.tagCount() - 1) : "";
	}

	public static ItemStack setLore(ItemStack itemStack, String... lore) {
		return setLore(itemStack, Arrays.asList(lore));
	}

	public static ItemStack setLore(ItemStack itemStack, List<String> lore) {
		NBTTagCompound tag = itemStack.getTagCompound();
		if (tag == null)
			tag = new NBTTagCompound();

		NBTTagCompound display = tag.getCompoundTag("display");
		NBTTagList loreTag = new NBTTagList();

		for (String s : lore)
			loreTag.appendTag(new NBTTagString(s));

		display.setTag("Lore", loreTag);
		tag.setTag("display", display);
		itemStack.setTagCompound(tag);
		return itemStack;
	}

	// Metadata

	public static boolean canBeRepaired(ItemStack itemStack) {
		// The repair cost of the item (Source: ContainerRepair#updateRepairOutput()).
		// If the item is only damaged 1/4, you can repair it with a single material of the same type (i.e. a diamond), thus costing only 1 level
		// more than the repair value. Otherwise, it can be repaired with another item of the same type (i.e. a diamond sword), costing 2 levels more.
		int xpCost = itemStack.getRepairCost() + (itemStack.getItemDamage() >= itemStack.getMaxDamage() / 4 ? 1 : 2);

		return xpCost < 40;
	}

	public static int getCompressionLevel(ItemStack itemStack) {
		NBTTagCompound tag = itemStack.getTagCompound();
		if (tag == null || !tag.hasKey("stackSize"))
			return 0;

		int stackSize = tag.getInteger("stackSize");
		return (int) Math.round(Math.log(stackSize) / Math.log(9));
	}

	public static int getDecompressedAmount(ItemStack itemStack) {
		NBTTagCompound tag = itemStack.getTagCompound();
		if (tag == null || !tag.hasKey("stackSize"))
			return itemStack.stackSize;

		NBTBase base = tag.getCompoundTag("display").getTagList("Lore", 8).get(0);
		if (base instanceof NBTTagEnd) // Item didn't have lore
			return itemStack.stackSize;

		String amount = ((NBTTagString) base).getString();
		return amount.startsWith("§7Anzahl: §e")
			? Integer.parseInt(amount.substring(12).replace(".", "")) * itemStack.stackSize
			: itemStack.stackSize;
	}

	// Enchantments

	public record ItemEnchantment(int id, int level) {}

	public static void setEnchantments(ItemStack itemStack, ItemEnchantment... enchantments) {
		NBTTagCompound tag = itemStack.getTagCompound();
		if (tag == null) {
			tag = new NBTTagCompound();
		}

		NBTTagList ench = tag.getTagList("ench", TAG_LIST);
		if (ench == null) ench = new NBTTagList();

		for (ItemEnchantment e : enchantments) {
			NBTTagCompound compound = new NBTTagCompound();
			compound.setInteger("id", e.id());
			compound.setInteger("lvl", e.level());
			ench.appendTag(compound);
		}

		tag.setTag("ench", ench);
		itemStack.setTagCompound(tag);
	}

	// De/Serialization

	public static @NotNull ItemReference deserialize(String nbt) {
		try {
			return new ItemReference(JsonToNBT.getTagFromJson(nbt), null);
		} catch (NBTException e) {
			e.printStackTrace();
			return ItemReference.of(FALLBACK);
		}
	}

	public static @NotNull ItemStack deserializeNow(String nbt) {
		try {
			var stack = ItemStack.loadItemStackFromNBT(JsonToNBT.getTagFromJson(nbt));
			return stack == null ? FALLBACK : stack;
		} catch (NBTException e) {
			e.printStackTrace();
			return FALLBACK;
		}
	}

	public static String serialize(ItemStack stack) {
		return stack.writeToNBT(new NBTTagCompound()).toString();
	}

	/**
	 * Concurrency-safe ItemStack copy hack.
	 */
	public static NBTTagCompound safeCopy(NBTTagCompound tag) {
		NBTTagCompound newCompound = null;

		long start = System.currentTimeMillis();

		do {
			try {
				newCompound = (NBTTagCompound) tag.copy();
			} catch (ConcurrentModificationException ignored) {
			} catch (NullPointerException e) {
				// Entry can be null while another thread modifies the item, should never be null when modification is done
				if (System.currentTimeMillis() - start >= 1000)
					throw new RuntimeException("NPE while safe copying " + tag);
			}
		} while (newCompound == null);

		return newCompound;
	}

	/**
	 * ItemStack with deferred deserialization and lossless recoding of unknown items.
	 */
	public static class ItemReference {
		private Consumer<ItemStack> normalize = null;
		private NBTTagCompound nbt;
		private ItemStack item;

		private ItemReference(NBTTagCompound nbt, ItemStack item) {
			this.nbt = nbt;
			this.item = item;
		}

		public static ItemReference of(ItemStack item) {
			return new ItemReference(null, item);
		}

		public void normalize(Consumer<ItemStack> normalize) {
			if (this.normalize == null) {
				this.normalize = normalize;
				return;
			}

			var ogNormalize = this.normalize;
			this.normalize = v -> {
				ogNormalize.accept(v);
				normalize.accept(v);
			};
		}

		public ItemStack load() {
			if (item == null) {
				item = ItemStack.loadItemStackFromNBT(nbt);
				if (item == null)
					return FALLBACK;
			}

			if (normalize != null)
				normalize.accept(item);

			return item;
		}

		public String serialize() {
			if (nbt == null)
				nbt = load().writeToNBT(new NBTTagCompound());

			return nbt.toString();
		}
	}

}
