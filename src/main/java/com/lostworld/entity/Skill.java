package com.lostworld.entity;

import java.util.Comparator;
import java.util.List;
import java.util.Map;

import com.lostworld.Eras;
import com.lostworld.LostWorld;
import com.lostworld.entity.Dinosaur.Action;

import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What each species does for its owner. Set off with the jump key from the saddle; a few work on their own once trust is high. */
public enum Skill {
	RAM(160), MINER(100), SCENT(300), FETCH(100), WARMTH(500), THORNS(140), GALLOP(240), BREAKER(50), VENOM(120), POUNCE(70), FISHER(160), TERROR(400), FROST(260), TORPEDO(80), SHELTER(400), LOOKOUT(200);

	private static final Map<EntityType<?>, Skill> ALL = Map.ofEntries(Map.entry(LostWorld.TRICERATOPS, RAM), Map.entry(LostWorld.ANKYLOSAURUS, MINER), Map.entry(LostWorld.DAKOTARAPTOR, SCENT), Map.entry(LostWorld.TROODON, FETCH),
		Map.entry(LostWorld.STEGOSAURUS, WARMTH), Map.entry(LostWorld.KENTROSAURUS, THORNS), Map.entry(LostWorld.IGUANODON, GALLOP), Map.entry(LostWorld.PACHYCEPHALOSAURUS, BREAKER), Map.entry(LostWorld.DILOPHOSAURUS, VENOM),
		Map.entry(LostWorld.GUANLONG, POUNCE), Map.entry(LostWorld.BARYONYX, FISHER), Map.entry(LostWorld.TYRANNOSAUR, TERROR), Map.entry(LostWorld.MAMMOTH, FROST), Map.entry(LostWorld.CRYOLOPHOSAURUS, FROST), Map.entry(LostWorld.LEAELLYNASAURA, LOOKOUT), Map.entry(LostWorld.PLESIOSAUR, TORPEDO), Map.entry(LostWorld.ARCHELON, SHELTER),
		Map.entry(Eras.SMILODON, POUNCE), Map.entry(Eras.CAVE_LION, TERROR), Map.entry(Eras.WOOLLY_RHINO, RAM), Map.entry(Eras.GIANT_SLOTH, BREAKER), Map.entry(Eras.ARTHROPLEURA, MINER), Map.entry(Eras.MEGANEURA, LOOKOUT));
	/** Ticks until it can be used again. */
	public final int rest;

	Skill(int rest) {
		this.rest = rest;
	}

	public static Skill of(EntityType<?> type) {
		return ALL.get(type);
	}

	private static Vec3 ahead(Dinosaur self) {
		return Vec3.directionFromRotation(0, self.getYRot());
	}

	private static List<LivingEntity> foes(Dinosaur self, AABB area) {
		return self.level().getEntitiesOfClass(LivingEntity.class, area, one -> one != self && one.isAlive() && self.canAttack(one) && !one.hasIndirectPassenger(self) && one.getVehicle() != self);
	}

	private static float damage(Dinosaur self) {
		return (float) (self.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) * self.bond().rider());
	}

	private static void hit(Dinosaur self, LivingEntity victim, float damage, double push, double lift) {
		if (victim.hurt(self.damageSources().mobAttack(self), damage)) {
			Vec3 away = victim.position().subtract(self.position()).multiply(1, 0, 1).normalize().scale(push);
			victim.setDeltaMovement(victim.getDeltaMovement().add(away.x, lift, away.z));
			victim.hurtMarked = true;
		}
	}

	/** How the rider's own machine moves the animal: blocks per tick ahead, upwards, and for how many ticks. Null when it stays put. */
	public double[] dash(float power) {
		return switch (this) {
			case RAM -> new double[] {0.95 * (0.6 + 0.4 * power), 0, 20};
			case GALLOP -> new double[] {0.62, 0, 50 + 60 * power};
			case POUNCE -> new double[] {1.25 * (0.5 + 0.5 * power), 0.85 * (0.5 + 0.5 * power), 1};
			case TORPEDO -> new double[] {1.15 * (0.6 + 0.4 * power), 0, 18};
			default -> null;
		};
	}

	void use(Dinosaur self, Player rider, float power) {
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 ahead = ahead(self);
		switch (this) {
			case RAM -> {
				self.act(Action.BUTT);
				self.playSound(SoundEvents.RAVAGER_ATTACK, 1.5F, 0.6F);
			}
			case MINER -> {
				self.act(Action.TAIL);
				mine(level, self, rider, power);
			}
			case SCENT -> scent(level, self, rider);
			case FETCH -> fetch(self, rider, 20);
			case SHELTER -> {
				self.playSound(SoundEvents.SHIELD_BLOCK, 1.5F, 0.5F);
				for (LivingEntity friend : level.getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(10), one -> one instanceof Player || self.bond().spares(one) || one == self)) {
					friend.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, (int) (400 * power), 1));
					friend.addEffect(new MobEffectInstance(LostWorld.DEEP_CALM, (int) (900 * power)));
				}
			}
			case LOOKOUT -> watch(self, rider);
			case WARMTH -> {
				for (LivingEntity friend : level.getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(12), one -> one instanceof Player || self.bond().spares(one) || one == self)) {
					friend.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, (int) (900 * power)));
					friend.addEffect(new MobEffectInstance(MobEffects.REGENERATION, (int) (160 * power)));
					friend.setTicksFrozen(0);
				}
				ring(level, self, ParticleTypes.FLAME, 5, 40);
				self.playSound(SoundEvents.FIRECHARGE_USE, 1, 0.7F);
			}
			case THORNS -> {
				self.act(Action.TAIL);
				foes(self, self.getBoundingBox().inflate(6, 2, 6)).forEach(one -> hit(self, one, damage(self) * (0.8F + 0.6F * power), 0.9, 0.3));
				ring(level, self, ParticleTypes.CRIT, 5, 50);
			}
			case GALLOP -> self.playSound(SoundEvents.CAMEL_DASH, 1.4F, 0.7F);
			case BREAKER -> {
				self.act(Action.BUTT);
				tunnel(level, self, rider, power > 0.8F ? 4 : 2);
			}
			case VENOM -> {
				self.act(Action.SPIT);
				Vec3 mouth = self.position().add(0, self.getBbHeight() * 0.85, 0).add(ahead.scale(1.5));
				for (int i = 1; i < 12; i++) {
					level.sendParticles(ParticleTypes.ITEM_SLIME, mouth.x + ahead.x * i, mouth.y - i * 0.22, mouth.z + ahead.z * i, 5, i * 0.09, i * 0.06, i * 0.09, 0.02);
				}
				for (LivingEntity one : foes(self, self.getBoundingBox().inflate(12, 5, 12))) {
					Vec3 way = one.position().subtract(self.position()).multiply(1, 0, 1);
					if (way.normalize().dot(ahead) > 0.8) {
						hit(self, one, 4 + 4 * power, 0.2, 0);
						one.addEffect(new MobEffectInstance(MobEffects.POISON, (int) (200 * power), 1));
						one.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80));
					}
				}
				self.playSound(SoundEvents.LLAMA_SPIT, 1.5F, 0.6F);
			}
			case POUNCE -> {
				self.act(Action.BITE);
				self.playSound(SoundEvents.FOX_AGGRO, 1.2F, 0.6F);
			}
			case FISHER -> {
				boolean water = BlockPos.betweenClosedStream(self.getBoundingBox().inflate(4, 3, 4)).anyMatch(pos -> level.getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER));
				self.act(Action.BITE);
				if (water) {
					for (int i = 0; i < 1 + Math.round(2 * power); i++) {
						self.spawnAtLocation(new ItemStack(self.getRandom().nextInt(3) == 0 ? Items.SALMON : Items.COD));
					}
					self.playSound(SoundEvents.FISHING_BOBBER_SPLASH, 1, 0.8F);
				} else {
					rider.displayClientMessage(Component.translatable("entity.lostworld.no_water"), true);
				}
			}
			case TERROR -> {
				self.act(Action.ROAR);
				for (LivingEntity one : foes(self, self.getBoundingBox().inflate(26, 10, 26))) {
					one.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 200));
					if (one instanceof Dinosaur wild && !(wild instanceof Boss)) {
						wild.rivalry().scare(self, (int) (300 * power));
					} else if (one instanceof net.minecraft.world.entity.PathfinderMob mob) {
						mob.setTarget(null);
						Vec3 away = net.minecraft.world.entity.ai.util.DefaultRandomPos.getPosAway(mob, 16, 7, self.position());
						if (away != null) {
							mob.getNavigation().moveTo(away.x, away.y, away.z, 1.4);
						}
					}
				}
			}
			case FROST -> {
				self.act(Action.STOMP);
				for (LivingEntity one : foes(self, self.getBoundingBox().inflate(8, 3, 8))) {
					hit(self, one, damage(self) * 0.7F, 0.6, 0.35);
					one.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) (160 * power), 3));
					one.setTicksFrozen(one.getTicksRequiredToFreeze() + 160);
				}
				ring(level, self, ParticleTypes.SNOWFLAKE, 7, 120);
				self.playSound(SoundEvents.PLAYER_HURT_FREEZE, 1.6F, 0.6F);
			}
			case TORPEDO -> {
				self.playSound(SoundEvents.DOLPHIN_SPLASH, 1.4F, 0.6F);
				foes(self, self.getBoundingBox().expandTowards(ahead.scale(6))).forEach(one -> hit(self, one, damage(self), 1, 0.2));
			}
		}
	}

	/** Every tick of a triceratops' run: whatever is in the way is thrown aside, leaves and brushwood are torn down. */
	static void ram(Dinosaur self) {
		if (!(self.level() instanceof ServerLevel level)) {
			return;
		}
		Vec3 ahead = ahead(self);
		AABB front = self.getBoundingBox().move(ahead.scale(1.6)).inflate(0.4, 0, 0.4);
		foes(self, front).forEach(one -> hit(self, one, damage(self) * 1.4F, 1.7, 0.6));
		if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(front.minX, front.minY + 0.5, front.minZ), BlockPos.containing(front.maxX, front.maxY, front.maxZ))) {
				BlockState state = level.getBlockState(pos);
				if (!state.isAir() && (state.is(LostWorld.FOLIAGE) || state.is(BlockTags.LEAVES)) && !state.is(BlockTags.LOGS)) {
					level.destroyBlock(pos, false, self);
				}
			}
		}
		if (self.tickCount % 4 == 0) {
			self.dust(self.getBbWidth() * 0.6);
		}
	}

	private static void ring(ServerLevel level, Dinosaur self, ParticleOptions what, double radius, int count) {
		for (int i = 0; i < count; i++) {
			double a = i * Math.PI * 2 / count;
			level.sendParticles(what, self.getX() + Math.cos(a) * radius, self.getY() + 0.4 + (i % 4) * 0.5, self.getZ() + Math.sin(a) * radius, 1, 0.2, 0.2, 0.2, 0.02);
		}
	}

	/** The club cracks open every ore in reach and leaves the rock around it alone. */
	private static void mine(ServerLevel level, Dinosaur self, Player rider, float power) {
		if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			return;
		}
		int reach = 5;
		int left = (int) (18 * power);
		List<BlockPos> ores = BlockPos.betweenClosedStream(self.getBoundingBox().inflate(reach)).map(BlockPos::immutable).filter(pos -> level.getBlockState(pos).is(ConventionalBlockTags.ORES))
			.sorted(Comparator.comparingDouble(pos -> pos.distToCenterSqr(self.position()))).limit(left).toList();
		ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
		for (BlockPos pos : ores) {
			if (!level.mayInteract(rider, pos)) {
				continue;
			}
			BlockState state = level.getBlockState(pos);
			for (ItemStack drop : Block.getDrops(state, level, pos, level.getBlockEntity(pos), rider, tool)) {
				ItemStack rest = self.bond().stow(drop);
				if (!rest.isEmpty()) {
					level.addFreshEntity(new ItemEntity(level, rider.getX(), rider.getY() + 0.5, rider.getZ(), rest));
				}
			}
			state.spawnAfterBreak(level, pos, tool, true);
			level.destroyBlock(pos, false, self);
		}
		if (ores.isEmpty()) {
			rider.displayClientMessage(Component.translatable("entity.lostworld.no_ore"), true);
		}
	}

	/** The dome of a pachycephalosaurus goes through plain rock like a drill, as wide and high as it needs itself. */
	private static void tunnel(ServerLevel level, Dinosaur self, Player rider, int depth) {
		if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) {
			return;
		}
		Vec3 ahead = ahead(self);
		double side = self.getBbWidth() / 2 + 0.6;
		for (double d = side; d <= side + depth; d += 0.7) {
			for (double w = -side; w <= side; w += 0.7) {
				for (int h = 0; h < Mth.ceil(self.getBbHeight() + 1.6); h++) {
					BlockPos pos = BlockPos.containing(self.getX() + ahead.x * d - ahead.z * w, self.getY() + 0.1 + h, self.getZ() + ahead.z * d + ahead.x * w);
					BlockState state = level.getBlockState(pos);
					float hard = state.getDestroySpeed(level, pos);
					if (!state.isAir() && hard >= 0 && hard <= 4 && state.is(BlockTags.MINEABLE_WITH_PICKAXE) && !state.hasBlockEntity() && !state.is(ConventionalBlockTags.ORES) && level.mayInteract(rider, pos)) {
						level.destroyBlock(pos, true, rider);
					}
				}
			}
		}
	}

	/** A raptor follows what its rider holds: an egg to a nest, ore to more ore. With empty hands it looks for alphas, then for chests nobody has opened. */
	private static void scent(ServerLevel level, Dinosaur self, Player rider) {
		ItemStack held = rider.getMainHandItem();
		Vec3 found = null;
		String what;
		if (held.is(LostWorld.RAW_AMBERITE) || held.is(Items.RAW_IRON) || held.is(Items.RAW_GOLD) || held.is(Items.DIAMOND) || held.is(Items.COAL)) {
			what = "ore";
			var tag = held.is(Items.DIAMOND) ? BlockTags.DIAMOND_ORES : held.is(Items.RAW_IRON) ? BlockTags.IRON_ORES : held.is(Items.RAW_GOLD) ? BlockTags.GOLD_ORES : held.is(Items.COAL) ? BlockTags.COAL_ORES : null;
			found = BlockPos.findClosestMatch(self.blockPosition(), 28, 18, pos -> {
				BlockState state = level.getBlockState(pos);
				return tag == null ? state.is(LostWorld.AMBERITE_ORE) || state.is(LostWorld.DEEPSLATE_AMBERITE_ORE) : state.is(tag);
			}).map(BlockPos::getCenter).orElse(null);
		} else if (held.is(LostWorld.DINO_EGG.asItem())) {
			what = "nest";
			found = BlockPos.findClosestMatch(self.blockPosition(), 40, 14, pos -> level.getBlockState(pos).is(LostWorld.DINO_EGG)).map(BlockPos::getCenter).orElse(null);
		} else {
			what = "alpha";
			found = level.getEntitiesOfClass(Dinosaur.class, self.getBoundingBox().inflate(110, 60, 110), one -> one.isAlive() && one.alpha() && one.ownerId() == null).stream()
				.min(Comparator.comparingDouble(self::distanceToSqr)).map(LivingEntity::position).orElse(null);
			if (found == null) {
				what = "hoard";
				double best = 1e9;
				for (int x = -6; x <= 6; x++) {
					for (int z = -6; z <= 6; z++) {
						var chunk = level.getChunkSource().getChunkNow((self.getBlockX() >> 4) + x, (self.getBlockZ() >> 4) + z);
						if (chunk == null) {
							continue;
						}
						for (var entry : chunk.getBlockEntities().entrySet()) {
							double distance = entry.getKey().distToCenterSqr(self.position());
							if (entry.getValue() instanceof RandomizableContainerBlockEntity chest && chest.getLootTable() != null && distance < best) {
								best = distance;
								found = entry.getKey().getCenter();
							}
						}
					}
				}
			}
		}
		if (found == null) {
			rider.displayClientMessage(Component.translatable("entity.lostworld.scent.none"), true);
			return;
		}
		self.playSound(SoundEvents.SNIFFER_SCENTING, 1.4F, 1.1F);
		rider.displayClientMessage(Component.translatable("entity.lostworld.scent." + what, (int) Math.sqrt(self.distanceToSqr(found))), true);
		self.trail = found;
		self.trailTime = 500;
	}

	/** Drawn every second while a scent is fresh: a string of sparks that starts at the muzzle and points the way. */
	static void drawTrail(ServerLevel level, Dinosaur self) {
		Vec3 from = self.position().add(0, 1.2, 0);
		Vec3 way = self.trail.subtract(from);
		double far = way.length();
		if (far < 5) {
			self.trailTime = 0;
			return;
		}
		way = way.scale(1 / far);
		for (double d = self.getBbWidth(); d < Math.min(far, 22); d += 0.8) {
			Vec3 at = from.add(way.scale(d));
			level.sendParticles(ParticleTypes.WAX_ON, at.x, at.y, at.z, 1, 0.08, 0.08, 0.08, 0);
		}
	}

	private static void fetch(Dinosaur self, Player owner, double reach) {
		for (ItemEntity one : self.level().getEntitiesOfClass(ItemEntity.class, self.getBoundingBox().inflate(reach, 6, reach), item -> item.isAlive() && !item.hasPickUpDelay())) {
			if (one.distanceToSqr(owner) < 9) {
				continue;
			}
			self.take(one, one.getItem().getCount());
			one.setPos(owner.position().add(0, 0.4, 0));
			one.setDeltaMovement(Vec3.ZERO);
			self.playSound(SoundEvents.ITEM_PICKUP, 0.5F, 1.4F);
			return;
		}
	}

	/** Called twice a second near the owner of an animal that trusts them. */
	void passive(Dinosaur self, Player owner) {
		if (this == FETCH && self.tickCount % 20 == 0) {
			fetch(self, owner, 18);
		} else if (this == WARMTH && self.tickCount % 40 == 0) {
			owner.setTicksFrozen(0);
		} else if (this == LOOKOUT && self.tickCount % 80 == 0) {
			watch(self, owner);
		}
	}

	/** Large eyes, made for the polar night: whoever means harm to its owner stands out in the dark. */
	private static void watch(Dinosaur self, Player owner) {
		boolean seen = false;
		for (LivingEntity one : self.level().getEntitiesOfClass(LivingEntity.class, self.getBoundingBox().inflate(26, 10, 26), one -> one.isAlive() && (one instanceof net.minecraft.world.entity.monster.Enemy
			|| one instanceof Hunter wild && wild.ownerId() == null && !wild.frozen()))) {
			seen |= !one.hasEffect(MobEffects.GLOWING);
			one.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false));
		}
		if (seen) {
			self.playSound(SoundEvents.PARROT_IMITATE_HOGLIN, 1, 1.4F);
		}
	}
}
