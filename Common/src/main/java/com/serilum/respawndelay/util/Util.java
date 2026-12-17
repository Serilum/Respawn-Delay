package com.serilum.respawndelay.util;

import com.natamus.collective.functions.MessageFunctions;
import com.natamus.collective.functions.PlayerFunctions;
import com.serilum.respawndelay.config.ConfigHandler;
import com.serilum.respawndelay.data.KeptGear;
import com.serilum.respawndelay.events.RespawningEvent;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Date;
import java.util.Set;
import java.util.UUID;

public class Util {
	public static void respawnPlayer(Level level, ServerPlayer serverPlayer) {
		UUID uuid = serverPlayer.getUUID();
		ServerLevel spectatingLevel = serverPlayer.serverLevel();
		Vec3 spectatingPosition = serverPlayer.position();
		float spectatingYRot = serverPlayer.getYRot();
		float spectatingXRot = serverPlayer.getXRot();

		if (!PlayerFunctions.respawnPlayer(level, serverPlayer)) {
			return;
		}

		RespawningEvent.deathTimes.remove(uuid);

		ServerPlayer respawnedPlayer = level.getServer().getPlayerList().getPlayer(uuid);
		if (respawnedPlayer == null) {
			return;
		}

		respawnedPlayer.setGameMode(GameType.SURVIVAL);
		if (!ConfigHandler.respawnAtWorldSpawn) {
			respawnedPlayer.teleportTo(spectatingLevel, spectatingPosition.x(), spectatingPosition.y(), spectatingPosition.z(), Set.of(), spectatingYRot, spectatingXRot);
		}

		MessageFunctions.sendMessage(respawnedPlayer, ConfigHandler.onRespawnMessage, ChatFormatting.DARK_GREEN);
	}

	public static void respawnAsSpectator(ServerPlayer deadPlayer, KeptGear keptGear) {
		if (deadPlayer.hasDisconnected()) {
			return;
		}

		if (!deadPlayer.isDeadOrDying()) {
			giveGearBack(deadPlayer, keptGear);
			return;
		}

		UUID uuid = deadPlayer.getUUID();
		ServerLevel deathLevel = deadPlayer.serverLevel();
		Vec3 spectatingPosition = getSpectatingPosition(deadPlayer);
		float deathYRot = deadPlayer.getYRot();
		float deathXRot = deadPlayer.getXRot();

		ResourceKey<Level> respawnDimension = deadPlayer.getRespawnDimension();
		BlockPos respawnPosition = deadPlayer.getRespawnPosition();
		float respawnAngle = deadPlayer.getRespawnAngle();
		boolean respawnForced = deadPlayer.isRespawnForced();
		deadPlayer.setRespawnPosition(Level.OVERWORLD, null, 0.0F, false, false);

		if (!PlayerFunctions.respawnPlayer(deathLevel, deadPlayer)) {
			deadPlayer.setRespawnPosition(respawnDimension, respawnPosition, respawnAngle, respawnForced, false);
			return;
		}

		ServerPlayer spectatingPlayer = deathLevel.getServer().getPlayerList().getPlayer(uuid);
		if (spectatingPlayer == null) {
			return;
		}

		spectatingPlayer.setRespawnPosition(respawnDimension, respawnPosition, respawnAngle, respawnForced, false);
		spectatingPlayer.setGameMode(GameType.SPECTATOR);
		spectatingPlayer.teleportTo(deathLevel, spectatingPosition.x(), spectatingPosition.y(), spectatingPosition.z(), Set.of(), deathYRot, deathXRot);
		giveGearBack(spectatingPlayer, keptGear);

		RespawningEvent.deathTimes.put(uuid, new Date());

		MessageFunctions.sendMessage(spectatingPlayer, ConfigHandler.onDeathMessage, ChatFormatting.DARK_RED);
	}

	public static Vec3 getSpectatingPosition(ServerPlayer serverPlayer) {
		Vec3 position = serverPlayer.position();
		int worldBottom = serverPlayer.level().getMinBuildHeight();
		if (position.y() < worldBottom) {
			return new Vec3(position.x(), worldBottom, position.z());
		}

		return position;
	}

	public static KeptGear takeGear(ServerPlayer serverPlayer) {
		KeptGear keptGear = new KeptGear();
		Inventory inventory = serverPlayer.getInventory();

		for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
			keptGear.itemStacks.add(inventory.getItem(slot).copy());
		}

		inventory.clearContent();

		keptGear.experienceLevel = serverPlayer.experienceLevel;
		keptGear.totalExperience = serverPlayer.totalExperience;
		keptGear.experienceProgress = serverPlayer.experienceProgress;

		serverPlayer.experienceLevel = 0;
		serverPlayer.totalExperience = 0;
		serverPlayer.experienceProgress = 0.0F;
		return keptGear;
	}

	public static void giveGearBack(ServerPlayer serverPlayer, KeptGear keptGear) {
		if (keptGear == null) {
			return;
		}

		Inventory inventory = serverPlayer.getInventory();

		for (int slot = 0; slot < keptGear.itemStacks.size(); slot++) {
			inventory.setItem(slot, keptGear.itemStacks.get(slot));
		}

		serverPlayer.experienceLevel = keptGear.experienceLevel;
		serverPlayer.totalExperience = keptGear.totalExperience;
		serverPlayer.experienceProgress = keptGear.experienceProgress;
	}

	public static boolean isSavedByTotem(ServerPlayer serverPlayer, DamageSource damageSource) {
		if (damageSource.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
			return false;
		}

		for (InteractionHand hand : InteractionHand.values()) {
			if (serverPlayer.getItemInHand(hand).is(Items.TOTEM_OF_UNDYING)) {
				return true;
			}
		}

		return false;
	}
}
