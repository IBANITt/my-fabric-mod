package com.remixmod.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.remixmod.RemixEffect;
import com.remixmod.RemixEffects;
import com.remixmod.RemixNet;

import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/**
 * Окно выбора эффекта в виде сундука 9x3.
 * Каждый эффект — отдельный предмет. Наведите курсор, чтобы увидеть название и описание, кликните, чтобы выбрать.
 */
public class EffectChoiceScreen extends Screen {
	private static final int PANEL_WIDTH = 176;
	private static final int PANEL_HEIGHT = 79;
	private static final int SLOT = 18;

	private static EffectChoiceScreen current;

	private final List<String> ids;

	public EffectChoiceScreen(List<String> ids) {
		super(Component.literal("Выбор эффекта"));
		this.ids = ids;
	}

	@Override
	protected void init() {
		current = this;
		// Реальные GUI-кнопки находятся поверх слотов. Их фон перекрывается
		// отрисовкой сундука, но обработка клика остаётся стандартной для Minecraft.
		for (int i = 0; i < ids.size(); i++) {
			final int index = i;
			addRenderableWidget(Button.builder(Component.empty(), button -> choose(index))
					.bounds(slotX(i), slotY(), SLOT, SLOT)
					.build());
		}
	}

	private void choose(int index) {
		if (index < 0 || index >= ids.size()) return;
		ClientPlayNetworking.send(new RemixNet.ChoosePayload(ids.get(index)));
		onClose();
	}

	private int panelLeft() {
		return (this.width - PANEL_WIDTH) / 2;
	}

	private int panelTop() {
		return (this.height - PANEL_HEIGHT) / 2;
	}

	/** Колонка слота (0-8) для i-го эффекта: эффекты стоят в средней строке через один слот. */
	private int columnOf(int index) {
		int count = ids.size();
		int start = (9 - (2 * count - 1)) / 2;
		return start + index * 2;
	}

	private int slotX(int index) {
		return panelLeft() + 8 + columnOf(index) * SLOT;
	}

	private int slotY() {
		return panelTop() + 18 + SLOT;
	}

	private int slotAt(double mouseX, double mouseY) {
		for (int i = 0; i < ids.size(); i++) {
			int x = slotX(i);
			int y = slotY();
			if (mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT) {
				return i;
			}
		}
		return -1;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);

		int left = panelLeft();
		int top = panelTop();

		// --- рамка и фон, как у сундука
		graphics.fill(left, top, left + PANEL_WIDTH, top + PANEL_HEIGHT, 0xFF000000);
		graphics.fill(left + 1, top + 1, left + PANEL_WIDTH - 1, top + PANEL_HEIGHT - 1, 0xFFFFFFFF);
		graphics.fill(left + 3, top + 3, left + PANEL_WIDTH - 1, top + PANEL_HEIGHT - 1, 0xFF555555);
		graphics.fill(left + 3, top + 3, left + PANEL_WIDTH - 3, top + PANEL_HEIGHT - 3, 0xFFC6C6C6);

		graphics.text(this.font, "Выберите эффект для остальных", left + 8, top + 6, 0xFF404040, false);

		// --- сетка слотов 9x3
		for (int row = 0; row < 3; row++) {
			for (int col = 0; col < 9; col++) {
				int x = left + 8 + col * SLOT;
				int y = top + 18 + row * SLOT;
				graphics.fill(x, y, x + SLOT, y + SLOT, 0xFF8B8B8B);
				graphics.fill(x, y, x + SLOT - 1, y + 1, 0xFF373737);
				graphics.fill(x, y, x + 1, y + SLOT - 1, 0xFF373737);
				graphics.fill(x + 1, y + SLOT - 1, x + SLOT, y + SLOT, 0xFFFFFFFF);
				graphics.fill(x + SLOT - 1, y + 1, x + SLOT, y + SLOT, 0xFFFFFFFF);
			}
		}

		// --- предметы-эффекты
		int hovered = slotAt(mouseX, mouseY);
		for (int i = 0; i < ids.size(); i++) {
			RemixEffect effect = RemixEffects.byId(ids.get(i));
			if (effect == null) {
				continue;
			}
			int x = slotX(i);
			int y = slotY();

			// цветная подложка под предметом — цвет эффекта
			graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x66000000 | effect.rgb());
			graphics.item(new ItemStack(effect.icon()), x + 1, y + 1);

			if (i == hovered) {
				graphics.fill(x + 1, y + 1, x + SLOT - 1, y + SLOT - 1, 0x80FFFFFF);
			}
		}

		// --- подсказка при наведении: название и описание
		if (hovered >= 0) {
			RemixEffect effect = RemixEffects.byId(ids.get(hovered));
			if (effect != null) {
				List<Component> lines = new ArrayList<>();
				lines.add(effect.coloredName());
				lines.add(Component.literal(effect.description()).withStyle(ChatFormatting.GRAY));
				lines.add(Component.literal(effect.typeLabel()).withColor(effect.negative() ? 0xFF5555 : 0x55FF55));
				graphics.setTooltipForNextFrame(this.font, lines, Optional.empty(), mouseX, mouseY);
			}
		}

		graphics.centeredText(this.font, "Наведите на предмет, чтобы прочитать описание. Клик — выбрать.", this.width / 2, top + PANEL_HEIGHT + 8, 0xFFFFFFFF);
	}

	@Override
	public void onClose() {
		if (current == this) {
			current = null;
		}
		super.onClose();
	}

	public static void closeCurrent() {
		if (current != null) {
			current.onClose();
		}
	}
}
