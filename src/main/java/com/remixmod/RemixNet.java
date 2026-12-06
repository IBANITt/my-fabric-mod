package com.remixmod;

import java.util.List;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

/** Сетевые пакеты между сервером и клиентом. */
public final class RemixNet {
	private RemixNet() {
	}

	/**
	 * Сервер -> клиент: состояние для HUD.
	 * phase: 0 — эффекта нет, 1 — лидер выбирает эффект, 2 — эффект действует.
	 * byName: кто выбирает (phase 1) или кто выбрал (phase 2).
	 */
	public record StatePayload(int secondsLeft, boolean paused, int phase, String effectId, String byName, int choiceSeconds) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<StatePayload> TYPE = new CustomPacketPayload.Type<>(RemixMod.id("state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StatePayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, StatePayload::secondsLeft,
				ByteBufCodecs.BOOL, StatePayload::paused,
				ByteBufCodecs.VAR_INT, StatePayload::phase,
				ByteBufCodecs.STRING_UTF8, StatePayload::effectId,
				ByteBufCodecs.STRING_UTF8, StatePayload::byName,
				ByteBufCodecs.VAR_INT, StatePayload::choiceSeconds,
				StatePayload::new
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Сервер -> клиент: рейтинг (имена и очки, уже отсортированы по убыванию). */
	public record RankingPayload(List<String> names, List<Integer> scores) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<RankingPayload> TYPE = new CustomPacketPayload.Type<>(RemixMod.id("ranking"));
		public static final StreamCodec<RegistryFriendlyByteBuf, RankingPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), RankingPayload::names,
				ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), RankingPayload::scores,
				RankingPayload::new
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Сервер -> клиент: показать всплывающее окно с названием и описанием эффекта. */
	public record PopupPayload(String effectId, String byName, boolean leader) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<PopupPayload> TYPE = new CustomPacketPayload.Type<>(RemixMod.id("popup"));
		public static final StreamCodec<RegistryFriendlyByteBuf, PopupPayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, PopupPayload::effectId,
				ByteBufCodecs.STRING_UTF8, PopupPayload::byName,
				ByteBufCodecs.BOOL, PopupPayload::leader,
				PopupPayload::new
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Сервер -> клиент: открыть окно выбора эффекта (пустой список = закрыть окно). */
	public record OpenChoicePayload(List<String> ids) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<OpenChoicePayload> TYPE = new CustomPacketPayload.Type<>(RemixMod.id("open_choice"));
		public static final StreamCodec<RegistryFriendlyByteBuf, OpenChoicePayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), OpenChoicePayload::ids,
				OpenChoicePayload::new
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Клиент -> сервер: игрок выбрал эффект. */
	public record ChoosePayload(String id) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<ChoosePayload> TYPE = new CustomPacketPayload.Type<>(RemixMod.id("choose"));
		public static final StreamCodec<RegistryFriendlyByteBuf, ChoosePayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.STRING_UTF8, ChoosePayload::id,
				ChoosePayload::new
		);

		@Override
		public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void register() {
		PayloadTypeRegistry.clientboundPlay().register(StatePayload.TYPE, StatePayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RankingPayload.TYPE, RankingPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(PopupPayload.TYPE, PopupPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenChoicePayload.TYPE, OpenChoicePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChoosePayload.TYPE, ChoosePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ChoosePayload.TYPE, (payload, context) -> RemixGame.onChoose(context.player(), payload.id()));
	}
}
