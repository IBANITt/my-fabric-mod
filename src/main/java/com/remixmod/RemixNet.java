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

	/** Сервер -> клиент: данные для HUD (таймер, эффект, рейтинг). */
	public record StatePayload(int secondsLeft, boolean paused, String effectLine, String effectDetail, List<String> ranking) implements CustomPacketPayload {
		public static final CustomPacketPayload.Type<StatePayload> TYPE = new CustomPacketPayload.Type<>(RemixMod.id("state"));
		public static final StreamCodec<RegistryFriendlyByteBuf, StatePayload> CODEC = StreamCodec.composite(
				ByteBufCodecs.VAR_INT, StatePayload::secondsLeft,
				ByteBufCodecs.BOOL, StatePayload::paused,
				ByteBufCodecs.STRING_UTF8, StatePayload::effectLine,
				ByteBufCodecs.STRING_UTF8, StatePayload::effectDetail,
				ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), StatePayload::ranking,
				StatePayload::new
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
		PayloadTypeRegistry.clientboundPlay().register(OpenChoicePayload.TYPE, OpenChoicePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(ChoosePayload.TYPE, ChoosePayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(ChoosePayload.TYPE, (payload, context) -> RemixGame.onChoose(context.player(), payload.id()));
	}
}
