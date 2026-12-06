package com.remixmod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** Список всех забавных эффектов. Чтобы добавить свой — добавьте строку в static-блок. */
public final class RemixEffects {
	private static final List<RemixEffect> ALL = new ArrayList<>();

	private static final SoundEvent[] SPOOKY_SOUNDS = {
			SoundEvents.CREEPER_PRIMED,
			SoundEvents.ENDERMAN_STARE,
			SoundEvents.GHAST_SCREAM,
			SoundEvents.ZOMBIE_AMBIENT,
			SoundEvents.SPIDER_AMBIENT
	};

	static {
		ALL.add(new RemixEffect("bunny", "Кролики", "Огромные прыжки")
				.potion(MobEffects.JUMP_BOOST, 4));

		ALL.add(new RemixEffect("snails", "Улитки", "Медленные и вязкие, копают еле-еле")
				.potion(MobEffects.SLOWNESS, 2)
				.potion(MobEffects.MINING_FATIGUE, 1));

		ALL.add(new RemixEffect("sprinters", "Спринтеры", "Бегают и копают как угорелые")
				.potion(MobEffects.SPEED, 4)
				.potion(MobEffects.HASTE, 2));

		ALL.add(new RemixEffect("dizzy", "Качка", "Мир плывёт перед глазами")
				.potion(MobEffects.NAUSEA, 0));

		ALL.add(new RemixEffect("glow", "Светлячки", "Все светятся и видны сквозь стены")
				.potion(MobEffects.GLOWING, 0));

		ALL.add(new RemixEffect("ghosts", "Призраки", "Игроки стали невидимыми")
				.potion(MobEffects.INVISIBILITY, 0));

		ALL.add(new RemixEffect("tiny", "Малыши", "Уменьшены почти в три раза")
				.attribute(Attributes.SCALE, -0.65));

		ALL.add(new RemixEffect("giants", "Великаны", "Огромные, с трудом влезают в двери")
				.attribute(Attributes.SCALE, 0.8));

		ALL.add(new RemixEffect("moon", "Лунная гравитация", "Высокие прыжки и плавное падение")
				.potion(MobEffects.JUMP_BOOST, 2)
				.potion(MobEffects.SLOW_FALLING, 0));

		ALL.add(new RemixEffect("hungry", "Вечный голод", "Еда исчезает прямо на глазах")
				.potion(MobEffects.HUNGER, 5));

		ALL.add(new RemixEffect("dark", "Тёмные времена", "Свет пульсирует во мгле")
				.potion(MobEffects.DARKNESS, 0));

		ALL.add(new RemixEffect("balloons", "Воздушные шарики", "Время от времени взлетают в небо")
				.behavior((target, second) -> {
					if (second % 25 == 0) {
						target.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 50, 0, false, false, true));
						target.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false, true));
					}
				}));

		ALL.add(new RemixEffect("spooky", "Мурашки", "За спиной раздаются жуткие звуки")
				.behavior((target, second) -> {
					ThreadLocalRandom random = ThreadLocalRandom.current();
					if (random.nextInt(100) < 12) {
						Level level = target.level();
						double x = target.getX() + random.nextInt(-4, 5);
						double z = target.getZ() + random.nextInt(-4, 5);
						SoundEvent sound = SPOOKY_SOUNDS[random.nextInt(SPOOKY_SOUNDS.length)];
						level.playSound(null, x, target.getY(), z, sound, SoundSource.HOSTILE, 1.0F, 0.8F + random.nextFloat() * 0.4F);
					}
				}));

		ALL.add(new RemixEffect("chickens", "Куриный дождь", "С неба падают куры")
				.behavior((target, second) -> {
					if (second % 12 == 0 && target.level() instanceof ServerLevel level && RemixGame.spawnedCount() < 15) {
						Entity chicken = EntityTypes.CHICKEN.create(level, EntitySpawnReason.TRIGGERED);
						if (chicken != null) {
							chicken.setPos(target.getX(), target.getY() + 4.0, target.getZ());
							level.addFreshEntity(chicken);
							RemixGame.track(chicken);
						}
					}
				}));
	}

	private RemixEffects() {
	}

	public static List<RemixEffect> all() {
		return Collections.unmodifiableList(ALL);
	}

	public static RemixEffect byId(String id) {
		for (RemixEffect effect : ALL) {
			if (effect.id().equals(id)) {
				return effect;
			}
		}
		return null;
	}

	/** Выбирает count случайных разных эффектов, по возможности не повторяя exclude. */
	public static List<RemixEffect> pick(int count, RemixEffect exclude) {
		List<RemixEffect> pool = new ArrayList<>(ALL);
		if (exclude != null && pool.size() > count) {
			pool.remove(exclude);
		}
		Collections.shuffle(pool);
		return new ArrayList<>(pool.subList(0, Math.min(count, pool.size())));
	}
}
