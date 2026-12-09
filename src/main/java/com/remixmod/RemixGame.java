package com.remixmod;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Вся серверная логика: таймер, рейтинг, выбор эффекта лидером, NPC. */
public final class RemixGame {
	private enum Phase {
		RUNNING,
		CHOOSING
	}

	/** Строка рейтинга. */
	private record Entry(UUID id, String name, int score, boolean npc) {
	}

	/** Блок, изменённый эффектом: возвращается на место через время или когда эффект заканчивается. */
	private record TrackedBlock(ServerLevel level, BlockPos pos, BlockState original, BlockState replacement, int restoreAtSecond) {
	}

	private static final int MAX_TRACKED_BLOCKS = 3500;

	private static final String NPC_NAME = "Тест-NPC";

	private static MinecraftServer server;
	private static Phase phase = Phase.RUNNING;
	private static int tickCounter;
	private static int secondCounter;
	private static int secondsLeft = -1;
	private static boolean paused;

	private static RemixEffect active;
	private static RemixEffect lastEffect;
	private static String activeBy = "";
	private static int activeSeconds;

	private static UUID leaderId;
	private static boolean leaderIsNpc;
	private static String leaderName = "";
	private static List<RemixEffect> offered = new ArrayList<>();
	private static int choiceSecondsLeft;

	private static UUID npcId;
	private static int npcScore;

	private static List<Entry> board = new ArrayList<>();
	private static final List<UUID> spawned = new ArrayList<>();
	private static final List<TrackedBlock> trackedBlocks = new ArrayList<>();

	private RemixGame() {
	}

	// ------------------------------------------------------------------ жизненный цикл

	public static void reset(MinecraftServer newServer) {
		server = newServer;
		phase = Phase.RUNNING;
		tickCounter = 0;
		secondCounter = 0;
		secondsLeft = -1;
		paused = false;
		active = null;
		lastEffect = null;
		activeBy = "";
		activeSeconds = 0;
		leaderId = null;
		leaderIsNpc = false;
		leaderName = "";
		offered = new ArrayList<>();
		npcId = null;
		npcScore = 0;
		board = new ArrayList<>();
		spawned.clear();
		trackedBlocks.clear();
	}

	public static void shutdown(MinecraftServer stoppingServer) {
		try {
			List<ServerPlayer> players = new ArrayList<>(stoppingServer.getPlayerList().getPlayers());
			clearEffect(stoppingServer, players);
			removeNpc(stoppingServer);
		} catch (Exception e) {
			RemixMod.LOGGER.warn("Ошибка при остановке Remix", e);
		}
	}

	public static void tick(MinecraftServer currentServer) {
		server = currentServer;
		if (++tickCounter % 20 != 0) {
			return;
		}

		List<ServerPlayer> players = new ArrayList<>(currentServer.getPlayerList().getPlayers());
		if (players.isEmpty()) {
			return;
		}

		try {
			secondTick(currentServer, players);
		} catch (Exception e) {
			RemixMod.LOGGER.error("Ошибка в Remix", e);
		}
	}

	private static void secondTick(MinecraftServer srv, List<ServerPlayer> players) {
		secondCounter++;
		restoreExpiredBlocks();
		pruneSpawned(srv);
		RemixConfig cfg = RemixConfig.get();
		if (secondsLeft < 0) {
			secondsLeft = cfg.intervalMinutes * 60;
		}

		manageNpc(srv, players);

		if (secondCounter % 60 == 0 && findNpc(srv) != null && cfg.npcMaxGrowthPerMinute > 0) {
			npcScore += ThreadLocalRandom.current().nextInt(cfg.npcMaxGrowthPerMinute + 1);
		}

		if (secondCounter % 5 == 0 || board.isEmpty()) {
			recalcBoard(srv, players);
		}

		if (phase == Phase.CHOOSING) {
			choiceSecondsLeft--;
			boolean leaderOnline = findPlayer(players, leaderId) != null;
			if (!leaderOnline || choiceSecondsLeft <= 0) {
				RemixEffect pick = offered.get(ThreadLocalRandom.current().nextInt(offered.size()));
				broadcast(players, "Лидер не успел выбрать, эффект выбран случайно.");
				applyChoice(srv, players, pick, leaderName);
			}
		}

		if (!paused) {
			secondsLeft--;
			if (secondsLeft <= 0) {
				runCheck(srv, players);
			}
		}

		if (active != null) {
			activeSeconds++;
			for (LivingEntity target : targets(srv, players)) {
				active.tick(target, activeSeconds);
			}
		}

		sendState(players);
	}

	// ------------------------------------------------------------------ проверка прогресса

	/** Принудительная проверка прямо сейчас (команда /remix check). */
	public static void forceCheck(MinecraftServer srv) {
		List<ServerPlayer> players = new ArrayList<>(srv.getPlayerList().getPlayers());
		if (!players.isEmpty()) {
			runCheck(srv, players);
		}
	}

	private static void runCheck(MinecraftServer srv, List<ServerPlayer> players) {
		RemixConfig cfg = RemixConfig.get();

		cancelChoice(players);
		clearEffect(srv, players);
		secondsLeft = cfg.intervalMinutes * 60;
		recalcBoard(srv, players);

		if (board.isEmpty()) {
			return;
		}

		int top = board.get(0).score();
		List<Entry> tied = new ArrayList<>();
		for (Entry entry : board) {
			if (entry.score() == top) {
				tied.add(entry);
			}
		}
		Entry leader = tied.get(ThreadLocalRandom.current().nextInt(tied.size()));
		leaderId = leader.id();
		leaderIsNpc = leader.npc();
		leaderName = leader.name();

		broadcast(players, Component.literal("=== Проверка прогресса ===").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
		MutableComponent leaderMessage = Component.literal("Лидер: ").withStyle(ChatFormatting.GOLD)
				.append(Component.literal(leaderName).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
				.append(Component.literal(" (" + top + " очк.)" + (tied.size() > 1 ? ", при равенстве лидер выбран случайно" : "")).withStyle(ChatFormatting.GRAY));
		broadcast(players, leaderMessage);

		Entity leaderEntity = leaderIsNpc ? findNpc(srv) : findPlayer(players, leaderId);
		if (leaderEntity != null) {
			RemixFx.leaderBurst(leaderEntity);
		}

		if (targets(srv, players).isEmpty()) {
			broadcast(players, "Других участников нет, эффект некому накладывать. Для проверки включите NPC: /remix npc on");
			leaderId = null;
			return;
		}

		offered = RemixEffects.pick(cfg.choicesCount, lastEffect);

		if (leaderIsNpc) {
			RemixEffect pick = offered.get(ThreadLocalRandom.current().nextInt(offered.size()));
			applyChoice(srv, players, pick, leaderName);
		} else {
			phase = Phase.CHOOSING;
			choiceSecondsLeft = cfg.choiceTimeoutSeconds;
			broadcast(players, Component.literal(leaderName).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
					.append(Component.literal(" выбирает эффект для остальных...").withStyle(ChatFormatting.GRAY)));
			ServerPlayer leaderPlayer = findPlayer(players, leaderId);
			if (leaderPlayer != null) {
				sendOpen(leaderPlayer);
			}
		}
	}

	/** Игрок нажал кнопку в окне выбора. */
	public static void onChoose(ServerPlayer player, String effectId) {
		if (server == null || phase != Phase.CHOOSING || leaderId == null || !player.getUUID().equals(leaderId)) {
			return;
		}

		RemixEffect chosen = null;
		for (RemixEffect effect : offered) {
			if (effect.id().equals(effectId)) {
				chosen = effect;
			}
		}
		if (chosen == null) {
			return;
		}

		List<ServerPlayer> players = new ArrayList<>(server.getPlayerList().getPlayers());
		applyChoice(server, players, chosen, leaderName);
	}

	private static void applyChoice(MinecraftServer srv, List<ServerPlayer> players, RemixEffect effect, String by) {
		cancelChoice(players);
		active = effect;
		lastEffect = effect;
		activeBy = by;
		activeSeconds = 0;
		phase = Phase.RUNNING;
		offered = new ArrayList<>();

		MutableComponent message = Component.literal(by).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)
				.append(Component.literal(" выбрал эффект ").withStyle(ChatFormatting.WHITE))
				.append(effect.coloredName())
				.append(Component.literal(": " + effect.description() + ".").withColor(effect.rgb()))
				.append(Component.literal(" Действует до следующей проверки.").withStyle(ChatFormatting.GRAY));
		broadcast(players, message);

		for (LivingEntity victim : targets(srv, players)) {
			RemixFx.victimBurst(victim, effect.negative());
		}

		for (ServerPlayer player : players) {
			ServerPlayNetworking.send(player, new RemixNet.PopupPayload(effect.id(), by, player.getUUID().equals(leaderId)));
		}
	}

	/** Принудительно включить эффект (команда /remix effect set). */
	public static void forceEffect(MinecraftServer srv, RemixEffect effect) {
		List<ServerPlayer> players = new ArrayList<>(srv.getPlayerList().getPlayers());
		cancelChoice(players);
		clearEffect(srv, players);
		leaderId = null;
		leaderIsNpc = false;
		leaderName = "";
		applyChoice(srv, players, effect, "команда");
	}

	public static void stopEffect(MinecraftServer srv) {
		List<ServerPlayer> players = new ArrayList<>(srv.getPlayerList().getPlayers());
		cancelChoice(players);
		clearEffect(srv, players);
	}

	/** Открыть окно заново, если оно было закрыто (команда /remix pick). */
	public static boolean reopenChoice(ServerPlayer player) {
		if (phase == Phase.CHOOSING && leaderId != null && player.getUUID().equals(leaderId)) {
			sendOpen(player);
			return true;
		}
		return false;
	}

	private static void cancelChoice(List<ServerPlayer> players) {
		if (phase == Phase.CHOOSING) {
			ServerPlayer leaderPlayer = findPlayer(players, leaderId);
			if (leaderPlayer != null) {
				ServerPlayNetworking.send(leaderPlayer, new RemixNet.OpenChoicePayload(List.of()));
			}
		}
		phase = Phase.RUNNING;
		offered = new ArrayList<>();
	}

	private static void clearEffect(MinecraftServer srv, List<ServerPlayer> players) {
		if (active != null) {
			for (ServerPlayer player : players) {
				active.clear(player);
			}
			Entity npc = findNpc(srv);
			if (npc instanceof LivingEntity living) {
				active.clear(living);
			}
		}
		discardSpawned(srv);
		active = null;
		activeBy = "";
		activeSeconds = 0;
	}

	// ------------------------------------------------------------------ рейтинг

	private static void recalcBoard(MinecraftServer srv, List<ServerPlayer> players) {
		List<Entry> newBoard = new ArrayList<>();
		for (ServerPlayer player : players) {
			newBoard.add(new Entry(player.getUUID(), player.getName().getString(), scoreOf(srv, player), false));
		}
		if (findNpc(srv) != null) {
			newBoard.add(new Entry(npcId, NPC_NAME, npcScore, true));
		}
		newBoard.sort(Comparator.comparingInt(Entry::score).reversed());
		board = newBoard;
	}

	private static int scoreOf(MinecraftServer srv, ServerPlayer player) {
		RemixConfig cfg = RemixConfig.get();
		return countAdvancements(srv, player) * cfg.advancementPoints + player.experienceLevel * cfg.levelPoints;
	}

	private static int countAdvancements(MinecraftServer srv, ServerPlayer player) {
		int count = 0;
		try {
			for (AdvancementHolder holder : srv.getAdvancements().getAllAdvancements()) {
				// рецепты — тоже «достижения», но без отображения: их не считаем
				if (holder.value().display().isPresent() && player.getAdvancements().getOrStartProgress(holder).isDone()) {
					count++;
				}
			}
		} catch (Exception e) {
			RemixMod.LOGGER.warn("Не удалось посчитать достижения", e);
		}
		return count;
	}

	// ------------------------------------------------------------------ NPC

	public static void refreshNpc(MinecraftServer srv) {
		List<ServerPlayer> players = new ArrayList<>(srv.getPlayerList().getPlayers());
		if (!players.isEmpty()) {
			manageNpc(srv, players);
		} else {
			removeNpc(srv);
		}
	}

	public static void setNpcScore(int score) {
		npcScore = Math.max(0, score);
	}

	private static void manageNpc(MinecraftServer srv, List<ServerPlayer> players) {
		String mode = RemixConfig.get().npcMode;
		boolean want = mode.equals("ON") || (mode.equals("AUTO") && players.size() == 1);
		Entity npc = findNpc(srv);

		if (!want) {
			if (npc != null) {
				removeNpc(srv);
			}
			return;
		}

		ServerPlayer anchor = players.get(0);
		boolean needsRespawn = npc == null || npc.level() != anchor.level() || npc.distanceTo(anchor) > 40.0F;
		if (needsRespawn) {
			if (npc != null) {
				npc.discard();
			}
			spawnNpc(anchor);
		}
	}

	private static void spawnNpc(ServerPlayer anchor) {
		if (!(anchor.level() instanceof ServerLevel level)) {
			return;
		}

		Entity npc = EntityTypes.MANNEQUIN.create(level, EntitySpawnReason.COMMAND);
		if (npc == null) {
			return;
		}

		Vec3 look = anchor.getLookAngle();
		double dx = look.x;
		double dz = look.z;
		double length = Math.sqrt(dx * dx + dz * dz);
		if (length < 0.01) {
			dx = 1.0;
			dz = 0.0;
			length = 1.0;
		}

		npc.setPos(anchor.getX() + dx / length * 2.5, anchor.getY(), anchor.getZ() + dz / length * 2.5);
		npc.setCustomName(Component.literal(NPC_NAME));
		npc.setCustomNameVisible(true);
		level.addFreshEntity(npc);
		npcId = npc.getUUID();
	}

	private static Entity findNpc(MinecraftServer srv) {
		if (npcId == null) {
			return null;
		}
		for (ServerLevel level : srv.getAllLevels()) {
			Entity entity = level.getEntity(npcId);
			if (entity != null && entity.isAlive()) {
				return entity;
			}
		}
		return null;
	}

	private static void removeNpc(MinecraftServer srv) {
		Entity npc = findNpc(srv);
		if (npc != null) {
			if (active != null && npc instanceof LivingEntity living) {
				active.clear(living);
			}
			npc.discard();
		}
		npcId = null;
	}

	// ------------------------------------------------------------------ цели эффекта

	private static List<LivingEntity> targets(MinecraftServer srv, List<ServerPlayer> players) {
		List<LivingEntity> result = new ArrayList<>();
		for (ServerPlayer player : players) {
			if (player.isAlive() && !player.getUUID().equals(leaderId)) {
				result.add(player);
			}
		}
		if (!leaderIsNpc) {
			Entity npc = findNpc(srv);
			if (npc instanceof LivingEntity living) {
				result.add(living);
			}
		}
		return result;
	}

	// ------------------------------------------------------------------ сущности, созданные эффектами

	public static int spawnedCount() {
		return spawned.size();
	}

	public static void track(Entity entity) {
		spawned.add(entity.getUUID());
	}

	/** Забывает сущности, которых уже нет в мире (убиты или исчезли сами). */
	private static void pruneSpawned(MinecraftServer srv) {
		spawned.removeIf(id -> {
			for (ServerLevel level : srv.getAllLevels()) {
				Entity entity = level.getEntity(id);
				if (entity != null && !entity.isRemoved()) {
					return false;
				}
			}
			return true;
		});
	}

	public static int trackedBlockCount() {
		return trackedBlocks.size();
	}

	/** Убирает блок (ставит воздух) и вернёт его через lifetimeSeconds секунд или когда эффект закончится. */
	public static boolean vanishBlock(ServerLevel level, BlockPos pos, int lifetimeSeconds) {
		if (trackedBlocks.size() >= MAX_TRACKED_BLOCKS || pos.getY() <= level.getMinY() + 1) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		if (state.isAir() || state.hasBlockEntity() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0.0F) {
			return false;
		}
		BlockState air = Blocks.AIR.defaultBlockState();
		level.setBlock(pos, air, 2);
		trackedBlocks.add(new TrackedBlock(level, pos.immutable(), state, air, secondCounter + lifetimeSeconds));
		return true;
	}

	/** Временно ставит блок на место воздуха. */
	public static boolean placeTemporary(ServerLevel level, BlockPos pos, BlockState replacement, int lifetimeSeconds) {
		if (trackedBlocks.size() >= MAX_TRACKED_BLOCKS) {
			return false;
		}
		BlockState state = level.getBlockState(pos);
		if (!state.isAir()) {
			return false;
		}
		level.setBlock(pos, replacement, 2);
		trackedBlocks.add(new TrackedBlock(level, pos.immutable(), state, replacement, secondCounter + lifetimeSeconds));
		return true;
	}

	private static void restoreBlock(TrackedBlock tracked) {
		BlockState current = tracked.level().getBlockState(tracked.pos());
		// если игрок успел поставить на это место что-то своё — не трогаем
		if (current.is(tracked.replacement().getBlock())) {
			tracked.level().setBlock(tracked.pos(), tracked.original(), 3);
		}
	}

	private static void restoreExpiredBlocks() {
		Iterator<TrackedBlock> iterator = trackedBlocks.iterator();
		while (iterator.hasNext()) {
			TrackedBlock tracked = iterator.next();
			if (tracked.restoreAtSecond() <= secondCounter) {
				restoreBlock(tracked);
				iterator.remove();
			}
		}
	}

	private static void discardSpawned(MinecraftServer srv) {
		for (UUID id : spawned) {
			for (ServerLevel level : srv.getAllLevels()) {
				Entity entity = level.getEntity(id);
				if (entity != null) {
					entity.discard();
				}
			}
		}
		spawned.clear();

		// возвращаем все изменённые блоки в обратном порядке
		for (int i = trackedBlocks.size() - 1; i >= 0; i--) {
			restoreBlock(trackedBlocks.get(i));
		}
		trackedBlocks.clear();
	}

	// ------------------------------------------------------------------ сообщения и пакеты

	private static void sendOpen(ServerPlayer player) {
		List<String> ids = new ArrayList<>();
		for (RemixEffect effect : offered) {
			ids.add(effect.id());
		}
		ServerPlayNetworking.send(player, new RemixNet.OpenChoicePayload(ids));
	}

	private static void sendState(List<ServerPlayer> players) {
		int phaseCode = phase == Phase.CHOOSING ? 1 : (active != null ? 2 : 0);
		String effectId = active != null ? active.id() : "";
		String by = phase == Phase.CHOOSING ? leaderName : activeBy;

		RemixNet.StatePayload state = new RemixNet.StatePayload(Math.max(secondsLeft, 0), paused, phaseCode, effectId, by, Math.max(choiceSecondsLeft, 0));

		List<String> names = new ArrayList<>();
		List<Integer> scoreList = new ArrayList<>();
		for (Entry entry : board) {
			names.add(entry.name());
			scoreList.add(entry.score());
		}
		RemixNet.RankingPayload ranking = new RemixNet.RankingPayload(names, scoreList);

		for (ServerPlayer player : players) {
			ServerPlayNetworking.send(player, state);
			ServerPlayNetworking.send(player, ranking);
		}
	}

	private static void broadcast(List<ServerPlayer> players, Component body) {
		MutableComponent message = Component.literal("[Remix] ").withStyle(ChatFormatting.LIGHT_PURPLE).append(body);
		for (ServerPlayer player : players) {
			player.sendSystemMessage(message);
		}
	}

	private static void broadcast(List<ServerPlayer> players, String text) {
		broadcast(players, Component.literal(text).withStyle(ChatFormatting.GRAY));
	}

	private static ServerPlayer findPlayer(List<ServerPlayer> players, UUID id) {
		if (id == null) {
			return null;
		}
		for (ServerPlayer player : players) {
			if (player.getUUID().equals(id)) {
				return player;
			}
		}
		return null;
	}

	// ------------------------------------------------------------------ управление из команд

	public static boolean isPaused() {
		return paused;
	}

	public static void setPaused(boolean value) {
		paused = value;
	}

	public static void restartTimer() {
		secondsLeft = RemixConfig.get().intervalMinutes * 60;
	}

	public static List<String> statusLines() {
		RemixConfig cfg = RemixConfig.get();
		List<String> lines = new ArrayList<>();
		int left = Math.max(secondsLeft, 0);
		lines.add("Таймер: " + (paused ? "на паузе, " : "идёт, ") + "до проверки " + (left / 60) + " мин " + (left % 60) + " с (интервал " + cfg.intervalMinutes + " мин)");
		if (phase == Phase.CHOOSING) {
			lines.add("Сейчас эффект выбирает: " + leaderName + " (осталось " + Math.max(choiceSecondsLeft, 0) + " с)");
		} else if (active != null) {
			lines.add("Эффект: " + active.name() + " (выбрал: " + activeBy + ")");
		} else {
			lines.add("Эффект: нет");
		}
		lines.add("NPC: режим " + cfg.npcMode + (npcId != null ? ", в мире, очки " + npcScore : ", не создан"));
		lines.add("Очки: достижение = " + cfg.advancementPoints + ", уровень опыта = " + cfg.levelPoints);
		if (!board.isEmpty()) {
			lines.add("Рейтинг:");
			int place = 1;
			for (Entry entry : board) {
				lines.add("  " + place + ". " + entry.name() + ": " + entry.score());
				place++;
			}
		}
		return lines;
	}
}
