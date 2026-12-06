package com.remixmod.client;

import java.util.List;

/** Последние данные, пришедшие с сервера. Читаются HUD'ом. */
public final class RemixClientState {
	/** Сколько миллисекунд показывается всплывающее окно эффекта. */
	public static final long POPUP_DURATION_MS = 7000;

	public static volatile int secondsLeft;
	public static volatile boolean paused;
	/** 0 — эффекта нет, 1 — лидер выбирает эффект, 2 — эффект действует. */
	public static volatile int phase;
	public static volatile String effectId = "";
	public static volatile String byName = "";
	public static volatile int choiceSeconds;
	public static volatile long updatedAtMs;

	public static volatile List<String> rankingNames = List.of();
	public static volatile List<Integer> rankingScores = List.of();

	public static volatile String popupEffectId = "";
	public static volatile String popupBy = "";
	public static volatile boolean popupLeader;
	public static volatile long popupStartedMs;

	private RemixClientState() {
	}
}
