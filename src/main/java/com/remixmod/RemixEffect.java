package com.remixmod;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * Один забавный эффект. Вызывается раз в секунду для каждой цели
 * (игрока или NPC) и снимается, когда проверка заканчивается.
 */
public final class RemixEffect {
	/** Дополнительное поведение раз в секунду (звуки, спавн кур и т.п.). */
	public interface Behavior {
		void tick(LivingEntity target, int second);
	}

	private record PotionSpec(Holder<MobEffect> effect, int amplifier) {
	}

	private record AttributeSpec(Holder<Attribute> attribute, Identifier modifierId, double amount) {
	}

	private final String id;
	private final String name;
	private final String description;
	private final List<PotionSpec> potions = new ArrayList<>();
	private final List<AttributeSpec> attributes = new ArrayList<>();
	private Behavior behavior;

	public RemixEffect(String id, String name, String description) {
		this.id = id;
		this.name = name;
		this.description = description;
	}

	public RemixEffect potion(Holder<MobEffect> effect, int amplifier) {
		potions.add(new PotionSpec(effect, amplifier));
		return this;
	}

	public RemixEffect attribute(Holder<Attribute> attribute, double amount) {
		attributes.add(new AttributeSpec(attribute, RemixMod.id(id + "_" + attributes.size()), amount));
		return this;
	}

	public RemixEffect behavior(Behavior behavior) {
		this.behavior = behavior;
		return this;
	}

	public String id() {
		return id;
	}

	public String name() {
		return name;
	}

	public String description() {
		return description;
	}

	/** Вызывается раз в секунду: обновляет зелья, ставит модификаторы, запускает поведение. */
	public void tick(LivingEntity target, int second) {
		for (PotionSpec spec : potions) {
			target.addEffect(new MobEffectInstance(spec.effect(), 60, spec.amplifier(), false, false, true));
		}

		for (AttributeSpec spec : attributes) {
			AttributeInstance instance = target.getAttribute(spec.attribute());
			if (instance != null && !instance.hasModifier(spec.modifierId())) {
				instance.addTransientModifier(new AttributeModifier(spec.modifierId(), spec.amount(), AttributeModifier.Operation.ADD_VALUE));
			}
		}

		if (behavior != null) {
			behavior.tick(target, second);
		}
	}

	/** Снимает всё, что наложил эффект. */
	public void clear(LivingEntity target) {
		for (PotionSpec spec : potions) {
			target.removeEffect(spec.effect());
		}

		for (AttributeSpec spec : attributes) {
			AttributeInstance instance = target.getAttribute(spec.attribute());
			if (instance != null) {
				instance.removeModifier(spec.modifierId());
			}
		}
	}
}
