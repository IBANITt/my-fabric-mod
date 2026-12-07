package com.remixmod.client;

import com.remixmod.RemixMod;
import com.remixmod.RemixNet;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

public class RemixClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(RemixNet.StatePayload.TYPE, (payload, context) -> {
			RemixClientState.secondsLeft = payload.secondsLeft();
			RemixClientState.paused = payload.paused();
			RemixClientState.phase = payload.phase();
			RemixClientState.effectId = payload.effectId();
			RemixClientState.byName = payload.byName();
			RemixClientState.choiceSeconds = payload.choiceSeconds();
			RemixClientState.updatedAtMs = System.currentTimeMillis();
		});

		ClientPlayNetworking.registerGlobalReceiver(RemixNet.RankingPayload.TYPE, (payload, context) -> {
			RemixClientState.rankingNames = payload.names();
			RemixClientState.rankingScores = payload.scores();
		});

		ClientPlayNetworking.registerGlobalReceiver(RemixNet.PopupPayload.TYPE, (payload, context) -> {
			RemixClientState.popupEffectId = payload.effectId();
			RemixClientState.popupBy = payload.byName();
			RemixClientState.popupLeader = payload.leader();
			RemixClientState.popupStartedMs = System.currentTimeMillis();
		});

		ClientPlayNetworking.registerGlobalReceiver(RemixNet.OpenChoicePayload.TYPE, (payload, context) -> {
			context.client().execute(() -> {
				if (payload.ids().isEmpty()) {
					EffectChoiceScreen.closeCurrent();
				} else {
					context.client().gui.setScreen(new EffectChoiceScreen(payload.ids()));
				}
			});
		});

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, RemixMod.id("hud"), RemixHud::extract);
	}
}
