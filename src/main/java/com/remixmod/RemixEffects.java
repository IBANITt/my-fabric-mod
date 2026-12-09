package com.remixmod;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

/**
 * Список всех эффектов. Чтобы добавить свой — добавьте блок в static-инициализатор.
 * Параметры: id, название, описание, цвет 0xRRGGBB, предмет-иконка, negative (true — негативный).
 * Поведение (behavior) вызывается раз в секунду: second % 1 — каждую секунду, second % 2 == 0 — раз в 2 секунды.
 */
public final class RemixEffects {
	private static final List<RemixEffect> ALL = new ArrayList<>();

	private static final SoundEvent[] LOUD_SOUNDS = {
			SoundEvents.CREEPER_PRIMED,
			SoundEvents.ENDERMAN_SCREAM,
			SoundEvents.GHAST_SCREAM,
			SoundEvents.ANVIL_LAND,
			SoundEvents.GLASS_BREAK,
			SoundEvents.BELL_BLOCK,
			SoundEvents.TNT_PRIMED,
			SoundEvents.PHANTOM_SWOOP,
			SoundEvents.WARDEN_NEARBY_CLOSEST,
			SoundEvents.ZOMBIE_AMBIENT
	};

	/** Телепорт «с сохранением координат и скорости»: меняется только поворот камеры. */
	private static final Set<Relative> KEEP_POSITION = Relative.union(Set.of(Relative.X, Relative.Y, Relative.Z), Relative.DELTA);

	/** Случайная точка на расстоянии от min до max блоков вокруг сущности (x, z). */
	private static double[] around(Entity target, double min, double max) {
		ThreadLocalRandom random = ThreadLocalRandom.current();
		double angle = random.nextDouble() * Math.PI * 2.0;
		double distance = min + random.nextDouble() * (max - min);
		return new double[] {target.getX() + Math.cos(angle) * distance, target.getZ() + Math.sin(angle) * distance};
	}

	/** Резкий рывок в случайную сторону на distance блоков (если там свободно). */
	private static void shove(Entity target, double distance) {
		if (!(target.level() instanceof ServerLevel level)) {
			return;
		}
		double angle = ThreadLocalRandom.current().nextDouble() * Math.PI * 2.0;
		double x = target.getX() + Math.cos(angle) * distance;
		double z = target.getZ() + Math.sin(angle) * distance;
		BlockPos pos = BlockPos.containing(x, target.getY(), z);
		if (isAir(level, pos) && isAir(level, pos.above())) {
			target.teleportTo(x, target.getY(), z);
		}
	}

	/** Убирает блоки под ногами: квадрат radius вокруг, layers слоёв вниз. Блоки вернутся через lifetime секунд. */
	private static void vanishUnder(Entity target, int radius, int layers, int lifetime) {
		if (!(target.level() instanceof ServerLevel level)) {
			return;
		}
		BlockPos feet = target.blockPosition();
		for (int dy = 0; dy < layers; dy++) {
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					RemixGame.vanishBlock(level, feet.offset(dx, -dy, dz), lifetime);
				}
			}
		}
	}

	/** Спавнит моба из списка на расстоянии от цели и натравливает на неё. */
	private static void spawnHostile(LivingEntity target, EntityType<?>[] types, int cap, double min, double max, double dy) {
		if (RemixGame.spawnedCount() >= cap || !(target.level() instanceof ServerLevel level)) {
			return;
		}
		EntityType<?> type = types[ThreadLocalRandom.current().nextInt(types.length)];
		Entity entity = type.create(level, EntitySpawnReason.TRIGGERED);
		if (entity == null) {
			return;
		}
		double[] spot = around(target, min, max);
		entity.setPos(spot[0], target.getY() + dy, spot[1]);
		if (entity instanceof Mob mob) {
			mob.setTarget(target);
		}
		level.addFreshEntity(entity);
		RemixGame.track(entity);
	}

	private static boolean isAir(Level level, BlockPos pos) {
		return level.getBlockState(pos).isAir();
	}

	static {
		// ============================================================ ЗЕМЛЯ УХОДИТ ИЗ-ПОД НОГ

		ALL.add(new RemixEffect("crumble", "Рассыпающийся пол", "Блок под ногами исчезает каждую секунду. Стоять на месте нельзя!", 0xD2B48C, Items.SAND, true)
				.behavior((target, second) -> vanishUnder(target, 1, 1, 8)));

		ALL.add(new RemixEffect("chunk", "Пропавший чанк", "Каждые 2 секунды под вами исчезает огромный кусок земли 7x7", 0x8B5A2B, Items.DIRT, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) {
						vanishUnder(target, 3, 2, 14);
					}
				}));

		ALL.add(new RemixEffect("abyss", "Бездна", "Каждые 2 секунды под вами вырывается шахта глубиной 5 блоков", 0x2C1A4D, Items.ENDER_EYE, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) {
						vanishUnder(target, 1, 5, 12);
					}
				}));

		ALL.add(new RemixEffect("web", "Липкий ад", "Каждые 2 секунды вас заматывает паутиной по ноги и голову", 0xDDDDDD, Items.COBWEB, true)
				.behavior((target, second) -> {
					if (second % 2 == 0 && target.level() instanceof ServerLevel level) {
						BlockPos feet = target.blockPosition();
						RemixGame.placeTemporary(level, feet, Blocks.COBWEB.defaultBlockState(), 8);
						RemixGame.placeTemporary(level, feet.above(), Blocks.COBWEB.defaultBlockState(), 8);
					}
				}));

		// ============================================================ ТОЛЧКИ И ПОЛЁТЫ

		ALL.add(new RemixEffect("catapult", "Катапульта", "Каждые 2 секунды вас подбрасывает в небо", 0x7ED957, Items.SLIME_BLOCK, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) {
						RemixEffect.give(target, MobEffects.LEVITATION, 14, 7);
					}
				}));

		ALL.add(new RemixEffect("shove", "Тычки", "Каждую секунду кто-то невидимый сильно толкает вас", 0xE67E22, Items.IRON_BOOTS, true)
				.behavior((target, second) -> shove(target, 2.0)));

		ALL.add(new RemixEffect("spin", "Вертушка", "Каждую секунду камера резко разворачивается в случайную сторону", 0x00BCD4, Items.COMPASS, true)
				.behavior((target, second) -> {
					if (target instanceof ServerPlayer player && player.level() instanceof ServerLevel level) {
						ThreadLocalRandom random = ThreadLocalRandom.current();
						player.teleportTo(level, 0.0, 0.0, 0.0, KEEP_POSITION, random.nextFloat() * 360.0F - 180.0F, random.nextFloat() * 70.0F - 35.0F, false);
					}
				}));

		ALL.add(new RemixEffect("teleport", "Телепорт-лихорадка", "Каждые 2 секунды вас выбрасывает в случайное место рядом", 0x9C27B0, Items.ENDER_PEARL, true)
				.behavior((target, second) -> {
					if (second % 2 != 0 || !(target.level() instanceof ServerLevel level)) {
						return;
					}
					double[] spot = around(target, 3.0, 6.0);
					int x = (int) Math.floor(spot[0]);
					int z = (int) Math.floor(spot[1]);
					int baseY = target.blockPosition().getY();
					for (int dy = 2; dy >= -3; dy--) {
						BlockPos pos = new BlockPos(x, baseY + dy, z);
						if (isAir(level, pos) && isAir(level, pos.above()) && !isAir(level, pos.below())) {
							target.teleportTo(x + 0.5, pos.getY(), z + 0.5);
							return;
						}
					}
				}));

		// ============================================================ РУКИ И ИНВЕНТАРЬ

		ALL.add(new RemixEffect("butter", "Скользкие пальцы", "Каждые 2 секунды вы роняете всё, что держите в руке", 0xFFE082, Items.SLIME_BALL, true)
				.behavior((target, second) -> {
					if (second % 2 == 0 && target instanceof ServerPlayer player) {
						player.drop(true);
					}
				}));

		ALL.add(new RemixEffect("shuffle", "Перетасовка", "Каждые 2 секунды два предмета в инвентаре меняются местами", 0xFFAB40, Items.CHEST, true)
				.behavior((target, second) -> {
					if (second % 2 == 0 && target instanceof ServerPlayer player) {
						ThreadLocalRandom random = ThreadLocalRandom.current();
						Inventory inventory = player.getInventory();
						int a = random.nextInt(36);
						int b = random.nextInt(36);
						if (a != b) {
							ItemStack first = inventory.getItem(a).copy();
							ItemStack secondStack = inventory.getItem(b).copy();
							inventory.setItem(a, secondStack);
							inventory.setItem(b, first);
						}
					}
				}));

		// ============================================================ НАПАДЕНИЯ

		ALL.add(new RemixEffect("horde", "Орда", "Каждые 2 секунды рядом появляется зомби, хаск или паук", 0x2E8B57, Items.ZOMBIE_HEAD, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) {
						spawnHostile(target, new EntityType<?>[] {EntityTypes.ZOMBIE, EntityTypes.HUSK, EntityTypes.SPIDER}, 18, 5.0, 8.0, 0.5);
					}
				}));

		ALL.add(new RemixEffect("swarm", "Рой", "Каждую секунду выползают пещерные пауки и чешуйницы", 0x6B8E23, Items.SPIDER_EYE, true)
				.behavior((target, second) -> spawnHostile(target, new EntityType<?>[] {EntityTypes.CAVE_SPIDER, EntityTypes.SILVERFISH}, 24, 3.0, 6.0, 0.5)));

		ALL.add(new RemixEffect("phantoms", "Фантомы", "Каждые 2 секунды с неба пикируют фантомы", 0x5C6BC0, Items.PHANTOM_MEMBRANE, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) {
						spawnHostile(target, new EntityType<?>[] {EntityTypes.PHANTOM}, 10, 2.0, 5.0, 7.0);
					}
				}));

		ALL.add(new RemixEffect("arrows", "Стрелопад", "Каждую секунду с неба падают стрелы прямо на вас", 0xB0BEC5, Items.ARROW, true)
				.behavior((target, second) -> {
					if (RemixGame.spawnedCount() >= 60 || !(target.level() instanceof ServerLevel level)) {
						return;
					}
					ThreadLocalRandom random = ThreadLocalRandom.current();
					for (int i = 0; i < 2; i++) {
						Entity arrow = EntityTypes.ARROW.create(level, EntitySpawnReason.TRIGGERED);
						if (arrow != null) {
							arrow.setPos(target.getX() + (random.nextDouble() - 0.5) * 3.0, target.getY() + 10.0, target.getZ() + (random.nextDouble() - 0.5) * 3.0);
							arrow.setDeltaMovement(0.0, -1.8, 0.0);
							level.addFreshEntity(arrow);
							RemixGame.track(arrow);
						}
					}
				}));

		ALL.add(new RemixEffect("storm", "Огненная гроза", "Каждые 2 секунды рядом бьёт молния, вас поджигает и отбрасывает", 0xF9E26B, Items.TRIDENT, true)
				.behavior((target, second) -> {
					if (second % 2 == 0 && target.level() instanceof ServerLevel level) {
						LightningBolt bolt = EntityTypes.LIGHTNING_BOLT.create(level, EntitySpawnReason.TRIGGERED);
						if (bolt != null) {
							double[] spot = around(target, 2.0, 5.0);
							bolt.setPos(spot[0], target.getY(), spot[1]);
							bolt.setVisualOnly(true);
							level.addFreshEntity(bolt);
							target.setRemainingFireTicks(40);
							shove(target, 2.5);
						}
					}
				}));

		// ============================================================ ТЕЛО И ЧУВСТВА

		ALL.add(new RemixEffect("strobe", "Стробоскоп", "Каждые 2 секунды мир гаснет — слепота мигает без остановки", 0x9B59B6, Items.REDSTONE_LAMP, true)
				.behavior((target, second) -> {
					if (second % 2 == 0) {
						RemixEffect.give(target, MobEffects.BLINDNESS, 30, 0);
					}
				}));

		ALL.add(new RemixEffect("noise", "Какофония", "Каждую секунду рядом раздаётся жуткий громкий звук. И темно", 0x5E3B8F, Items.NOTE_BLOCK, true)
				.potion(MobEffects.DARKNESS, 0)
				.behavior((target, second) -> {
					ThreadLocalRandom random = ThreadLocalRandom.current();
					double[] spot = around(target, 1.0, 4.0);
					SoundEvent sound = LOUD_SOUNDS[random.nextInt(LOUD_SOUNDS.length)];
					target.level().playSound(null, spot[0], target.getY(), spot[1], sound, SoundSource.HOSTILE, 3.0F, 0.7F + random.nextFloat() * 0.6F);
				}));

		ALL.add(new RemixEffect("seasick", "Морская болезнь", "Постоянная тошнота, замедление и усталость при добыче", 0xB5E61D, Items.FERMENTED_SPIDER_EYE, true)
				.potion(MobEffects.NAUSEA, 0)
				.potion(MobEffects.SLOWNESS, 0)
				.potion(MobEffects.MINING_FATIGUE, 1));

		ALL.add(new RemixEffect("famine", "Голодомор", "Голод утекает мгновенно, а руки слабеют", 0xA0522D, Items.ROTTEN_FLESH, true)
				.potion(MobEffects.HUNGER, 20)
				.potion(MobEffects.WEAKNESS, 1));

		ALL.add(new RemixEffect("frost", "Вечная мерзлота", "Тело сковывает лёд: холод наносит урон, ноги еле идут", 0x74D7F7, Items.POWDER_SNOW_BUCKET, true)
				.potion(MobEffects.SLOWNESS, 1)
				.behavior((target, second) -> target.setTicksFrozen(300)));

		ALL.add(new RemixEffect("lead", "Свинцовые ноги", "Тяжёлое падение, слабые прыжки и медленный шаг", 0x607D8B, Items.ANVIL, true)
				.attribute(Attributes.GRAVITY, 0.12)
				.attribute(Attributes.JUMP_STRENGTH, -0.30)
				.attribute(Attributes.MOVEMENT_SPEED, -0.03));

		ALL.add(new RemixEffect("glass", "Стеклянные", "Всего 3 сердца здоровья, удары почти не наносят урона", 0xFF6B81, Items.GLASS, true)
				.attribute(Attributes.MAX_HEALTH, -14.0)
				.potion(MobEffects.WEAKNESS, 1));

		ALL.add(new RemixEffect("ants", "Муравьи", "Крошечные, хрупкие, всё вокруг кажется огромным", 0x4FC3F7, Items.WHEAT_SEEDS, true)
				.attribute(Attributes.SCALE, -0.85)
				.attribute(Attributes.MAX_HEALTH, -8.0));

		ALL.add(new RemixEffect("giants", "Великаны", "Огромные: не пролезть в дверь и в двухблочный тоннель", 0xA1887F, Items.IRON_BLOCK, true)
				.attribute(Attributes.SCALE, 1.0)
				.potion(MobEffects.SLOWNESS, 0));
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
