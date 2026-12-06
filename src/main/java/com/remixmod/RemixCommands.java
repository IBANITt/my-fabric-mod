package com.remixmod;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

/** Команда /remix для управления модом. */
public final class RemixCommands {
	private RemixCommands() {
	}

	private static void say(CommandContext<CommandSourceStack> context, String text) {
		context.getSource().sendSuccess(() -> Component.literal("[Remix] " + text), false);
	}

	private static int status(CommandContext<CommandSourceStack> context) {
		for (String line : RemixGame.statusLines()) {
			say(context, line);
		}
		return Command.SINGLE_SUCCESS;
	}

	private static int help(CommandContext<CommandSourceStack> context) {
		say(context, "Команды /remix:");
		say(context, "  status — состояние, рейтинг");
		say(context, "  pause / resume — остановить и продолжить таймер");
		say(context, "  restart — начать отсчёт заново");
		say(context, "  interval <минуты> — как часто проверять прогресс");
		say(context, "  check — провести проверку прямо сейчас");
		say(context, "  pick — открыть окно выбора эффекта заново (для лидера)");
		say(context, "  timeout <секунды> — время на выбор эффекта");
		say(context, "  choices <1-5> — сколько эффектов предлагать");
		say(context, "  npc auto|on|off — NPC для проверки (auto: когда игрок один)");
		say(context, "  npc score <очки> — задать очки NPC (чтобы проверить окно выбора)");
		say(context, "  effect list — список эффектов");
		say(context, "  effect set <id> — включить эффект сразу");
		say(context, "  effect clear — снять текущий эффект");
		return Command.SINGLE_SUCCESS;
	}

	private static int setNpcMode(CommandContext<CommandSourceStack> context, String mode, String text) {
		RemixConfig.get().npcMode = mode;
		RemixConfig.save();
		RemixGame.refreshNpc(context.getSource().getServer());
		say(context, text);
		return Command.SINGLE_SUCCESS;
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("remix")
					.executes(RemixCommands::help);

			root.then(Commands.literal("help").executes(RemixCommands::help));
			root.then(Commands.literal("status").executes(RemixCommands::status));

			root.then(Commands.literal("pause").executes(context -> {
				RemixGame.setPaused(true);
				say(context, "Таймер остановлен. Продолжить: /remix resume");
				return Command.SINGLE_SUCCESS;
			}));

			root.then(Commands.literal("resume").executes(context -> {
				RemixGame.setPaused(false);
				say(context, "Таймер запущен.");
				return Command.SINGLE_SUCCESS;
			}));

			root.then(Commands.literal("restart").executes(context -> {
				RemixGame.restartTimer();
				say(context, "Отсчёт начат заново.");
				return Command.SINGLE_SUCCESS;
			}));

			root.then(Commands.literal("check").executes(context -> {
				RemixGame.forceCheck(context.getSource().getServer());
				return Command.SINGLE_SUCCESS;
			}));

			root.then(Commands.literal("pick").executes(context -> {
				ServerPlayer player = context.getSource().getPlayer();
				if (player == null || !RemixGame.reopenChoice(player)) {
					say(context, "Сейчас вам нечего выбирать.");
				}
				return Command.SINGLE_SUCCESS;
			}));

			root.then(Commands.literal("interval")
					.then(Commands.argument("minutes", IntegerArgumentType.integer(1, 180))
							.executes(context -> {
								int minutes = IntegerArgumentType.getInteger(context, "minutes");
								RemixConfig.get().intervalMinutes = minutes;
								RemixConfig.save();
								RemixGame.restartTimer();
								say(context, "Проверка каждые " + minutes + " мин. Отсчёт начат заново.");
								return Command.SINGLE_SUCCESS;
							})));

			root.then(Commands.literal("timeout")
					.then(Commands.argument("seconds", IntegerArgumentType.integer(10, 300))
							.executes(context -> {
								int seconds = IntegerArgumentType.getInteger(context, "seconds");
								RemixConfig.get().choiceTimeoutSeconds = seconds;
								RemixConfig.save();
								say(context, "На выбор эффекта даётся " + seconds + " с.");
								return Command.SINGLE_SUCCESS;
							})));

			root.then(Commands.literal("choices")
					.then(Commands.argument("count", IntegerArgumentType.integer(1, 5))
							.executes(context -> {
								int count = IntegerArgumentType.getInteger(context, "count");
								RemixConfig.get().choicesCount = count;
								RemixConfig.save();
								say(context, "В окне выбора будет эффектов: " + count);
								return Command.SINGLE_SUCCESS;
							})));

			root.then(Commands.literal("npc")
					.then(Commands.literal("auto").executes(context -> setNpcMode(context, "AUTO", "NPC появляется, когда в игре один игрок.")))
					.then(Commands.literal("on").executes(context -> setNpcMode(context, "ON", "NPC включён всегда.")))
					.then(Commands.literal("off").executes(context -> setNpcMode(context, "OFF", "NPC выключен.")))
					.then(Commands.literal("score")
							.then(Commands.argument("points", IntegerArgumentType.integer(0, 100000))
									.executes(context -> {
										int points = IntegerArgumentType.getInteger(context, "points");
										RemixGame.setNpcScore(points);
										say(context, "У NPC теперь " + points + " очк.");
										return Command.SINGLE_SUCCESS;
									}))));

			LiteralArgumentBuilder<CommandSourceStack> effect = Commands.literal("effect");
			effect.then(Commands.literal("list").executes(context -> {
				for (RemixEffect e : RemixEffects.all()) {
					say(context, e.id() + " — " + e.name() + ": " + e.description());
				}
				return Command.SINGLE_SUCCESS;
			}));
			effect.then(Commands.literal("clear").executes(context -> {
				RemixGame.stopEffect(context.getSource().getServer());
				say(context, "Эффект снят.");
				return Command.SINGLE_SUCCESS;
			}));

			LiteralArgumentBuilder<CommandSourceStack> set = Commands.literal("set");
			for (RemixEffect e : RemixEffects.all()) {
				set.then(Commands.literal(e.id()).executes(context -> {
					RemixGame.forceEffect(context.getSource().getServer(), e);
					return Command.SINGLE_SUCCESS;
				}));
			}
			effect.then(set);
			root.then(effect);

			dispatcher.register(root);
		});
	}
}
