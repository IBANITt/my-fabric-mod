package com.remixmod;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import net.fabricmc.loader.api.FabricLoader;

/** Настройки мода. Файл: config/remix.json. Большинство параметров меняется командой /remix. */
public final class RemixConfig {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static RemixConfig instance = new RemixConfig();

	/** Как часто проводить проверку прогресса, минуты. */
	public int intervalMinutes = 10;
	/** Сколько секунд лидер может выбирать эффект, потом выбирается случайный. */
	public int choiceTimeoutSeconds = 45;
	/** Сколько эффектов предлагать в окне выбора. */
	public int choicesCount = 3;
	/** Очки за одно достижение. */
	public int advancementPoints = 10;
	/** Очки за один уровень опыта. */
	public int levelPoints = 1;
	/** Режим NPC: AUTO (только когда игрок один), ON (всегда), OFF (никогда). */
	public String npcMode = "AUTO";
	/** Максимальный прирост очков NPC в минуту (случайно от 0 до этого числа). */
	public int npcMaxGrowthPerMinute = 2;

	public static RemixConfig get() {
		return instance;
	}

	private static Path path() {
		return FabricLoader.getInstance().getConfigDir().resolve("remix.json");
	}

	public static void load() {
		Path file = path();
		try {
			if (Files.exists(file)) {
				RemixConfig loaded = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), RemixConfig.class);
				if (loaded != null) {
					instance = loaded;
				}
			}
		} catch (Exception e) {
			RemixMod.LOGGER.warn("Не удалось прочитать remix.json, используются значения по умолчанию", e);
		}
		instance.sanitize();
		save();
	}

	public static void save() {
		try {
			Files.createDirectories(path().getParent());
			Files.writeString(path(), GSON.toJson(instance), StandardCharsets.UTF_8);
		} catch (IOException e) {
			RemixMod.LOGGER.warn("Не удалось сохранить remix.json", e);
		}
	}

	private void sanitize() {
		intervalMinutes = Math.max(1, Math.min(180, intervalMinutes));
		choiceTimeoutSeconds = Math.max(10, Math.min(300, choiceTimeoutSeconds));
		choicesCount = Math.max(1, Math.min(5, choicesCount));
		advancementPoints = Math.max(0, advancementPoints);
		levelPoints = Math.max(0, levelPoints);
		npcMaxGrowthPerMinute = Math.max(0, npcMaxGrowthPerMinute);
		if (npcMode == null || !(npcMode.equals("AUTO") || npcMode.equals("ON") || npcMode.equals("OFF"))) {
			npcMode = "AUTO";
		}
	}
}
