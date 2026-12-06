package com.remixmod.client;

import java.util.List;

import com.remixmod.RemixEffect;
import com.remixmod.RemixEffects;
import com.remixmod.RemixNet;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

/** Окно, в котором лидер выбирает один из случайных эффектов. */
public class EffectChoiceScreen extends Screen {
	private static EffectChoiceScreen current;

	private final List<String> ids;

	public EffectChoiceScreen(List<String> ids) {
		super(Component.literal("Выбор эффекта"));
		this.ids = ids;
	}

	@Override
	protected void init() {
		current = this;

		int buttonWidth = 240;
		int x = this.width / 2 - buttonWidth / 2;
		int y = this.height / 2 - 40;

		for (int i = 0; i < ids.size(); i++) {
			RemixEffect effect = RemixEffects.byId(ids.get(i));
			if (effect == null) {
				continue;
			}

			String id = effect.id();
			Button button = Button.builder(Component.literal(effect.name()), (btn) -> {
				ClientPlayNetworking.send(new RemixNet.ChoosePayload(id));
				this.onClose();
			}).bounds(x, y + i * 44, buttonWidth, 20).build();
			this.addRenderableWidget(button);
		}
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);

		graphics.centeredText(this.font, "Вы лидер! Выберите эффект для остальных", this.width / 2, this.height / 2 - 70, 0xFFFFD700);

		int y = this.height / 2 - 40;
		for (int i = 0; i < ids.size(); i++) {
			RemixEffect effect = RemixEffects.byId(ids.get(i));
			if (effect != null) {
				graphics.centeredText(this.font, effect.description(), this.width / 2, y + i * 44 + 24, 0xFFAAAAAA);
			}
		}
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
