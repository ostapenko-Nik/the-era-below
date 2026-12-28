package com.lostworld.entity;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import com.lostworld.LostWorld;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Where a long swimmer can be hit. The game knows one upright box per animal, which is all they need to move about, but blows and
 * arrows are meant for the whole body: these boxes turn and tilt with it.
 */
public record Hull(Dinosaur beast, Vec3 joint, List<AABB> boxes, float yaw, float pitch, double scale) {
	/** No body reaches further than this from its middle. */
	private static final double REACH = 20;

	/** Null for everybody whose one box is enough. */
	public static Hull of(Entity entity) {
		if (!(entity instanceof Dinosaur beast) || beast.shape == null) {
			return null;
		}
		float tilt = !beast.isInWater() || beast.frozen() ? 0 : beast.getType() == LostWorld.GIANT_SQUID ? 0.95F : 0.9F;
		double scale = beast.getScale();
		return new Hull(beast, beast.position().add(0, beast.shape.up() * scale, 0), beast.shape.boxes(), beast.yBodyRot * Mth.DEG_TO_RAD, beast.getXRot() * tilt * Mth.DEG_TO_RAD, scale);
	}

	static HullShapes.Shape shape(Entity entity) {
		return HullShapes.ALL.get(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).getPath());
	}

	private Vec3 inside(Vec3 point) {
		return point.subtract(joint).yRot(yaw).xRot(pitch).scale(1 / scale);
	}

	private Vec3 outside(Vec3 point) {
		return point.scale(scale).xRot(-pitch).yRot(-yaw).add(joint);
	}

	/** Where a straight line first meets the body, or null. */
	public Vec3 clip(Vec3 from, Vec3 to, double margin) {
		Vec3 a = inside(from);
		Vec3 b = inside(to);
		Vec3 best = null;
		for (AABB box : boxes) {
			AABB wide = box.inflate(margin / scale);
			if (wide.contains(a)) {
				return from;
			}
			Optional<Vec3> hit = wide.clip(a, b);
			if (hit.isPresent() && (best == null || hit.get().distanceToSqr(a) < best.distanceToSqr(a))) {
				best = hit.get();
			}
		}
		return best == null ? null : outside(best);
	}

	/** The point of the body closest to this one. */
	public Vec3 nearest(Vec3 to) {
		Vec3 a = inside(to);
		Vec3 best = null;
		for (AABB box : boxes) {
			Vec3 p = new Vec3(Mth.clamp(a.x, box.minX, box.maxX), Mth.clamp(a.y, box.minY, box.maxY), Mth.clamp(a.z, box.minZ, box.maxZ));
			if (best == null || p.distanceToSqr(a) < best.distanceToSqr(a)) {
				best = p;
			}
		}
		return outside(best);
	}

	/** An upright box around all of it. */
	public AABB bounds() {
		AABB all = null;
		for (AABB box : boxes) {
			for (int i = 0; i < 8; i++) {
				Vec3 p = outside(new Vec3((i & 1) == 0 ? box.minX : box.maxX, (i & 2) == 0 ? box.minY : box.maxY, (i & 4) == 0 ? box.minZ : box.maxZ));
				all = all == null ? new AABB(p, p) : all.minmax(new AABB(p, p));
			}
		}
		return all;
	}

	/** Puts a body in place of what the game has found on this line, if one is closer. */
	public static EntityHitResult closest(Entity viewer, Vec3 from, Vec3 to, AABB search, Predicate<Entity> wanted, double margin, double limit, EntityHitResult found) {
		double best = found == null ? limit : Math.min(limit, found.getLocation().distanceToSqr(from));
		for (Dinosaur beast : viewer.level().getEntitiesOfClass(Dinosaur.class, search.inflate(REACH), one -> one.shape != null && one != viewer && wanted.test(one))) {
			if (beast.getRootVehicle() == viewer.getRootVehicle()) {
				continue;
			}
			Vec3 hit = of(beast).clip(from, to, margin);
			if (hit != null && hit.distanceToSqr(from) < best) {
				best = hit.distanceToSqr(from);
				found = new EntityHitResult(beast, hit);
			}
		}
		return found;
	}
}
