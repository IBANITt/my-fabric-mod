package com.remixmod;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.minecraft.resources.Identifier;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

public class RemixMod implements ModInitializer {
	public static final String MOD_ID = "remix";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}

	@Override
	public void onInitialize() {
		RemixConfig.load();
		RemixNet.register();
		RemixCommands.register();

		ServerLifecycleEvents.SERVER_STARTED.register(RemixGame::reset);
		ServerLifecycleEvents.SERVER_STOPPING.register(RemixGame::shutdown);
		ServerTickEvents.END_SERVER_TICK.register(RemixGame::tick);

		LOGGER.info("Remix loaded: use /remix in game");
	}
}
