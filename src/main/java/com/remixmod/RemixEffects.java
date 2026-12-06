package com.remixmod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Список всех эффектов. Чтобы добавить свой — добавьте блок в static-инициализатор.
 * Параметры: id, название, описание, цвет 0xRRGGBB, предмет-иконка, negative (true — негативный).
 */
public final class RemixEffects {
	private static final List<RemixEffect> ALL = new ArrayList<>();

	private static final SoundEvent[] SPOOKY_SOUNDS = {
			SoundEvents.CREEPER_PRIMED,
			SoundEvents.ENDERMAN_STARE,
			SoundEvents.GHAST_SCREAM,
			SoundEvents.ZOMBIE_AMBIENT,
			SoundEvents.SPIDER_AMBIENT
	};

	/** Случайная точка на расстоянии от min до max блоков вокруг сущности. */
	private static double[] around(Entity target, double min, double max) {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		double angle = random.nextDouble() * Math.PI * 2.0;
		double distance = min + random.nextDouble() * (max - min);
		return new double[] {target.getX() + Math.cos(angle) * distance, target.getZ() + Math.sin(angle) * distance};
	}

	static {
		// ------------------------------------------------------------ НЕГАТИВНЫЕ

		ALL.add(new RemixEffect("blind", "Слепцы", "Каждые 40 секунд мир гаснет на 6 секунд", 0x9B59B6, Items.INK_SAC, true)
				.behavior((target, second) -> {
					if (second % 40 == 5) {
						RemixEffect.give(target, MobEffects.BLINDNESS, 120, 0);
					}
				}));

		ALL.add(new RemixEffect("poison", "Отравленные", "Каждые 30 секунд яд отнимает здоровье", 0x6AB04C, Items.SPIDER_EYE, true)
				.behavior((target, second) -> {
					if (second % 30 == 3) {
						RemixEffect.give(target, MobEffects.POISON, 160, 0);
					}
				}));

		ALL.add(new RemixEffect("weak", "Слабаки", "Слабые удары и очень медленная добыча", 0x95A5A6, Items.WOODEN_SWORD, true)
				.potion(MobEffects.WEAKNESS, 1)
				.potion(MobEffects.MINING_FATIGUE, 0));

		ALL.add(new RemixEffect("fragile", "Хрупкие", "Максимум здоровья уменьшен вдвое", 0xFF6B81, Items.GLASS, true)
				.attribute(Attributes.MAX_HEALTH, -10.0));

		ALL.add(new RemixEffect("reach", "Короткие руки", "Достать можно только то, что совсем рядом", 0xE67E22, Items.STICK, true)
				.attribute(Attributes.BLOCK_INTERACTION_RANGE, -2.5)
				.attribute(Attributes.ENTITY_INTERACTION_RANGE, -1.5));

		ALL.add(new RemixEffect("hungry", "Вечный голод", "Еда исчезает прямо на глазах", 0xA0522D, Items.ROTTEN_FLESH, true)
				.potion(MobEffects.HUNGER, 5));

		ALL.add(new RemixEffect("dark", "Тёмные времена", "Мир тонет во тьме и пульсирует", 0x6C5CE7, Items.COAL, true)
				.potion(MobEffects.DARKNESS, 0));

		ALL.add(new RemixEffect("snails", "Улитки", "Медленно ходят и еле копают", 0x78B3A0, Items.SLIME_BALL, true)
				.potion(MobEffects.SLOWNESS, 2)
				.potion(MobEffects.MINING_FATIGUE, 1));

		ALL.add(new RemixEffect("freeze", "Мерзлота", "Периодически тело сковывает лёд и отнимает здоровье", 0x74D7F7, Items.POWDER_SNOW_BUCKET, true)
				.behavior((target, second) -> {
					if (second % 30 < 8) {
						target.setTicksFrozen(200);
					}
				}));

		ALL.add(new RemixEffect("storm", "Гроза", "Молнии бьют рядом, от грома кружится голова", 0xF9E26B, Items.LIGHTNING_ROD, true)
				.behavior((target, second) -> {
					if (second % 15 == 0 && target.level() instanceof ServerLevel level) {
						LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
						if (bolt != null) {
							double[] spot = around(target, 6.0, 10.0);
							bolt.setPos(spot[0], target.getY(), spot[1]);
							bolt.setVisualOnly(true);
							level.addFreshEntity(bolt);
							RemixEffect.give(target, MobEffects.SLOWNESS, 30, 3);
							RemixEffect.give(target, MobEffects.NAUSEA, 100, 0);
						}
					}
				}));

		ALL.add(new RemixEffect("web", "Паутина", "Под ногами появляется липкая паутина", 0xDDDDDD, Items.COBWEB, true)
				.behavior((target, second) -> {
					if (second % 20 == 5 && RemixGame.trackedBlockCount() < 40 && target.level() instanceof ServerLevel level) {
						BlockPos pos = target.blockPosition();
						if (level.getBlockState(pos).isAir()) {
							level.setBlock(pos, Blocks.COBWEB.defaultBlockState(), 3);
							RemixGame.trackBlock(level, pos);
						}
					}
				}));

		ALL.add(new RemixEffect("zombies", "Зомби-осада", "Зомби приходят и преследуют вас", 0x2E8B57, Items.ZOMBIE_HEAD, true)
				.behavior((target, second) -> {
					if (second % 30 == 10 && RemixGame.spawnedCount() < 6 && target.level() instanceof ServerLevel level) {
						Entity zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
						if (zombie != null) {
							double[] spot = around(target, 8.0, 11.0);
							zombie.setPos(spot[0], target.getY() + 1.0, spot[1]);
							if (zombie instanceof Mob mob) {
								mob.setTarget(target);
							}
							level.addFreshEntity(zombie);
							RemixGame.track(zombie);
						}
					}
				}));

		ALL.add(new RemixEffect("stun", "Оцепенение", "Время от времени ноги перестают слушаться", 0xC0392B, Items.CLOCK, true)
				.behavior((target, second) -> {
					if (second % 30 == 12) {
						RemixEffect.give(target, MobEffects.SLOWNESS, 40, 6);
						RemixEffect.give(target, MobEffects.MINING_FATIGUE, 40, 3);
					}
				}));

		ALL.add(new RemixEffect("fire", "Горячие пятки", "Земля под ногами время от времени вспыхивает", 0xFF4500, Items.BLAZE_POWDER, true)
				.behavior((target, second) -> {
					if (second % 25 == 0) {
						target.setRemainingFireTicks(60);
					}
				}));

		ALL.add(new RemixEffect("dizzy", "Качка", "Мир плывёт перед глазами", 0xB5E61D, Items.FERMENTED_SPIDER_EYE, true)
				.potion(MobEffects.NAUSEA, 0));

		ALL.add(new RemixEffect("spooky", "Мурашки", "За спиной раздаются жуткие звуки", 0x5E3B8F, Items.SOUL_LANTERN, true)
				.behavior((target, second) -> {
					ThreadLocalRandom random = ThreadLocalRandom.current();
					if (random.nextInt(100) < 12) {
						Level level = target.level();
						double[] spot = around(target, 1.0, 5.0);
						SoundEvent sound = SPOOKY_SOUNDS[random.nextInt(SPOOKY_SOUNDS.length)];
						level.playSound(null, spot[0], target.getY(), spot[1], sound, SoundSource.HOSTILE, 1.0F, 0.8F + random.nextFloat() * 0.4F);
					}
				}));

		// ------------------------------------------------------------ ВЕСЁЛЫЕ

		ALL.add(new RemixEffect("bunny", "Кролики", "Огромные прыжки", 0xFFC0CB, Items.RABBIT_FOOT, false)
				.potion(MobEffects.JUMP_BOOST, 4));

		ALL.add(new RemixEffect("sprinters", "Спринтеры", "Бегают и копают как угорелые", 0xFFD54F, Items.SUGAR, false)
				.potion(MobEffects.SPEED, 4)
				.potion(MobEffects.HASTE, 2));

		ALL.add(new RemixEffect("moon", "Лунная гравитация", "Высокие прыжки и плавное падение", 0xCFD8DC, Items.FEATHER, false)
				.potion(MobEffects.JUMP_BOOST, 2)
				.potion(MobEffects.SLOW_FALLING, 0));

		ALL.add(new RemixEffect("tiny", "Малыши", "Уменьшены почти в три раза", 0x4FC3F7, Items.WHEAT_SEEDS, false)
				.attribute(Attributes.SCALE, -0.65));

		ALL.add(new RemixEffect("giants", "Великаны", "Огромные, с трудом влезают в двери", 0xA1887F, Items.IRON_BLOCK, false)
				.attribute(Attributes.SCALE, 0.8));

		ALL.add(new RemixEffect("ghosts", "Призраки", "Игроки стали невидимыми", 0xE1F5FE, Items.PHANTOM_MEMBRANE, false)
				.potion(MobEffects.INVISIBILITY, 0));

		ALL.add(new RemixEffect("balloons", "Воздушные шарики", "Время от времени взлетают в небо", 0xFF80AB, Items.FIREWORK_ROCKET, false)
				.behavior((target, second) -> {
					if (second % 25 == 0) {
						RemixEffect.give(target, MobEffects.LEVITATION, 50, 0);
						RemixEffect.give(target, MobEffects.SLOW_FALLING, 200, 0);
					}
				}));

		ALL.add(new RemixEffect("chickens", "Куриный дождь", "С неба падают куры", 0xFFEB3B, Items.EGG, false)
				.behavior((target, second) -> {
					if (second % 12 == 0 && RemixGame.spawnedCount() < 15 && target.level() instanceof ServerLevel level) {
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

	/**
	 * Выбирает count случайных разных эффектов, по возможности не повторяя exclude.
	 * Негативных эффектов предлагается больше, чем весёлых.
	 */
	public static List<RemixEffect> pick(int count, RemixEffect exclude) {
		List<RemixEffect> negative = new ArrayList<>();
		List<RemixEffect> funny = new ArrayList<>();
		for (RemixEffect effect : ALL) {
			if (effect == exclude) {
				continue;
			}
			(effect.negative() ? negative : funny).add(effect);
		}
		Collections.shuffle(negative);
		Collections.shuffle(funny);

		// примерно две трети окна — негативные эффекты, остальное — весёлые
		int negativeCount = Math.min(negative.size(), Math.max(1, (count * 2 + 2) / 3));
		List<RemixEffect> result = new ArrayList<>(negative.subList(0, negativeCount));
		for (RemixEffect effect : funny) {
			if (result.size() >= count) {
				break;
			}
			result.add(effect);
		}
		for (RemixEffect effect : negative.subList(negativeCount, negative.size())) {
			if (result.size() >= count) {
				break;
			}
			result.add(effect);
		}
		Collections.shuffle(result);
		return result;
	}
}
