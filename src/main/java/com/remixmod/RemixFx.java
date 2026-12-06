package com.remixmod;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;

/** Частицы и звуки при выборе лидера и при наложении эффекта. */
public final class RemixFx {
	private RemixFx() {
	}

	/** Праздничный взрыв частиц вокруг лидера. */
	public static void leaderBurst(Entity entity) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}

		double x = entity.getX();
		double y = entity.getY() + 1.0;
		double z = entity.getZ();

		level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, x, y, z, 70, 0.5, 0.9, 0.5, 0.5);
		level.sendParticles(ParticleTypes.END_ROD, x, y + 0.5, z, 40, 0.4, 1.0, 0.4, 0.08);
		level.playSound(null, x, y, z, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 1.0F, 1.0F);
	}

	/** Частицы вокруг тех, на кого наложили эффект. */
	public static void victimBurst(Entity entity, boolean negative) {
		if (!(entity.level() instanceof ServerLevel level)) {
			return;
		}

		double x = entity.getX();
		double y = entity.getY() + 1.0;
		double z = entity.getZ();

		if (negative) {
			level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y, z, 40, 0.5, 0.8, 0.5, 0.05);
			level.sendParticles(ParticleTypes.ANGRY_VILLAGER, x, y + 0.8, z, 10, 0.5, 0.4, 0.5, 0.0);
			level.sendParticles(ParticleTypes.SOUL, x, y, z, 20, 0.5, 0.9, 0.5, 0.05);
			level.playSound(null, x, y, z, SoundEvents.WITHER_AMBIENT, SoundSource.PLAYERS, 0.8F, 1.0F);
		} else {
			level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x, y, z, 30, 0.5, 0.9, 0.5, 0.0);
			level.sendParticles(ParticleTypes.FIREWORK, x, y, z, 30, 0.4, 0.8, 0.4, 0.1);
			level.playSound(null, x, y, z, SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8F, 1.0F);
		}
	}
}
