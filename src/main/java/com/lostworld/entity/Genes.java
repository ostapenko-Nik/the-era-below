package com.lostworld.entity;

import java.util.Locale;

import com.lostworld.LostWorld;

import net.minecraft.core.Holder;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** What an animal is born with. Four gifts from 0 to 7, a coat, now and then a mutation; all of it fits one number that both sides know. */
public record Genes(int vigor, int might, int pace, int build, int coat, Mutation mutation, Temper temper, int generation) {
	public static final int BEST = 7;
	public static final int COATS = 8;
	/** Tells a set of genes from an animal that has none yet. */
	private static final int SET = 1 << 30;

	public enum Mutation {
		NONE, ALBINO, MELANIST, LUMINOUS, GIANT;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/** Shaped by the way it was raised. */
	public enum Temper {
		NONE, FIERCE, HARDY, SWIFT, GENTLE;

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public int pack() {
		return SET | vigor | might << 3 | pace << 6 | build << 9 | coat << 12 | mutation.ordinal() << 16 | temper.ordinal() << 19 | Math.min(generation, 63) << 22;
	}

	public static Genes of(int packed) {
		return new Genes(packed & 7, packed >> 3 & 7, packed >> 6 & 7, packed >> 9 & 7, (packed >> 12 & 15) % COATS, Mutation.values()[(packed >> 16 & 7) % Mutation.values().length],
			Temper.values()[(packed >> 19 & 7) % Temper.values().length], packed >> 22 & 63);
	}

	public static boolean known(int packed) {
		return (packed & SET) != 0;
	}

	public Genes with(Temper temper) {
		return new Genes(vigor, might, pace, build, coat, mutation, temper, generation);
	}

	public int sum() {
		return vigor + might + pace + build;
	}

	/** Out in the wild most are alike, few are gifted and one in two hundred looks like no other. */
	public static Genes wild(RandomSource random) {
		return new Genes(small(random), small(random), small(random), small(random), random.nextInt(5) < 3 ? 0 : 1 + random.nextInt(COATS - 1),
			random.nextInt(200) == 0 ? any(random) : Mutation.NONE, Temper.NONE, 0);
	}

	/** Bred for the arena or handed out as a prize. */
	public static Genes gifted(RandomSource random, int about) {
		return new Genes(near(random, about), near(random, about), near(random, about), near(random, about), random.nextInt(COATS), random.nextInt(12) == 0 ? any(random) : Mutation.NONE, Temper.NONE, 1);
	}

	private static int near(RandomSource random, int about) {
		return Math.clamp(about - 1 + random.nextInt(3), 0, BEST);
	}

	private static int small(RandomSource random) {
		return Math.min(random.nextInt(4), random.nextInt(4));
	}

	private static Mutation any(RandomSource random) {
		return Mutation.values()[1 + random.nextInt(Mutation.values().length - 1)];
	}

	/** A child takes each gift from one parent, more often the better one, and sometimes goes a step beyond both. */
	public static Genes child(Genes a, Genes b, RandomSource random) {
		int carried = (a.mutation != Mutation.NONE ? 1 : 0) + (b.mutation != Mutation.NONE ? 1 : 0);
		Mutation mutation = Mutation.NONE;
		if (random.nextFloat() < new float[] {0.04F, 0.3F, 0.65F}[carried]) {
			Mutation from = random.nextBoolean() && a.mutation != Mutation.NONE || b.mutation == Mutation.NONE ? a.mutation : b.mutation;
			mutation = from == Mutation.NONE || random.nextInt(8) == 0 ? any(random) : from;
		}
		int coat = random.nextInt(10) == 0 ? random.nextInt(COATS) : random.nextBoolean() ? a.coat : b.coat;
		return new Genes(mix(a.vigor, b.vigor, random), mix(a.might, b.might, random), mix(a.pace, b.pace, random), mix(a.build, b.build, random), coat, mutation, Temper.NONE, Math.max(a.generation, b.generation) + 1);
	}

	private static int mix(int a, int b, RandomSource random) {
		int got = random.nextInt(10) < 7 ? Math.max(a, b) : Math.min(a, b);
		float step = random.nextFloat();
		return Math.clamp(got + (step < 0.32F ? 1 : step > 0.92F ? -1 : 0), 0, BEST);
	}

	/** Writes the gifts into the body. */
	void apply(Dinosaur one) {
		float share = one.getHealth() / one.getMaxHealth();
		boolean giant = mutation == Mutation.GIANT;
		set(one, Attributes.MAX_HEALTH, vigor * 0.05 + (giant ? 0.25 : 0) + (temper == Temper.HARDY ? 0.1 : 0));
		set(one, Attributes.ATTACK_DAMAGE, might * 0.05 + (giant ? 0.1 : 0) + (temper == Temper.FIERCE ? 0.12 : 0));
		set(one, Attributes.MOVEMENT_SPEED, pace * 0.025 + (temper == Temper.SWIFT ? 0.08 : 0));
		set(one, Attributes.SCALE, build * 0.015 + (giant ? 0.22 : 0));
		one.setHealth(one.getMaxHealth() * share);
	}

	private static void set(Dinosaur one, Holder<Attribute> what, double by) {
		AttributeInstance instance = one.getAttribute(what);
		if (instance != null) {
			instance.addOrReplacePermanentModifier(new AttributeModifier(LostWorld.id("genes"), by, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
		}
	}
}
