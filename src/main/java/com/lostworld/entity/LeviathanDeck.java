package com.lostworld.entity;

import java.util.List;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Standing on a moving back: the body as ground for one walker, and the ride itself. */
public final class LeviathanDeck {
	private static final double CELL = 0.5;
	/** The walker was carried a tick ago: a jump does not end the ride. */
	private static boolean aboard;

	private LeviathanDeck() {
	}

	/** The hull near a walker as columns half a block wide. */
	public static void collect(Level level, Entity who, AABB area, List<VoxelShape> out) {
		for (Leviathan beast : Leviathan.SEEN) {
			if (beast.isRemoved() || beast.level() != level || beast.deck == null || Math.abs(beast.deck.x - who.getX()) > 60 || Math.abs(beast.deck.z - who.getZ()) > 60 || area.minY > beast.deck.y + 12 || area.maxY < beast.deck.y - 14) {
				continue;
			}
			AABB body = who.getBoundingBox();
			for (double x = Math.floor(area.minX / CELL) * CELL; x < area.maxX; x += CELL) {
				for (double z = Math.floor(area.minZ / CELL) * CELL; z < area.maxZ; z += CELL) {
					Vec3 at = Leviathan.in(beast.deck, beast.deckYaw, new Vec3(x + CELL / 2, beast.deck.y, z + CELL / 2));
					double top = LeviathanShape.deck(at.x, at.z);
					if (Double.isNaN(top)) {
						continue;
					}
					top += beast.deck.y;
					double low = LeviathanShape.belly(at.x, at.z) + beast.deck.y;
					// The ground may have risen a little into whoever stands on it: they are lifted later, not swallowed now.
					if (top > body.minY && top < body.minY + 1 && x < body.maxX && x + CELL > body.minX && z < body.maxZ && z + CELL > body.minZ) {
						top = body.minY;
					}
					if (top > area.minY && low < area.maxY && top > low) {
						out.add(Shapes.create(new AABB(x, low, z, x + CELL, top, z + CELL)));
					}
				}
			}
		}
	}

	/** Takes a walker along with the beast. Called once a tick after everything has moved. Returns the turn in degrees. */
	public static float carry(Leviathan beast, Entity who) {
		Vec3 now = beast.position();
		float yaw = beast.getYRot();
		Vec3 was = beast.deck == null ? now : beast.deck;
		float wasYaw = beast.deck == null ? yaw : beast.deckYaw;
		beast.deck = now;
		beast.deckYaw = yaw;
		boolean rode = aboard;
		aboard = false;
		beast.trodden = false;
		if (who.isPassenger() || who.noPhysics || who instanceof net.minecraft.world.entity.player.Player player && player.getAbilities().flying) {
			return 0;
		}
		Vec3 at = Leviathan.in(was, wasYaw, who.position());
		double top = LeviathanShape.deck(at.x, at.z);
		if (Double.isNaN(top)) {
			return 0;
		}
		double low = LeviathanShape.belly(at.x, at.z);
		double over = at.y - top;
		if (over > (rode ? 3 : who.isInWater() ? 1.6 : 0.4) || at.y + who.getBbHeight() < low) {
			return 0;
		}
		aboard = over > -1;
		beast.trodden = at.z < -16;
		double y = at.y;
		double x = at.x;
		if (over < 0) {
			if (over > -3) {
				y = top;
			} else {
				// Deep inside: out at the side.
				x += Math.signum(at.x == 0 ? 1 : at.x) * 0.6;
			}
		}
		Vec3 to = Leviathan.out(now, yaw, x, y, at.z);
		who.setPos(to.x, to.y, to.z);
		return Mth.wrapDegrees(yaw - wasYaw);
	}
}
