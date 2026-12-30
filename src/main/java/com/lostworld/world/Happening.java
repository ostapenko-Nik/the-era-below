package com.lostworld.world;

import java.util.ArrayList;
import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.block.HighWaterBlock;
import com.lostworld.entity.Dinosaur;
import com.lostworld.entity.Genes;
import com.lostworld.world.Cavern.Column;
import com.lostworld.world.Cavern.Fluid;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.Cavern.Zone;
import com.lostworld.world.Season.Event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One event while it lasts. It works around the players who are there, only in loaded land, and only touches ground that is still as the cavern
 * was made: what players have built stays.
 */
final class Happening {
	private static final String TREK = "lostworld_trek";
	private static final List<EntityType<? extends Dinosaur>> TRAVELLERS = List.of(LostWorld.IGUANODON, LostWorld.TRICERATOPS, LostWorld.STEGOSAURUS, LostWorld.PACHYCEPHALOSAURUS);
	/** What the roof may have held for sixty million years. */
	private static final List<EntityType<? extends Dinosaur>> ANCIENTS = List.of(LostWorld.GUANLONG, LostWorld.DAKOTARAPTOR, LostWorld.KENTROSAURUS, LostWorld.PACHYCEPHALOSAURUS, LostWorld.DILOPHOSAURUS, LostWorld.IGUANODON);
	/** Rocks in the air, from the volcano or from the roof. */
	private static final List<FallingBlockEntity> FLYING = new ArrayList<>();

	private final ServerLevel level;
	private final Cavern cavern;
	private final Season.State state;
	private final RandomSource random;
	private final Point volcano;
	private final List<Dinosaur> herd = new ArrayList<>();
	private final List<Vec3> way = new ArrayList<>();
	private final List<BlockPos> stream = new ArrayList<>();
	private BlockPos spot;
	private int seconds;

	Happening(ServerLevel level, Cavern cavern, Season.State state) {
		this.level = level;
		this.cavern = cavern;
		this.state = state;
		this.random = level.random;
		this.volcano = Landmark.LAVA_LAKE.in(cavern);
	}

	void start(List<ServerPlayer> players) {
		ServerPlayer player = players.isEmpty() ? null : players.get(random.nextInt(players.size()));
		if (player == null) {
			return;
		}
		switch (state.event) {
			case MIGRATION -> gather(player);
			case ERUPTION -> channel(player);
			case COLLAPSE -> spot = under(player);
			default -> {
			}
		}
	}

	void step(List<ServerPlayer> players) {
		seconds++;
		switch (state.event) {
			case MIGRATION -> march();
			case ERUPTION -> erupt(players);
			case COLLAPSE -> collapse();
			case FLOOD -> players.forEach(this::rise);
			default -> {
			}
		}
	}

	void finish(List<ServerPlayer> players) {
		if (state.event == Event.MIGRATION) {
			disperse(players);
		}
		if (state.event == Event.ASH_WINTER || state.event == Event.FLOOD) {
			players.forEach(this::bloom);
		}
	}

	private boolean loaded(int x, int z) {
		return level.isPositionEntityTicking(new BlockPos(x, 0, z));
	}

	// ---- the great trek ----------------------------------------------------------------------------------------

	private boolean walkable(int x, int z) {
		Column c = cavern.column(x, z);
		return c.open() && c.d < 0.88 && c.fluid == Fluid.NONE && (c.zone == Zone.JUNGLE || c.zone == Zone.PLATES || c.zone == Zone.NEST || c.zone == Zone.ASH);
	}

	/** The straightest dry way past the player, and a herd at its beginning. */
	private void gather(ServerPlayer player) {
		int best = -1;
		for (int turn = 0; turn < 16; turn++) {
			double a = turn * Math.PI / 8 + random.nextDouble() * 0.3;
			List<Vec3> line = new ArrayList<>();
			int good = 0;
			for (int s = -84; s <= 96; s += 12) {
				int x = Mth.floor(player.getX() + Math.cos(a) * s - Math.sin(a) * 22);
				int z = Mth.floor(player.getZ() + Math.sin(a) * s + Math.cos(a) * 22);
				if (walkable(x, z)) {
					int y = cavern.column(x, z).floor + 1;
					good += line.isEmpty() || Math.abs(line.getLast().y - y) < 9 ? 1 : 0;
					line.add(new Vec3(x + 0.5, y, z + 0.5));
				}
			}
			if (good > best && line.size() > 5) {
				best = good;
				way.clear();
				way.addAll(line);
			}
		}
		if (way.isEmpty()) {
			state.left = 0;
			return;
		}
		EntityType<? extends Dinosaur> kind = TRAVELLERS.get(random.nextInt(TRAVELLERS.size()));
		int size = 8 + random.nextInt(5);
		for (int i = 0; i < size; i++) {
			join(i % 6 == 5 ? LostWorld.BRACHIOSAURUS : kind, i % 4 == 2);
		}
		// Where herds go, hunters follow.
		EntityType<? extends Dinosaur> behind = random.nextInt(3) == 0 ? LostWorld.TYRANNOSAUR : LostWorld.DAKOTARAPTOR;
		for (int i = 0; i < (behind == LostWorld.TYRANNOSAUR ? 1 : 3); i++) {
			join(behind, false);
		}
	}

	private void join(EntityType<? extends Dinosaur> kind, boolean small) {
		Vec3 from = way.getFirst();
		for (int attempt = 0; attempt < 12; attempt++) {
			int x = Mth.floor(from.x + random.nextGaussian() * 11);
			int z = Mth.floor(from.z + random.nextGaussian() * 11);
			if (!loaded(x, z) || !walkable(x, z)) {
				continue;
			}
			Dinosaur one = kind.create(level);
			if (one == null) {
				return;
			}
			one.moveTo(x + 0.5, cavern.column(x, z).floor + 1.2, z + 0.5, random.nextFloat() * 360, 0);
			if (level.noCollision(one, one.getBoundingBox()) && !level.containsAnyLiquid(one.getBoundingBox())) {
				one.finalizeSpawn(level, level.getCurrentDifficultyAt(one.blockPosition()), MobSpawnType.EVENT, null);
				one.setGenes(Genes.wild(random));
				one.addTag(TREK);
				level.addFreshEntity(one);
				herd.add(one);
				return;
			}
		}
	}

	private void march() {
		if (way.isEmpty()) {
			return;
		}
		for (Dinosaur one : herd) {
			if (!one.isAlive() || one.getTarget() != null) {
				continue;
			}
			// The next stretch of the way ahead of it.
			int near = 0;
			for (int i = 1; i < way.size(); i++) {
				if (one.position().distanceToSqr(way.get(i)) < one.position().distanceToSqr(way.get(near))) {
					near = i;
				}
			}
			if (near < way.size() - 1) {
				one.call(way.get(Math.min(way.size() - 1, near + 1 + one.getId() % 2)), 60);
			}
		}
	}

	/** Those nobody is looking at have moved on. */
	private void disperse(List<ServerPlayer> players) {
		for (Dinosaur one : level.getEntities(net.minecraft.world.level.entity.EntityTypeTest.forClass(Dinosaur.class), one -> one.getTags().contains(TREK))) {
			one.removeTag(TREK);
			if (one.ownerId() == null && players.stream().noneMatch(player -> player.distanceToSqr(one) < 46 * 46 && player.hasLineOfSight(one))) {
				one.discard();
			}
		}
	}

	// ---- eruption ----------------------------------------------------------------------------------------------

	/** The bed of one lava stream: from the shore of the burning lake outwards, always downhill if there is a choice. */
	private void channel(ServerPlayer player) {
		double a = Math.atan2(player.getZ() - volcano.z(), player.getX() - volcano.x()) + random.nextGaussian() * 0.35;
		double r = 40;
		while (r < 230 && cavern.column(Mth.floor(volcano.x() + Math.cos(a) * r), Mth.floor(volcano.z() + Math.sin(a) * r)).zone == Zone.LAVA) {
			r += 2;
		}
		double x = volcano.x() + Math.cos(a) * r;
		double z = volcano.z() + Math.sin(a) * r;
		for (int i = 0; i < 90; i++) {
			double bestTurn = a;
			double best = 1e9;
			for (int k = -3; k <= 3; k++) {
				double turn = a + k * 0.28;
				Column c = cavern.column(Mth.floor(x + Math.cos(turn) * 3), Mth.floor(z + Math.sin(turn) * 3));
				double score = c.floor + Math.abs(k) * 0.35 + (c.open() && c.fluid == Fluid.NONE ? 0 : 60);
				if (score < best) {
					best = score;
					bestTurn = turn;
				}
			}
			x += Math.cos(bestTurn);
			z += Math.sin(bestTurn);
			Column c = cavern.column(Mth.floor(x), Mth.floor(z));
			if (!c.open() || c.fluid != Fluid.NONE || c.zone == Zone.ARENA || c.zone == Zone.NEST || c.zone == Zone.CHASM) {
				break;
			}
			stream.add(BlockPos.containing(x, c.floor, z));
		}
	}

	private void erupt(List<ServerPlayer> players) {
		if (seconds < 8) {
			return;
		}
		int at = seconds / 2;
		if (seconds % 2 == 0 && at < stream.size()) {
			BlockPos head = stream.get(at);
			for (BlockPos pos : BlockPos.betweenClosed(head.offset(-2, 0, -2), head.offset(2, 0, 2))) {
				if (pos.distSqr(head) < 5 && random.nextInt(8) > 0) {
					scorch(pos.getX(), pos.getZ(), LostWorld.COOLING_LAVA.defaultBlockState());
				}
			}
			level.playSound(null, head, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 2, 0.6F);
		}
		if (seconds % 9 == 0 && loaded((int) volcano.x(), (int) volcano.z())) {
			Column c = cavern.column((int) volcano.x(), (int) volcano.z());
			level.sendParticles(ParticleTypes.LAVA, volcano.x(), c.floor + 6, volcano.z(), 120, 4, 2, 4, 0);
			level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, volcano.x(), c.floor + 8, volcano.z(), 40, 5, 3, 5, 0.06);
		}
		for (ServerPlayer player : players) {
			double far = Noise.hypot(player.getX() - volcano.x(), player.getZ() - volcano.z());
			if (seconds % 13 == 0) {
				player.playNotifySound(SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.AMBIENT, (float) Mth.clamp(1.4 - far / 700, 0.25, 1.2), 0.45F);
			}
			if (far < 330 && random.nextInt(far < 200 ? 2 : 4) == 0) {
				bomb(player);
			}
		}
	}

	/** Swaps the natural surface here for something else. Leaves everything built alone. */
	private boolean scorch(int x, int z, BlockState with) {
		if (!level.hasChunk(x >> 4, z >> 4)) {
			return false;
		}
		Column c = cavern.column(x, z);
		BlockPos pos = new BlockPos(x, c.floor, z);
		if (!c.open() || c.fluid != Fluid.NONE || !Season.natural(level.getBlockState(pos))) {
			return false;
		}
		BlockState above = level.getBlockState(pos.above());
		if (!above.isAir()) {
			if (!wild(above)) {
				return false;
			}
			if (level.getBlockState(pos.above(2)).is(above.getBlock())) {
				level.setBlock(pos.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
			level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
		}
		level.setBlockAndUpdate(pos, with);
		return true;
	}

	/** Undergrowth that burns or is crushed. */
	private static boolean wild(BlockState state) {
		return state.is(LostWorld.GIANT_FERN) || state.getBlock() instanceof com.lostworld.block.LostPlantBlock || state.is(Blocks.SHORT_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.MOSS_CARPET)
			|| state.is(Blocks.LARGE_FERN) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.AZALEA) || state.is(Blocks.FLOWERING_AZALEA) || state.is(Blocks.BIG_DRIPLEAF) || state.is(Blocks.BIG_DRIPLEAF_STEM);
	}

	/** A falling roof takes ferns and leaves along, too. */
	private static boolean crushed(BlockState state) {
		return wild(state) || state.is(LostWorld.FOLIAGE) || state.is(Blocks.LIGHT);
	}

	/** A glowing rock comes down in a high arc, from the side of the volcano. */
	private void bomb(ServerPlayer player) {
		double a = random.nextDouble() * Math.PI * 2;
		double r = 7 + random.nextDouble() * 34;
		int x = Mth.floor(player.getX() + Math.cos(a) * r);
		int z = Mth.floor(player.getZ() + Math.sin(a) * r);
		Column c = cavern.column(x, z);
		if (!loaded(x, z) || !c.open() || c.ceil - c.floor < 24) {
			return;
		}
		double away = Math.atan2(volcano.z() - z, volcano.x() - x);
		double back = 30;
		Column begin = cavern.column(Mth.floor(x + Math.cos(away) * back), Mth.floor(z + Math.sin(away) * back));
		int height = Math.min(c.floor + 48, Math.min(c.ceil, begin.ceil) - 4);
		if (!begin.open() || height < begin.floor + 12) {
			return;
		}
		// How long it falls decides how fast it has to fly sideways.
		double y = height;
		double v = 0;
		int ticks = 0;
		while (y > c.floor + 1 && ticks < 200) {
			v = (v - 0.04) * 0.98;
			y += v;
			ticks++;
		}
		double speed = back * 0.02 / (1 - Math.pow(0.98, ticks));
		throwRock(LostWorld.COOLING_LAVA.defaultBlockState(), new Vec3(x + 0.5 + Math.cos(away) * back, height, z + 0.5 + Math.sin(away) * back), new Vec3(-Math.cos(away) * speed, 0, -Math.sin(away) * speed));
	}

	private void throwRock(BlockState what, Vec3 from, Vec3 motion) {
		BlockPos pos = BlockPos.containing(from);
		if (!level.isEmptyBlock(pos)) {
			return;
		}
		FallingBlockEntity rock = FallingBlockEntity.fall(level, pos, what);
		// Whatever stood there before is put back: the call above takes a block out of the world.
		rock.setPos(from);
		rock.setDeltaMovement(motion);
		rock.disableDrop();
		rock.dropItem = false;
		FLYING.add(rock);
	}

	/** Every tick: trails behind the rocks, and what happens when one comes down. */
	static void fly(ServerLevel level) {
		for (int i = FLYING.size() - 1; i >= 0; i--) {
			FallingBlockEntity rock = FLYING.get(i);
			if (rock.level() != level) {
				continue;
			}
			boolean hot = rock.getBlockState().is(LostWorld.COOLING_LAVA);
			if (rock.isRemoved() || rock.onGround()) {
				FLYING.remove(i);
				if (rock.getRemovalReason() == null || rock.getRemovalReason() == net.minecraft.world.entity.Entity.RemovalReason.DISCARDED) {
					land(level, rock, hot);
				}
				rock.discard();
				continue;
			}
			if (hot) {
				level.sendParticles(ParticleTypes.FLAME, rock.getX(), rock.getY() + 0.5, rock.getZ(), 4, 0.2, 0.2, 0.2, 0.01);
				level.sendParticles(ParticleTypes.LARGE_SMOKE, rock.getX(), rock.getY() + 0.7, rock.getZ(), 3, 0.2, 0.2, 0.2, 0.01);
			}
		}
	}

	private static void land(ServerLevel level, FallingBlockEntity rock, boolean hot) {
		double x = rock.getX();
		double y = rock.getY();
		double z = rock.getZ();
		level.playSound(null, x, y, z, hot ? SoundEvents.GENERIC_EXPLODE.value() : SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, hot ? 2.2F : 1.6F, 0.7F);
		if (!hot) {
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, rock.getBlockState()), x, y + 0.5, z, 30, 0.8, 0.5, 0.8, 0.1);
		} else {
			level.sendParticles(ParticleTypes.EXPLOSION, x, y + 0.5, z, 3, 0.8, 0.4, 0.8, 0);
			level.sendParticles(ParticleTypes.LAVA, x, y + 0.5, z, 14, 0.5, 0.3, 0.5, 0);
		}
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(x, y, z, x, y, z).inflate(3.2))) {
			near.hurt(level.damageSources().fallingBlock(rock), (float) (9 - 2 * Math.min(4, near.position().distanceTo(new Vec3(x, y, z)))));
		}
		Cavern cavern = hot ? Season.cavern(level, x, z) : null;
		if (cavern == null || level.getRandom().nextInt(3) == 0) {
			return;
		}
		Happening by = new Happening(level, cavern, Season.of(level, cavern));
		int bx = Mth.floor(x);
		int bz = Mth.floor(z);
		if (Math.abs(cavern.column(bx, bz).floor - y) > 2.5) {
			return;
		}
		for (int dx = -2; dx <= 2; dx++) {
			for (int dz = -2; dz <= 2; dz++) {
				double d = Math.hypot(dx, dz) + level.getRandom().nextDouble() * 0.7;
				if (d < 2.7) {
					by.scorch(bx + dx, bz + dz, (d < 1.3 ? LostWorld.COOLING_LAVA : d < 2.1 ? Blocks.SMOOTH_BASALT : LostWorld.ASH_BLOCK).defaultBlockState());
				}
			}
		}
	}

	static void forget() {
		FLYING.clear();
	}

	// ---- a piece of the roof -----------------------------------------------------------------------------------

	/** Open ground in sight of the player but not on top of them, free of anything that is not wild. */
	private BlockPos under(ServerPlayer player) {
		for (int attempt = 0; attempt < 240; attempt++) {
			// In front of them if possible, anywhere around them if not.
			double a = Math.toRadians(player.getYRot() + 90) + random.nextGaussian() * (attempt < 120 ? 0.8 : 3);
			double r = 17 + random.nextDouble() * (attempt < 120 ? 30 : 48);
			int x = Mth.floor(player.getX() + Math.cos(a) * r);
			int z = Mth.floor(player.getZ() + Math.sin(a) * r);
			if (!loaded(x, z) || !walkable(x, z)) {
				continue;
			}
			Column c = cavern.column(x, z);
			boolean clear = c.ceil - c.floor > 34;
			for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(x - 4, c.floor + 1, z - 4), new BlockPos(x + 4, c.floor + 8, z + 4))) {
				if (!clear || Math.hypot(pos.getX() - x, pos.getZ() - z) > 4.2) {
					continue;
				}
				BlockState there = level.getBlockState(pos);
				clear = there.isAir() || crushed(there) || pos.getY() < c.floor + 4 && Season.natural(there);
			}
			if (clear) {
				return new BlockPos(x, c.floor + 1, z);
			}
		}
		return null;
	}

	private void collapse() {
		if (spot == null) {
			state.left = 0;
			return;
		}
		int ceil = cavern.column(spot.getX(), spot.getZ()).ceil;
		BlockState ice = LostWorld.ANCIENT_ICE.defaultBlockState();
		if (seconds <= 6) {
			level.playSound(null, spot.above(8), SoundEvents.GLASS_BREAK, SoundSource.BLOCKS, 4, 0.4F + seconds * 0.04F);
			level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ice), spot.getX() + 0.5, ceil - 1, spot.getZ() + 0.5, 50, 3, 0.5, 3, 0);
			level.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, ice), spot.getX() + 0.5, spot.getY() + 14, spot.getZ() + 0.5, 50, 3, 8, 3, 0);
		} else if (seconds < 10) {
			for (int i = 0; i < 11; i++) {
				throwRock((i % 3 == 0 ? Blocks.PACKED_ICE.defaultBlockState() : ice), new Vec3(spot.getX() + 0.5 + random.nextGaussian() * 2.6, ceil - 2 - random.nextInt(4), spot.getZ() + 0.5 + random.nextGaussian() * 2.6), Vec3.ZERO);
			}
			hollow(ceil);
		} else if (seconds == 11) {
			mound();
			state.left = 0;
		}
	}

	/** The hole it leaves behind. */
	private void hollow(int ceil) {
		for (BlockPos pos : BlockPos.betweenClosed(spot.getX() - 4, ceil, spot.getZ() - 4, spot.getX() + 4, ceil + 4, spot.getZ() + 4)) {
			double d = Math.hypot(pos.getX() - spot.getX(), pos.getZ() - spot.getZ());
			BlockState there = level.getBlockState(pos);
			if (d + (pos.getY() - ceil) * 0.8 + random.nextDouble() < 4.6 && (there.is(LostWorld.ANCIENT_ICE) || there.is(LostWorld.SUNLIT_ICE) || there.is(Blocks.PACKED_ICE) || there.is(Blocks.BLUE_ICE))) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}
		}
	}

	/** Ice with something in it that has not moved for a very long time. */
	private void mound() {
		Dinosaur beast = ANCIENTS.get(random.nextInt(ANCIENTS.size())).create(level);
		if (beast == null) {
			return;
		}
		double wide = beast.getBbWidth() * 0.5 + 1.9;
		double tall = beast.getBbHeight() + 1.4;
		int reach = Mth.ceil(wide) + 3;
		for (BlockPos pos : BlockPos.betweenClosed(spot.offset(-reach, -1, -reach), spot.offset(reach, Mth.ceil(tall), reach))) {
			BlockState there = level.getBlockState(pos);
			if (!there.isAir() && !crushed(there)) {
				continue;
			}
			double d = Math.hypot(pos.getX() - spot.getX(), pos.getZ() - spot.getZ()) + 0.7 * Noise.at(cavern.seed + 501, pos.getX() * 0.5, pos.getZ() * 0.5);
			double h = pos.getY() - spot.getY();
			if (d < wide && h < tall - Math.pow(d / wide, 3) * 2) {
				level.setBlock(pos, LostWorld.CLEAR_ICE.defaultBlockState(), Block.UPDATE_CLIENTS);
			} else if (h < 2.4 - (d - wide) * 1.1 + random.nextDouble() - 0.6 && !level.isEmptyBlock(pos.below())) {
				level.setBlock(pos, (random.nextInt(3) == 0 ? Blocks.PACKED_ICE : LostWorld.ANCIENT_ICE).defaultBlockState(), Block.UPDATE_CLIENTS);
			}
		}
		float yaw = random.nextFloat() * 360;
		beast.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0);
		beast.setYBodyRot(yaw);
		beast.setYHeadRot(yaw);
		// Old blood: better gifts than anything that is born today.
		beast.setGenes(Genes.gifted(random, Fate.at(level, cavern) == Fate.KEPT ? 7 : 5));
		beast.setFrozen(true);
		level.addFreshEntity(beast);
		level.playSound(null, spot, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3, 0.5F);
		level.sendParticles(ParticleTypes.CLOUD, spot.getX() + 0.5, spot.getY() + 1, spot.getZ() + 0.5, 120, 4, 1, 4, 0.1);
		for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, new AABB(spot).inflate(wide), one -> one != beast)) {
			near.hurt(level.damageSources().inWall(), 12);
			Vec3 off = near.position().subtract(spot.getCenter()).multiply(1, 0, 1).normalize();
			near.teleportTo(spot.getX() + 0.5 + off.x * (wide + 3), spot.getY() + 2.5, spot.getZ() + 0.5 + off.z * (wide + 3));
		}
	}

	// ---- flood and regrowth ------------------------------------------------------------------------------------

	private void rise(ServerPlayer player) {
		boolean high = seconds > 70 && state.left > 1600;
		for (int i = 0; i < 70; i++) {
			int x = player.getBlockX() + random.nextInt(129) - 64;
			int z = player.getBlockZ() + random.nextInt(129) - 64;
			if (!loaded(x, z)) {
				continue;
			}
			Column c = cavern.column(x, z);
			if (!c.open() || c.fluid != Fluid.WATER || c.fallTop > c.fluidLevel || c.zone != Zone.RIVER && c.zone != Zone.LAKE) {
				continue;
			}
			BlockPos top = new BlockPos(x, c.fluidLevel + 1, z);
			if (!level.getFluidState(top.below()).is(net.minecraft.tags.FluidTags.WATER)) {
				continue;
			}
			if (level.isEmptyBlock(top)) {
				HighWaterBlock.pour(level, top, 12);
			} else if (high && level.getBlockState(top).is(LostWorld.HIGH_WATER)) {
				HighWaterBlock.pour(level, top.above(), 8);
			}
		}
	}

	/** Silt and ash feed the ground: a while later everything is green. */
	private void bloom(ServerPlayer player) {
		for (int i = 0; i < 420; i++) {
			int x = player.getBlockX() + random.nextInt(97) - 48;
			int z = player.getBlockZ() + random.nextInt(97) - 48;
			if (!level.hasChunk(x >> 4, z >> 4) || !walkable(x, z)) {
				continue;
			}
			BlockPos pos = new BlockPos(x, cavern.column(x, z).floor + 1, z);
			BlockState plant = (random.nextInt(3) == 0 ? LostWorld.DAWN_BLOOM : LostWorld.HORSETAIL).defaultBlockState();
			if (level.isEmptyBlock(pos) && Season.untouched(level, pos.below()) && plant.canSurvive(level, pos)) {
				level.setBlockAndUpdate(pos, plant);
				level.sendParticles(ParticleTypes.HAPPY_VILLAGER, x + 0.5, pos.getY() + 0.5, z + 0.5, 3, 0.3, 0.3, 0.3, 0);
			}
		}
	}
}
