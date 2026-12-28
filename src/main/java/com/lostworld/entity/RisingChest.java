package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** A chest of Ashfang's hidden hoard on its way up: the ground shakes, then it pushes through the floor and becomes a real chest. */
public class RisingChest extends Entity {
	/** Ticks of shaking before the first chest appears. */
	public static final int RUMBLE = 70;
	private static final int CLIMB = 46;
	private static final EntityDataAccessor<Integer> AGE = SynchedEntityData.defineId(RisingChest.class, EntityDataSerializers.INT);
	private static final EntityDataAccessor<Integer> TURN = SynchedEntityData.defineId(RisingChest.class, EntityDataSerializers.INT);
	/** 0 is the middle one, which holds the sword. */
	private int number;

	public RisingChest(EntityType<? extends RisingChest> type, Level level) {
		super(type, level);
		noPhysics = true;
		setNoGravity(true);
	}

	/** Opens the hoard around the middle of the arena. */
	static void open(ServerLevel level, Vec3 middle) {
		for (int i = 0; i < 5; i++) {
			double a = i * Math.PI / 2 + Math.PI / 4;
			double r = i == 0 ? 0 : 6.5;
			BlockPos pos = BlockPos.containing(middle.x + Math.cos(a) * r, middle.y + 5, middle.z + Math.sin(a) * r);
			for (int k = 0; k < 14 && level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty(); k++) {
				pos = pos.below();
			}
			RisingChest chest = new RisingChest(LostWorld.RISING_CHEST, level);
			chest.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
			chest.number = i;
			Direction out = i == 0 ? Direction.SOUTH : Direction.getNearest(Math.cos(a), 0, Math.sin(a) * 0.9);
			chest.entityData.set(TURN, out.get2DDataValue());
			chest.entityData.set(AGE, i == 0 ? -56 : -(i - 1) * 12);
			level.addFreshEntity(chest);
		}
		for (Player player : level.players()) {
			if (player.distanceToSqr(middle) < 80 * 80) {
				player.displayClientMessage(Component.translatable("entity.lostworld.hoard"), true);
			}
		}
	}

	public BlockState chest() {
		return Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.from2DDataValue(entityData.get(TURN)));
	}

	/** 0 while it is still buried, 1 when it stands on the floor. */
	public float risen(float partial) {
		float f = Mth.clamp((entityData.get(AGE) + partial - RUMBLE) / CLIMB, 0, 1);
		return f * f * (3 - 2 * f);
	}

	/** How hard the ground shakes around it, 0 to 1. */
	public float shake() {
		int age = entityData.get(AGE);
		return age < 0 ? 0.7F : Math.min(1, age / 20F) * Mth.clamp((RUMBLE + CLIMB - age) / 24F, 0, 1);
	}

	@Override
	protected void defineSynchedData(SynchedEntityData.Builder builder) {
		builder.define(AGE, 0);
		builder.define(TURN, 0);
	}

	@Override
	public void tick() {
		if (!(level() instanceof ServerLevel server)) {
			return;
		}
		int age = entityData.get(AGE) + 1;
		entityData.set(AGE, age);
		BlockPos pos = blockPosition();
		BlockState ground = server.getBlockState(pos.below());
		if (ground.isAir()) {
			ground = Blocks.BLACKSTONE.defaultBlockState();
		}
		BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
		if (number == 1 && age % 12 == 0) {
			server.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.2F, 0.4F + random.nextFloat() * 0.15F);
			server.sendParticles(dust, getX(), getY() + 0.1, getZ(), 60, 7, 0.1, 7, 0.1);
		}
		if (age == RUMBLE) {
			server.playSound(null, pos, SoundEvents.DEEPSLATE_BREAK, SoundSource.BLOCKS, 2, 0.5F);
			server.sendParticles(ParticleTypes.LAVA, getX(), getY() + 0.2, getZ(), 8, 0.4, 0.1, 0.4, 0);
		}
		if (age >= RUMBLE) {
			server.sendParticles(dust, getX(), getY() + 0.1, getZ(), 8, 0.5, 0.05, 0.5, 0.12);
			if (age % 6 == 0) {
				server.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.7F, 0.5F);
			}
		}
		if (age >= RUMBLE + CLIMB) {
			server.setBlockAndUpdate(pos, chest());
			if (server.getBlockEntity(pos) instanceof ChestBlockEntity chest) {
				chest.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, LostWorld.id(number == 0 ? "chests/ashfang_treasure" : "chests/ashfang_hoard")), random.nextLong());
			}
			server.playSound(null, pos, number == 0 ? SoundEvents.UI_TOAST_CHALLENGE_COMPLETE : SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1, 0.9F);
			server.sendParticles(number == 0 ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.FLAME, getX(), getY() + 0.8, getZ(), 30, 0.5, 0.4, 0.5, 0.05);
			discard();
		}
	}

	@Override
	public boolean shouldRenderAtSqrDistance(double distance) {
		return distance < 96 * 96;
	}

	@Override
	protected void readAdditionalSaveData(CompoundTag tag) {
		number = tag.getInt("Number");
		entityData.set(AGE, tag.getInt("Age"));
		entityData.set(TURN, tag.getInt("Turn"));
	}

	@Override
	protected void addAdditionalSaveData(CompoundTag tag) {
		tag.putInt("Number", number);
		tag.putInt("Age", entityData.get(AGE));
		tag.putInt("Turn", entityData.get(TURN));
	}
}
