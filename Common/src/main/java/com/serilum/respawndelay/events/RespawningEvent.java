package com.serilum.respawndelay.events;

import com.natamus.collective.functions.MessageFunctions;
import com.natamus.collective.functions.TaskFunctions;
import com.serilum.respawndelay.config.ConfigHandler;
import com.serilum.respawndelay.data.KeptGear;
import com.serilum.respawndelay.util.Reference;
import com.serilum.respawndelay.util.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Date;
import java.util.HashMap;
import java.util.UUID;

public class RespawningEvent {
	public static HashMap<UUID, Date> deathTimes = new HashMap<>();

	public static void onPlayerTick(ServerLevel serverLevel, ServerPlayer serverPlayer) {
		if (serverPlayer.tickCount % 20 != 0) {
			return;
		}

		if (!serverPlayer.isSpectator()) {
			return;
		}

		Date timeDied = deathTimes.get(serverPlayer.getUUID());
		if (timeDied == null) {
			return;
		}

		int respawnDelay = ConfigHandler.respawnDelayInSeconds;
		if (respawnDelay < 0) {
			return;
		}

		Date now = new Date();

		long ms = (now.getTime()-timeDied.getTime());
		if (ms > respawnDelay * 1000L) {
			Util.respawnPlayer(serverLevel, serverPlayer);
			return;
		}

		int seconds = respawnDelay - (int)(ms/1000);
		String waitingMessage = ConfigHandler.waitingForRespawnMessage;
		waitingMessage = waitingMessage.replaceAll("<seconds_left>", seconds + "");

		MessageFunctions.sendMessage(serverPlayer, waitingMessage, ChatFormatting.GRAY);
	}

	public static void onPlayerDeath(ServerPlayer serverPlayer) {
		if (ConfigHandler.ignoreAdministratorPlayers) {
			if (serverPlayer.permissions().hasPermission(Permissions.COMMANDS_ADMIN)) {
				return;
			}
		}

		if (ConfigHandler.ignoreCreativePlayers) {
			if (serverPlayer.isCreative()) {
				return;
			}
		}

		KeptGear keptGear;
		if (ConfigHandler.keepItemsOnDeath) {
			keptGear = Util.takeGear(serverPlayer);
		}
		else {
			keptGear = null;
		}

		TaskFunctions.enqueueCollectiveServerTask(serverPlayer.level().getServer(), () -> Util.respawnAsSpectator(serverPlayer, keptGear), 0);
	}

	public static void onPlayerLogout(Level level, Player player) {
		if (level.isClientSide()) {
			return;
		}

		UUID uuid = player.getUUID();
		if (!deathTimes.containsKey(uuid)) {
			return;
		}

		if (!ConfigHandler.respawnWhenPlayerLogsOut) {
			return;
		}

		deathTimes.remove(uuid);
		player.addTag(Reference.MOD_ID + ".respawn_on_login");
	}

	public static void onPlayerLogin(Level level, Player player) {
		if (level.isClientSide()) {
			return;
		}

		boolean loggedOutWhileWaiting = player.removeTag(Reference.MOD_ID + ".respawn_on_login");

		if (!player.isSpectator()) {
			return;
		}

		if (deathTimes.containsKey(player.getUUID())) {
			return;
		}

		if (loggedOutWhileWaiting || ConfigHandler.respawnWhenPlayerLogsIn) {
			Util.respawnPlayer(level, (ServerPlayer)player);
		}
	}
}