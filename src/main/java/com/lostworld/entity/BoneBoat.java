package com.lostworld.entity;

import com.lostworld.LostWorld;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** A keel of ribs covered with hide: light, quick, and tough enough to be rammed from below a few times. */
public class BoneBoat extends Boat {
	private int rams;

	public BoneBoat(EntityType<? extends BoneBoat> type, Level level) {
		super(type, level);
		blocksBuilding = true;
	}

	@Override
	public Item getDropItem() {
		return LostWorld.BONE_BOAT;
	}

	@Override
	public void tick() {
		super.tick();
		if (isControlledByLocalInstance() && isInWater() && getPaddleState(0) && getPaddleState(1)) {
			Vec3 v = getDeltaMovement();
			if (v.horizontalDistance() < 0.62) {
				setDeltaMovement(v.x * 1.045, v.y, v.z * 1.045);
			}
		}
	}

	/** Struck by the lord of the sea. True when it breaks apart. */
	boolean rammed() {
		return ++rams >= 4;
	}
}
