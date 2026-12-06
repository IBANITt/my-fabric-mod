package com.remixmod.client;

import java.util.List;

/** Последние данные, пришедшие с сервера. Читаются HUD'ом. */
public final class RemixClientState {
	public static volatile int secondsLeft;
	public static volatile boolean paused;
	public static volatile String effectLine = "";
	public static volatile String effectDetail = "";
	public static volatile List<String> ranking = List.of();
	public static volatile long updatedAtMs;

	private RemixClientState() {
	}
}
