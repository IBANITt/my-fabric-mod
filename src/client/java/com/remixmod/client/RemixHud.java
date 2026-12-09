package com.remixmod.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.remixmod.RemixEffect;
import com.remixmod.RemixEffects;

import net.minecraft.ChatFormatting;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Слева сверху: таймер и эффект. Справа сверху: рейтинг.
 * По центру на 7 секунд: окно с названием и описанием выбранного эффекта.
 */
public final class RemixHud {
	private static final int BG = 0xE6121018;
	private static final int PINK = 0xFFFF4FC8;
	private static final int GOLD = 0xFFFFD700;
	private static final int CYAN = 0xFF55FFFF;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int LIGHT = 0xFFE0E0E0;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int RED = 0xFFFF5555;
	private static final int GREEN = 0xFF55FF55;

	private static final int LEFT_MIN_WIDTH = 105;
	private static final int LEFT_MAX_WIDTH = 170;
	private static final int ROW = 10;

	private RemixHud() {
	}

	public static void extract(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
		long now = System.currentTimeMillis();
		long age = now - RemixClientState.updatedAtMs;
		if (RemixClientState.updatedAtMs == 0 || age > 5000) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		drawLeft(graphics, font, age);
		drawRight(graphics, font);
		drawPopup(graphics, font, now);
	}

	// ------------------------------------------------------------------ вспомогательное

	private static String formatTime(int seconds) {
		int clamped = Math.max(seconds, 0);
		return String.format(Locale.ROOT, "%d:%02d", clamped / 60, clamped % 60);
	}

	private static Component bold(String text, int rgb) {
		return Component.literal(text).withColor(rgb).withStyle(style -> style.withBold(true));
	}

	private static Component plain(String text, int rgb) {
		return Component.literal(text).withColor(rgb);
	}

	/** Тёмная панель с цветной рамкой в 2 пикселя. */
	private static void panel(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int border) {
		graphics.fill(x, y, x + w, y + h, border);
		graphics.fill(x + 2, y + 2, x + w - 2, y + h - 2, BG);
		graphics.fill(x + 2, y + 2, x + w - 2, y + 3, (border & 0x00FFFFFF) | 0x40000000);
	}

	private static List<String> wrap(Font font, String text, int maxWidth) {
		List<String> lines = new ArrayList<>();
		StringBuilder current = new StringBuilder();
		for (String word : text.split(" ")) {
			String candidate = current.length() == 0 ? word : current + " " + word;
			if (font.width(candidate) > maxWidth && current.length() > 0) {
				lines.add(current.toString());
				current = new StringBuilder(word);
			} else {
				current = new StringBuilder(candidate);
			}
		}
		if (current.length() > 0) {
			lines.add(current.toString());
		}
		return lines;
	}

	// ------------------------------------------------------------------ левая панель

	private static void drawLeft(GuiGraphicsExtractor graphics, Font font, long age) {
		int phase = RemixClientState.phase;
		RemixEffect effect = RemixEffects.byId(RemixClientState.effectId);
		int left = RemixClientState.paused
				? RemixClientState.secondsLeft
				: RemixClientState.secondsLeft - (int) (age / 1000);

		Component title;
		int accent;
		if (phase == 2 && effect != null) {
			title = effect.coloredName();
			accent = 0xFF000000 | effect.rgb();
		} else if (phase == 1) {
			title = bold("Выбор эффекта", 0xFFD700);
			accent = GOLD;
		} else {
			title = bold("Ожидание", 0xB0B0B0);
			accent = 0xFF7C7C99;
		}

		Component time = RemixClientState.paused
				? plain("Пауза " + formatTime(left), 0xFFAA00)
				: plain(formatTime(left), 0xFFFFFF);

		List<Component> rows = new ArrayList<>();

		if (phase == 2 && effect != null) {
			rows.add(Component.literal("Выбрал: ").withColor(0xAAAAAA).append(bold(RemixClientState.byName, 0x55FFFF)));
		} else if (phase == 1) {
			rows.add(Component.literal("Выбирает: ").withColor(0xAAAAAA).append(bold(RemixClientState.byName, 0x55FFFF)));
			rows.add(Component.literal("Осталось: ").withColor(0xAAAAAA).append(bold(RemixClientState.choiceSeconds + " с", 0xFFFF55)));
		} else {
			rows.add(plain("До следующей проверки", 0xAAAAAA));
		}

		// ширина по содержимому, но компактная
		int width = font.width(title) + font.width(time) + 22;
		for (Component row : rows) {
			width = Math.max(width, font.width(row) + 12);
		}
		width = Math.max(LEFT_MIN_WIDTH, Math.min(width, LEFT_MAX_WIDTH));

		int x = 4;
		int y = 4;
		int h = 5 + 11 + rows.size() * ROW + 5;
		panel(graphics, x, y, width, h, accent);

		graphics.text(font, title, x + 5, y + 5, WHITE, true);
		graphics.text(font, time, x + width - 5 - font.width(time), y + 5, WHITE, true);

		int rowY = y + 5 + 11;
		for (Component row : rows) {
			graphics.text(font, row, x + 5, rowY, WHITE, true);
			rowY += ROW;
		}
	}

	// ------------------------------------------------------------------ правая панель

	private static void drawRight(GuiGraphicsExtractor graphics, Font font) {
		List<String> names = RemixClientState.rankingNames;
		List<Integer> scores = RemixClientState.rankingScores;
		int count = Math.min(names.size(), scores.size());
		if (count == 0) {
			return;
		}

		String myName = Minecraft.getInstance().player != null ? Minecraft.getInstance().player.getName().getString() : "";

		int w = 80;
		for (int i = 0; i < count; i++) {
			int rowWidth = font.width((i + 1) + ". " + names.get(i)) + font.width(String.valueOf(scores.get(i))) + 22;
			w = Math.max(w, rowWidth);
		}
		w = Math.min(w, 160);

		int h = 5 + 11 + count * ROW + 5;
		int x = graphics.guiWidth() - w - 4;
		int y = 4;
		panel(graphics, x, y, w, h, PINK);

		graphics.text(font, bold("Рейтинг", 0xFFD700), x + 5, y + 5, WHITE, true);
		String hint = "очки";
		graphics.text(font, hint, x + w - 5 - font.width(hint), y + 5, GRAY, true);

		int rowY = y + 5 + 11;
		for (int i = 0; i < count; i++) {
			String name = names.get(i);
			int color = i == 0 ? GOLD : (name.equals(myName) ? CYAN : WHITE);
			String place = (i + 1) + ".";

			graphics.text(font, place, x + 5, rowY, GRAY, true);
			graphics.text(font, name, x + 5 + font.width("10.") + 2, rowY, color, true);

			String score = String.valueOf(scores.get(i));
			graphics.text(font, score, x + w - 5 - font.width(score), rowY, color, true);
			rowY += ROW;
		}
	}

	// ------------------------------------------------------------------ окно эффекта

	private static void drawPopup(GuiGraphicsExtractor graphics, Font font, long now) {
		long elapsed = now - RemixClientState.popupStartedMs;
		if (RemixClientState.popupStartedMs == 0 || elapsed < 0 || elapsed > RemixClientState.POPUP_DURATION_MS) {
			return;
		}
		RemixEffect effect = RemixEffects.byId(RemixClientState.popupEffectId);
		if (effect == null) {
			return;
		}

		int w = Math.min(300, graphics.guiWidth() - 20);
		List<String> descLines = wrap(font, effect.description(), w - 24);

		String subtitle;
		if (RemixClientState.popupLeader) {
			subtitle = "Вы выбрали этот эффект для остальных";
		} else if (RemixClientState.popupBy.equals("команда")) {
			subtitle = "Эффект включён командой";
		} else {
			subtitle = RemixClientState.popupBy + " наложил на вас эффект";
		}

		int h = 12 + 20 + 14 + 14 + descLines.size() * 10 + 10;
		int x = (graphics.guiWidth() - w) / 2;
		int y = Math.max(10, Math.min(96, graphics.guiHeight() - h - 60));
		int cx = graphics.guiWidth() / 2;
		int border = 0xFF000000 | effect.rgb();

		panel(graphics, x, y, w, h, border);

		// пунктирная полоска таймера под верхней рамкой
		double progress = 1.0 - (double) elapsed / RemixClientState.POPUP_DURATION_MS;
		int length = (int) ((w - 12) * progress);
		for (int dx = 0; dx < length; dx += 7) {
			graphics.fill(x + 6 + dx, y + 5, x + 6 + Math.min(dx + 4, length), y + 6, 0xCCFFFFFF);
		}

		// крупное название эффекта
		MutableComponent big = Component.literal(effect.name().toUpperCase(Locale.ROOT)).withColor(effect.rgb()).withStyle(ChatFormatting.BOLD);
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) cx, (float) (y + 12));
		graphics.pose().scale(2.0F, 2.0F);
		graphics.centeredText(font, big, 0, 0, WHITE);
		graphics.pose().popMatrix();

		int textY = y + 12 + 22;
		graphics.centeredText(font, subtitle, cx, textY, WHITE);
		textY += 14;
		graphics.centeredText(font, effect.typeLabel().toUpperCase(Locale.ROOT), cx, textY, effect.negative() ? RED : GREEN);
		textY += 14;
		for (String line : descLines) {
			graphics.centeredText(font, line, cx, textY, LIGHT);
			textY += 10;
		}
	}
}
