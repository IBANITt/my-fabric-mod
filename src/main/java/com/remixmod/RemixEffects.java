package com.remixmod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.Blocks;

/** Набор негативных и раздражающих эффектов. */
public final class RemixEffects {
	private static final List<RemixEffect> ALL = new ArrayList<>();

	private static double[] around(Entity target, double min, double max) {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		double angle = random.nextDouble() * Math.PI * 2.0;
		double distance = min + random.nextDouble() * (max - min);
		return new double[] {target.getX() + Math.cos(angle) * distance, target.getZ() + Math.sin(angle) * distance};
	}

	static {
		ALL.add(new RemixEffect("blind", "Мигающая тьма", "Слепота накатывает почти каждую секунду", 0x6844A3, Items.INK_SAC, true)
				.behavior((target, second) -> RemixEffect.give(target, MobEffects.BLINDNESS, 35, 0)));

		ALL.add(new RemixEffect("snails", "Черепаший темп", "Скорость и добыча постоянно замедляются", 0x78B3A0, Items.SLIME_BALL, true)
				.potion(MobEffects.SLOWNESS, 2).potion(MobEffects.MINING_FATIGUE, 1));

		ALL.add(new RemixEffect("dizzy", "Карусель", "Тошнота регулярно сбивает ориентацию", 0xB5E61D, Items.FERMENTED_SPIDER_EYE, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) RemixEffect.give(target, MobEffects.NAUSEA, 45, 0);
				}));

		ALL.add(new RemixEffect("hungry", "Безумный голод", "Голод постоянно усиливается", 0xA0522D, Items.ROTTEN_FLESH, true)
				.potion(MobEffects.HUNGER, 3));

		ALL.add(new RemixEffect("stun", "Застывшие ноги", "Каждые две секунды движение резко замедляется", 0xC0392B, Items.CLOCK, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) RemixEffect.give(target, MobEffects.SLOWNESS, 35, 5);
				}));

		ALL.add(new RemixEffect("web", "Липкий пол", "Паутина появляется прямо под ногами", 0xDDDDDD, Items.COBWEB, true)
				.behavior((target, second) -> {
					if (second % 2 == 0 && RemixGame.trackedBlockCount() < 50 && target.level() instanceof ServerLevel level) {
						BlockPos pos = target.blockPosition();
						if (level.getBlockState(pos).isAir()) {
							level.setBlock(pos, Blocks.COBWEB.defaultBlockState(), 3);
							RemixGame.trackBlock(level, pos);
						}
					}
				}));

		ALL.add(new RemixEffect("vanishing_floor", "Исчезающий пол", "Небольшой участок пола под игроком пропадает на секунду и возвращается", 0xE74C3C, Items.STRUCTURE_VOID, true)
				.behavior((target, second) -> {
					if (second % 2 != 0 || !(target.level() instanceof ServerLevel level)) return;
					BlockPos feet = target.blockPosition();
					for (int dx = -1; dx <= 0; dx++) {
						for (int dz = -1; dz <= 0; dz++) {
							BlockPos pos = feet.below().offset(dx, 0, dz);
							var state = level.getBlockState(pos);
							if (!state.isAir() && state.getFluidState().isEmpty()
									&& !state.is(Blocks.BEDROCK) && !state.is(Blocks.BARRIER)
									&& !state.is(Blocks.END_PORTAL) && !state.is(Blocks.END_PORTAL_FRAME)
									&& level.getBlockEntity(pos) == null) {
								RemixGame.removeBlockTemporarily(level, pos, 20);
							}
						}
					}
				}));

		ALL.add(new RemixEffect("creeper_noise", "Крипер за спиной", "Рядом постоянно слышны звуки взведения крипера", 0x3D8B40, Items.CREEPER_HEAD, true)
				.behavior((target, second) -> {
					if (target.level() instanceof ServerLevel level) {
						level.playSound(null, target.blockPosition(), SoundEvents.CREEPER_PRIMED, SoundSource.HOSTILE, 0.8F, 0.65F + ThreadLocalRandom.current().nextFloat() * 0.7F);
					}
				}));

		ALL.add(new RemixEffect("storm", "Ложная гроза", "Молнии вспыхивают рядом каждые две секунды", 0xF9E26B, Items.LIGHTNING_ROD, true)
				.behavior((target, second) -> {
					if (second % 2 == 0 && target.level() instanceof ServerLevel level) {
						LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
						if (bolt != null) {
							double[] spot = around(target, 3.0, 5.0);
							bolt.setPos(spot[0], target.getY(), spot[1]);
							bolt.setVisualOnly(true);
							level.addFreshEntity(bolt);
						}
					}
				}));

		ALL.add(new RemixEffect("zombies", "Зомби-прессинг", "Зомби появляются рядом и преследуют цель", 0x2E8B57, Items.ZOMBIE_HEAD, true)
				.behavior((target, second) -> {
					if (second % 2 == 0 && RemixGame.spawnedCount() < 8 && target.level() instanceof ServerLevel level) {
						Entity zombie = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.TRIGGERED);
						if (zombie != null) {
							double[] spot = around(target, 5.0, 7.0);
							zombie.setPos(spot[0], target.getY() + 1.0, spot[1]);
							if (zombie instanceof Mob mob) mob.setTarget(target);
							level.addFreshEntity(zombie);
							RemixGame.track(zombie);
						}
					}
				}));

		ALL.add(new RemixEffect("fire", "Горячая картошка", "Игрок периодически загорается", 0xFF4500, Items.BLAZE_POWDER, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) target.setRemainingFireTicks(45);
				}));

		ALL.add(new RemixEffect("reach", "Короткие руки", "Радиус взаимодействия сильно уменьшен", 0xE67E22, Items.STICK, true)
				.attribute(Attributes.BLOCK_INTERACTION_RANGE, -2.5)
				.attribute(Attributes.ENTITY_INTERACTION_RANGE, -1.5));

		ALL.add(new RemixEffect("fragile", "Хрупкость", "Максимум здоровья заметно уменьшен", 0xFF6B81, Items.GLASS, true)
				.attribute(Attributes.MAX_HEALTH, -10.0));

		ALL.add(new RemixEffect("freeze", "Ледяной сбой", "Персонажа регулярно сковывает холод", 0x74D7F7, Items.POWDER_SNOW_BUCKET, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) target.setTicksFrozen(100);
				}));
	}

	private RemixEffects() {}

	public static List<RemixEffect> all() {
		return Collections.unmodifiableList(ALL);
	}

	public static RemixEffect byId(String id) {
		for (RemixEffect effect : ALL) if (effect.id().equals(id)) return effect;
		return null;
	}

	public static List<RemixEffect> pick(int count, RemixEffect exclude) {
		List<RemixEffect> choices = new ArrayList<>(ALL);
		choices.remove(exclude);
		Collections.shuffle(choices);
		return new ArrayList<>(choices.subList(0, Math.min(count, choices.size())));
	}
}
