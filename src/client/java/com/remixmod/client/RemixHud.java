package com.remixmod.client;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Слева сверху: таймер и эффект. Справа сверху: рейтинг. */
public final class RemixHud {
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFAAAAAA;
	private static final int GOLD = 0xFFFFD700;
	private static final int YELLOW = 0xFFFFFF55;
	private static final int BACKGROUND = 0x66000000;

	private RemixHud() {
	}

	private static String formatTime(int seconds) {
		int clamped = Math.max(seconds, 0);
		return String.format("%02d:%02d", clamped / 60, clamped % 60);
	}

	public static void extract(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
		long age = System.currentTimeMillis() - RemixClientState.updatedAtMs;
		if (RemixClientState.updatedAtMs == 0 || age > 5000) {
			return;
		}

		Font font = Minecraft.getInstance().font;
		int lineHeight = font.lineHeight + 2;

		// --- слева сверху: таймер и эффект
		int left = RemixClientState.paused
				? RemixClientState.secondsLeft
				: RemixClientState.secondsLeft - (int) (age / 1000);
		String timer = (RemixClientState.paused ? "Таймер на паузе: " : "Проверка через: ") + formatTime(left);

		List<String> leftLines = new ArrayList<>();
		List<Integer> leftColors = new ArrayList<>();
		leftLines.add(timer);
		leftColors.add(WHITE);
		leftLines.add(RemixClientState.effectLine);
		leftColors.add(YELLOW);
		if (!RemixClientState.effectDetail.isEmpty()) {
			leftLines.add(RemixClientState.effectDetail);
			leftColors.add(GRAY);
		}

		int leftWidth = 0;
		for (String line : leftLines) {
			leftWidth = Math.max(leftWidth, font.width(line));
		}
		graphics.fill(2, 2, 2 + leftWidth + 6, 2 + leftLines.size() * lineHeight + 4, BACKGROUND);
		for (int i = 0; i < leftLines.size(); i++) {
			graphics.text(font, leftLines.get(i), 5, 5 + i * lineHeight, leftColors.get(i), true);
		}

		// --- справа сверху: рейтинг
		List<String> rightLines = new ArrayList<>();
		rightLines.add("Рейтинг");
		rightLines.addAll(RemixClientState.ranking);

		int rightWidth = 0;
		for (String line : rightLines) {
			rightWidth = Math.max(rightWidth, font.width(line));
		}
		int boxRight = graphics.guiWidth() - 2;
		int boxLeft = boxRight - rightWidth - 6;
		graphics.fill(boxLeft, 2, boxRight, 2 + rightLines.size() * lineHeight + 4, BACKGROUND);
		for (int i = 0; i < rightLines.size(); i++) {
			int color = i == 0 ? YELLOW : (i == 1 ? GOLD : WHITE);
			graphics.text(font, rightLines.get(i), boxLeft + 3, 5 + i * lineHeight, color, true);
		}
	}
}
