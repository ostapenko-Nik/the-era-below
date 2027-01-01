package com.lostworld.shots;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.lostworld.LostWorld;
import com.lostworld.world.Cavern;
import com.lostworld.world.CavernHost;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

/**
 * Reads shots.txt in the run directory, one shot per line:
 * {@code name  u v height  u v height}   camera and target in cavern coordinates, heights above the floor ("=" for absolute)
 * {@code name  mob type}                 close-up of the nearest animal of that type
 * {@code name  pose type u v distance [ACTION tick]}  a fresh animal, optionally caught in the middle of a move
 * {@code name  guide chapter entry spread}  the field journal
 * {@code name  tab advancement}          the advancements, at the tab that grows from this one
 * {@code name  site KIND number distance height}  something on the glacier
 * {@code name  map} the unfolded map, {@code name  hand} the map in hand
 * {@code name  watch seconds}            how far every kind of animal moves in that time
 * {@code name  play rope|ride|boss|egg} a scripted scene with real input
 * {@code name  run command}              runs a command and logs its output
 */
public class ShotBot {
	private int waited;
	private boolean hidden;
	private net.minecraft.client.gui.screens.Screen asked;
	private static final long SEED = Long.getLong("shots.seed", 20090701L);
	private final List<String[]> shots = new ArrayList<>();
	private boolean started;
	private Entity posed;
	private final java.util.Map<Entity, double[]> watched = new java.util.HashMap<>();
	private int watching;
	private int leafy;
	private int sampled;
	private volatile Entity chased;
	private double chase;
	private int film = 50;
	private int index = -1;
	private int ticks;
	private int calm;
	private int moving;
	private volatile boolean placed;
	private volatile boolean skip;

	public void begin() {
		try {
			for (String line : Boolean.getBoolean("shots.guest") ? List.<String>of() : Files.readAllLines(Path.of("shots.txt"))) {
				if (!line.isBlank() && !line.startsWith("#")) {
					shots.add(line.trim().split("\\s+"));
				}
			}
		} catch (IOException e) {
			throw new IllegalStateException(e);
		}
		com.lostworld.client.platform.ClientPlatform.eachTick(this::tick);
	}

	private void tick(Minecraft client) {
		// Out of sight, and the mouse stays with whoever sits at the computer.
		if (!hidden) {
			hidden = true;
			org.lwjgl.glfw.GLFW.glfwSetWindowPos(client.getWindow().getWindow(), 12000, 100);
		}
		if (client.mouseHandler.isMouseGrabbed()) {
			client.mouseHandler.releaseMouse();
		}
		if (Boolean.getBoolean("shots.guest")) {
			Heights.visit(client);
			return;
		}
		if (client.level == null) {
			if (client.screen != asked && client.screen != null) {
				asked = client.screen;
				StringBuilder words = new StringBuilder();
				asked.children().forEach(one -> words.append(one instanceof net.minecraft.client.gui.components.AbstractWidget widget ? widget.getMessage().getString() + " | " : ""));
				System.out.println("SHOT SCREEN " + asked.getClass().getName() + ": " + asked.getTitle().getString() + " / " + words);
			}
		}
		if (!started) {
			if (client.screen instanceof TitleScreen && client.getOverlay() == null) {
				started = true;
				String name = "shots" + SEED;
				if (client.getLevelSource().levelExists(name)) {
					client.createWorldOpenFlows().openWorld(name, client::stop);
				} else {
					client.createWorldOpenFlows().createFreshLevel(name,
						new LevelSettings(name, GameType.SPECTATOR, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
						new WorldOptions(SEED, true, false), WorldPresets::createNormalWorldDimensions, client.screen);
				}
			}
			return;
		}
		MinecraftServer server = client.getSingleplayerServer();
		if (client.player == null || server == null) {
			return;
		}
		if (client.player.isDeadOrDying()) {
			client.player.respawn();
			client.setScreen(null);
			return;
		}
		if (index < 0) {
			client.options.hideGui = true;
			client.options.pauseOnLostFocus = false;
			next(client, server);
			return;
		}
		if (client.screen instanceof net.minecraft.client.gui.screens.PauseScreen) {
			client.setScreen(null);
		}
		ticks++;
		if (chased != null && placed) {
			// Flies along, looking at the animal from the side.
			server.execute(() -> {
				if (chased != null) {
					double a = Math.toRadians(chased.getYRot() + 90 + 35);
					ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
					look(player, new double[] {chased.getX() + Math.cos(a) * chase, chased.getY() + chase * (film > 50 ? 0.7 : 0.35), chased.getZ() + Math.sin(a) * chase},
						new double[] {chased.getX(), chased.getY() + chased.getBbHeight() / 2, chased.getZ()});
				}
			});
			int step = film > 50 ? 40 : 9;
			if (ticks > 60 && ticks % step == 0) {
				System.out.println("SHOT FRAME " + shots.get(index)[0] + (ticks / step - 6 + (film > 50 ? 5 : 0)) + " " + describe());
				Screenshot.grab(client.gameDirectory, shots.get(index)[0] + (ticks / step - 6 + (film > 50 ? 5 : 0)) + ".png", client.getMainRenderTarget(), text -> { });
			}
			if (ticks > 60 + film) {
				chased = null;
				film = 50;
				next(client, server);
			}
			return;
		}
		if (shots.get(index)[1].equals("hand")) {
			client.player.getInventory().selected = 0;
		}
		if (shots.get(index)[1].equals("play")) {
			boolean falls = Depths.PLAYS.contains(shots.get(index)[2]);
			if (ticks < (falls ? 2 : 50) && !(placed && loaded(client) && (falls || client.player.onGround())) && waited++ < 2400) {
				// The play starts once its stage is there.
				ticks = 0;
			}
			String play = shots.get(index)[2];
			if (placed && (Depths.PLAYS.contains(play) ? Depths.tick(client, server, play, shots.get(index)[0], ticks) : Scenes.tick(client, server, play, shots.get(index)[0], ticks))) {
				next(client, server);
			}
			return;
		}
		if (watching > 0) {
			server.execute(() -> watch(server.overworld()));
			return;
		}
		calm = placed && ticks > 60 && loaded(client) && client.levelRenderer.hasRenderedAllSections() ? calm + 1 : 0;
		String[] now = shots.get(index);
		if (!skip && calm > 60 && now[1].equals("pose") && now.length > 7) {
			if (moving++ == 0) {
				server.execute(() -> ((com.lostworld.entity.Dinosaur) posed).act(com.lostworld.entity.Dinosaur.Action.valueOf(now[6])));
			}
			if (moving < Integer.parseInt(now[7]) + 2) {
				return;
			}
		}
		if (Tides.busy || Grove.busy) {
			ticks = Math.min(ticks, 100);
			return;
		}
		if (skip || calm > 60 || ticks > 3000) {
			if (!skip) {
				Screenshot.grab(client.gameDirectory, shots.get(index)[0] + ".png", client.getMainRenderTarget(), text -> { });
				System.out.println("SHOT " + shots.get(index)[0] + " after " + ticks + " ticks, fps " + client.getFps());
			}
			next(client, server);
		}
	}

	/** Chunks near the camera have arrived; an empty world also counts as fully rendered. */
	private static boolean loaded(Minecraft client) {
		int cx = client.player.chunkPosition().x;
		int cz = client.player.chunkPosition().z;
		for (int x = -7; x <= 7; x++) {
			for (int z = -7; z <= 7; z++) {
				if (!client.level.getChunkSource().hasChunk(cx + x, cz + z)) {
					return false;
				}
			}
		}
		return true;
	}

	private String describe() {
		if (!(chased instanceof com.lostworld.entity.Dinosaur one)) {
			return "";
		}
		StringBuilder out = new StringBuilder();
		for (com.lostworld.entity.Dinosaur d : server(one).getEntitiesOfClass(com.lostworld.entity.Dinosaur.class, one.getBoundingBox().inflate(50, 30, 50), x -> !(x instanceof com.lostworld.entity.Pteranodon))) {
			out.append(String.format(java.util.Locale.ROOT, "%s%s#%d hp%.0f/%.0f %s w%d d%.0f%s; ", d == one ? "*" : "", d.getType().toShortString(), d.getId(), d.getHealth(), d.getMaxHealth(), d.action(), d.rivalry().wins(), d.distanceTo(one), d.getTarget() == null ? "" : "->" + d.getTarget().getId()));
		}
		return out.toString();
	}

	private static net.minecraft.world.level.Level server(Entity one) {
		return one.level();
	}

	private void next(Minecraft client, MinecraftServer server) {
		if (++index >= shots.size()) {
			System.out.println("SHOTS DONE");
			client.stop();
			return;
		}
		ticks = 0;
		calm = 0;
		moving = 0;
		placed = false;
		skip = false;
		String[] shot = shots.get(index);
		if (shot[1].equals("guide")) {
			com.lostworld.client.GuideScreen.openAt(Integer.parseInt(shot[2]), Integer.parseInt(shot[3]), Integer.parseInt(shot[4]));
			placed = true;
			return;
		}
		if (shot[1].equals("tab")) {
			var known = client.getConnection().getAdvancements();
			client.setScreen(new net.minecraft.client.gui.screens.advancements.AdvancementsScreen(known));
			known.setSelectedTab(known.get(com.lostworld.LostWorld.id(shot[2])), true);
			placed = true;
			return;
		}
		client.setScreen(null);
		client.options.hideGui = !shot[1].equals("hand");
		if (shot[1].equals("map")) {
			com.lostworld.client.MapScreen.open(client.player.getInventory().getItem(0));
			placed = true;
			return;
		}
		server.execute(() -> {
			try {
				place(server, shot);
			} catch (RuntimeException e) {
				e.printStackTrace();
				skip = true;
			}
			placed = true;
		});
	}

	private void place(MinecraftServer server, String[] shot) {
		ServerLevel level = server.overworld();
		ServerPlayer player = server.getPlayerList().getPlayers().getFirst();
		if (shot[1].equals("run")) {
			server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), String.join(" ", List.of(shot).subList(2, shot.length)));
			skip = true;
			return;
		}
		Cavern cavern = ((CavernHost) level.getChunkSource().getGenerator().getBiomeSource()).lostworld$getLocator().cellAt(Integer.getInteger("shots.x", 0), Integer.getInteger("shots.z", 0));
		if (index == 0) {
			System.out.printf("CAVERN centre %d %d top %d shaft %.0f %.0f%n", cavern.centerX, cavern.centerZ, cavern.top, cavern.shaft.x(), cavern.shaft.z());
		}
		if (shot[1].equals("census")) {
			// name census zone: clears the beasts, lets the population fill up as in 30 minutes, counts who came
			Depths.census(server, player, cavern, shot[2]);
			return;
		}
		if (shot[1].equals("lairs")) {
			Depths.lairs(server, player);
			return;
		}
		switch (shot[1]) {
			case "at" -> Tides.at(server, player, shot);
			case "solve" -> Tides.solve(server, player);
			case "fight" -> Tides.fight(server, player, shot);
			case "carry" -> Tides.carry(server, player);
			case "song" -> Tides.song(server, player);
			case "press" -> Tides.press(server, player, shot);
			case "aim" -> Tides.aim(server, player, shot);
			case "boxes" -> server.execute(() -> net.minecraft.client.Minecraft.getInstance().execute(() -> net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher().setRenderHitBoxes(true)));
			case "page" -> server.execute(() -> net.minecraft.client.Minecraft.getInstance().execute(() -> com.lostworld.client.PageScreen.open(Integer.parseInt(shot[2]), net.minecraft.network.chat.Component.translatable("gui.lostworld.page.way", net.minecraft.network.chat.Component.translatable("gui.lostworld.way.1"), 450))));
			default -> { }
		}
		if (java.util.Set.of("at", "solve", "carry", "fight", "song", "press", "page", "aim", "boxes").contains(shot[1])) {
			return;
		}
		if (shot[1].equals("sea")) {
			Depths.sea(server, player, shot);
			return;
		}
		if (shot[1].equals("halls")) {
			// name halls n: how many chambers the ice hides, and the n-th of them from inside
			List<net.minecraft.world.phys.Vec3> halls = com.lostworld.world.GlacierBuilder.halls(cavern, cavern.seed, 520);
			System.out.println("SHOT HALLS " + halls.size());
			if (halls.isEmpty()) {
				skip = true;
				return;
			}
			net.minecraft.world.phys.Vec3 hall = halls.get(Integer.parseInt(shot[2]) % halls.size());
			System.out.println("SHOT HALL " + hall);
			for (int i = -12; i <= 12; i += 4) {
				StringBuilder row = new StringBuilder("SHOT HALLROW ");
				for (int k = -12; k <= 12; k += 4) {
					Cavern.Column c = cavern.column((int) hall.x + i, (int) hall.z + k);
					row.append(c.floor).append('/').append(c.ceil).append('/').append(c.roof).append(' ');
				}
				System.out.println(row);
			}
			player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
			player.teleportTo(level, hall.x + 8, hall.y + 3, hall.z + 4, 116, 8);
			return;
		}
		if (shot[1].equals("oldmap")) {
			// A map as the first version of the mod drew it, without the way to the sea.
			net.minecraft.world.item.ItemStack map = new net.minecraft.world.item.ItemStack(LostWorld.CAVERN_MAP);
			com.lostworld.item.CavernMapItem.draw(level, cavern, map);
			java.util.Map<String, net.minecraft.world.item.component.MapDecorations.Entry> marks = new java.util.LinkedHashMap<>(map.get(net.minecraft.core.component.DataComponents.MAP_DECORATIONS).decorations());
			System.out.println("SHOT GATE new " + marks.remove("sinkhole"));
			map.set(net.minecraft.core.component.DataComponents.MAP_DECORATIONS, new net.minecraft.world.item.component.MapDecorations(marks));
			player.getInventory().setItem(0, map);
			player.teleportTo(level, cavern.shaft.x(), 100, cavern.shaft.z(), 0, 0);
			return;
		}
		if (shot[1].equals("gate")) {
			com.lostworld.world.Cavern.Point gate = com.lostworld.world.SeaGate.of(cavern);
			// name gate distance height degrees [target height]: all from the water over the middle of the funnel
			player.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
			Cavern.Column c = cavern.column((int) gate.x(), (int) gate.z());
			double turn = Math.toRadians(Double.parseDouble(shot[4]));
			double far = Double.parseDouble(shot[2]);
			double high = Double.parseDouble(shot[3]);
			double pitch = Math.toDegrees(Math.atan2(high + 1.6 - (shot.length > 5 ? Double.parseDouble(shot[5]) : -2), far));
			System.out.println("SHOT GATE floor " + c.floor + " water " + c.fluidLevel);
			player.teleportTo(level, gate.x() + 0.5 + Math.cos(turn) * far, c.fluidLevel + high, gate.z() + 0.5 + Math.sin(turn) * far, (float) Math.toDegrees(turn) + 90, (float) pitch);
			return;
		}
		if (shot[1].equals("chest")) {
			// name chest table n distance height degrees: the n-th chest of a kind, looked at from one side (0 is its front)
			if (!Depths.chest(server, player, cavern, shot)) {
				skip = true;
			}
			return;
		}
		if (shot[1].equals("chart")) {
			ServerLevel sea = server.getLevel(LostWorld.SEA_LEVEL);
			com.lostworld.world.SeaShape shape = Depths.shape(sea);
			com.lostworld.world.SeaShape.Place spring = shape.spring(0, 0);
			net.minecraft.world.item.ItemStack chart = new net.minecraft.world.item.ItemStack(LostWorld.SEA_CHART);
			long begun = System.nanoTime();
			com.lostworld.item.SeaChartItem.draw(sea, shape, spring.x() + 15, spring.z(), chart);
			System.out.println("SHOT CHART ms " + (System.nanoTime() - begun) / 1000000 + " " + chart.get(net.minecraft.core.component.DataComponents.MAP_DECORATIONS).decorations().keySet());
			player.getInventory().setItem(0, chart);
			player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
			player.teleportTo(sea, spring.x() + 15, 60, spring.z(), 0, 0);
			return;
		}
		if (shot[1].equals("seamap")) {
			Depths.map(server);
			skip = true;
			return;
		}
		if (player.serverLevel() != level) {
			player.teleportTo(level, cavern.centerX, 0, cavern.centerZ, 0, 0);
		}
		if (shot[1].equals("heights")) {
			// Real heights and biomes around a place: "heights cavern-relative x, z, step".
			int hx = (int) cavern.shaft.x() + Integer.parseInt(shot[2]);
			int hz = (int) cavern.shaft.z() + Integer.parseInt(shot[3]);
			int by = Integer.parseInt(shot[4]);
			for (int j = 0; j < 24; j++) {
				StringBuilder row = new StringBuilder();
				for (int i = 0; i < 24; i++) {
					level.getChunk((hx + i * by) >> 4, (hz + j * by) >> 4);
					row.append(String.format("%4d", level.getHeight(Heightmap.Types.OCEAN_FLOOR, hx + i * by, hz + j * by)));
				}
				System.out.println("SHOT HEIGHTS " + row);
			}
			System.out.println("SHOT HEIGHTS biome " + level.getBiome(new BlockPos(hx, 100, hz)).unwrapKey().orElseThrow().location());
			skip = true;
			return;
		}
		if (shot[1].equals("speed")) {
			// Time to generate a block of fresh chunks at an offset from the centre: "speed x z".
			for (int warm = 0; warm < 2; warm++) {
				long begun = System.nanoTime();
				for (int i = 0; i < 10; i++) {
					for (int j = 0; j < 10; j++) {
						level.getChunk((cavern.centerX + Integer.parseInt(shot[2]) >> 4) + i + warm * 24, (cavern.centerZ + Integer.parseInt(shot[3]) >> 4) + j);
					}
				}
				System.out.println("SHOT SPEED " + shot[2] + " " + shot[3] + " ms per chunk " + (System.nanoTime() - begun) / 100000000);
			}
			skip = true;
			return;
		}
		if (shot[1].equals("grove")) {
			// name grove seconds: animals crossing the thickest wood
			Grove.run(level, player, cavern, Integer.parseInt(shot[2]), shot.length > 3 ? Integer.parseInt(shot[3]) : -1);
			return;
		}
		if (shot[1].equals("neighbours")) {
			// name neighbours cells [seconds]: cave biomes of other mods that lie against the caverns of the cells around
			Neighbours.scan(level, Integer.parseInt(shot[2]));
			skip = true;
			return;
		}
		if (shot[1].equals("border")) {
			// name border x z chunks: generates the chunks around and looks for what other mods have put where it does not belong
			Neighbours.border(level, Integer.parseInt(shot[2]), Integer.parseInt(shot[3]), Integer.parseInt(shot[4]));
			skip = true;
			return;
		}
		if (shot[1].equals("links")) {
			Neighbours.links(level, player);
			skip = true;
			return;
		}
		if (shot[1].equals("audit")) {
			Audit.run(level, cavern, Integer.parseInt(shot[2]));
			skip = true;
			return;
		}
		if (shot[1].equals("play")) {
			waited = 0;
			if (Depths.PLAYS.contains(shot[2])) {
				Depths.set(server, player, cavern, shot[2]);
			} else {
				Scenes.set(level, player, cavern, shot[2]);
			}
			return;
		}
		if (shot[1].equals("watch")) {
			watched.clear();
			watching = Integer.parseInt(shot[2]) * 20;
			return;
		}
		if (shot[1].equals("hand")) {
			net.minecraft.world.item.ItemStack map = new net.minecraft.world.item.ItemStack(LostWorld.CAVERN_MAP);
			com.lostworld.item.CavernMapItem.draw(level, cavern, map);
			player.setGameMode(GameType.CREATIVE);
			player.getAbilities().flying = true;
			player.onUpdateAbilities();
			player.getInventory().setItem(0, map);
			return;
		}
		if (shot[1].equals("path")) {
			double[] a = point(level, cavern, shot, 2);
			double[] b = point(level, cavern, shot, 5);
			System.out.println("SHOT PATH " + shot[0] + " " + PathCheck.run(level, BlockPos.containing(a[0], a[1], a[2]), BlockPos.containing(b[0], b[1], b[2])));
			skip = true;
			return;
		}
		double[] eye;
		double[] target;
		if (shot[1].equals("ores")) {
			// Counts ore per chunk around the player, all and touching open air.
			java.util.Map<String, int[]> found = new java.util.TreeMap<>();
			BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
			BlockPos centre = player.blockPosition();
			for (int x = -48; x < 48; x++) {
				for (int z = -48; z < 48; z++) {
					for (int y = -60; y < 60; y++) {
						pos.set(centre.getX() + x, y, centre.getZ() + z);
						String name = level.getBlockState(pos).getBlock().getDescriptionId();
						if (name.endsWith("_ore")) {
							int[] n = found.computeIfAbsent(name.replace("block.minecraft.", "").replace("deepslate_", ""), k -> new int[2]);
							n[0]++;
							for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
								if (level.getBlockState(pos.relative(side)).isAir() || level.getBlockState(pos.relative(side)).is(net.minecraft.world.level.block.Blocks.LIGHT)) {
									n[1]++;
									break;
								}
							}
						}
					}
				}
			}
			StringBuilder text = new StringBuilder("SHOT ORES per chunk (all/exposed):");
			found.forEach((name, n) -> text.append(String.format(" %s %.1f/%.1f", name, n[0] / 36.0, n[1] / 36.0)));
			System.out.println(text);
			skip = true;
			return;
		}
		if (posed != null) {
			posed.discard();
			posed = null;
		}
		if (shot[1].equals("pose")) {
			// name pose type u v distance: a fresh animal standing still in the open
			boolean stage = shot[3].equals("stage");
			double[] at = shot[3].equals("field") ? Scenes.field() : point(level, cavern, new String[] {"", stage ? "0.2" : shot[3], stage ? "-0.6" : shot[4], "1"}, 1);
			if (stage) {
				// A level meadow with nothing in the way of the camera.
				for (Entity old : level.getEntitiesOfClass(com.lostworld.entity.Dinosaur.class, new net.minecraft.world.phys.AABB(at[0] - 60, at[1] - 30, at[2] - 60, at[0] + 60, at[1] + 60, at[2] + 60))) {
					old.discard();
				}
				int gy = (int) Math.floor(at[1]);
				for (int x = -24; x <= 24; x++) {
					for (int z = -24; z <= 24; z++) {
						for (int y = -2; y < 26; y++) {
							BlockPos spot = new BlockPos((int) Math.floor(at[0]) + x, gy + y, (int) Math.floor(at[2]) + z);
							level.setBlock(spot, (y < 0 ? net.minecraft.world.level.block.Blocks.MOSS_BLOCK : y == 0 && x % 4 == 0 && z % 4 == 0 ? net.minecraft.world.level.block.Blocks.LIGHT : net.minecraft.world.level.block.Blocks.AIR).defaultBlockState(), 2 | 16);
						}
					}
				}
			}
			posed = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(LostWorld.id(shot[2])).create(level);
			((net.minecraft.world.entity.Mob) posed).setNoAi(true);
			double lift = shot[2].equals("pteranodon") ? 7 : 0;
			posed.moveTo(at[0], at[1] + lift, at[2], 0, 0);
			posed.setYBodyRot(0);
			posed.setYHeadRot(0);
			level.getChunk(posed.blockPosition());
			level.addFreshEntity(posed);
			double r = Double.parseDouble(shot[5]);
			target = new double[] {at[0], at[1] + lift + posed.getBbHeight() * 0.7, at[2]};
			eye = new double[] {at[0] + r * 0.75, at[1] + lift + posed.getBbHeight() * 0.6 + 1, at[2] + r * 0.66};
		} else if (shot[1].equals("mob") || shot[1].equals("chase")) {
			Entity found = null;
			for (Entity e : level.getAllEntities()) {
				if (net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).equals(LostWorld.id(shot[2]))
					&& (found == null || e.distanceToSqr(player) < found.distanceToSqr(player))) {
					found = e;
				}
			}
			if (found == null) {
				System.out.println("NO MOB " + shot[2]);
				skip = true;
				return;
			}
			double r = Double.parseDouble(shot[3]);
			if (shot[1].equals("chase")) {
				player.setGameMode(GameType.SPECTATOR);
				chase = r;
				chased = found;
				return;
			}
			((net.minecraft.world.entity.Mob) found).setNoAi(true);
			double a = Math.toRadians(found.getYRot() + 90 + 40);
			target = new double[] {found.getX(), found.getY() + found.getBbHeight() * 0.75, found.getZ()};
			eye = new double[] {found.getX() + Math.cos(a) * r, found.getY() + found.getBbHeight() * 0.6 + 2.5, found.getZ() + Math.sin(a) * r};
		} else if (shot[1].equals("duel")) {
			// name duel attacker victim count distance seconds: puts them near the player and films the fight every 2 seconds
			Entity first = null;
			for (int i = 0; i <= Integer.parseInt(shot[4]); i++) {
				var type = (net.minecraft.world.entity.EntityType<? extends com.lostworld.entity.Dinosaur>) net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(LostWorld.id(shot[i == 0 ? 2 : 3]));
				com.lostworld.entity.Dinosaur one = type.create(level);
				double[] spot = cavern.springs().get(1);
				int x = (int) spot[0] + (i == 0 ? 0 : 16 + i * 4);
				int z = (int) spot[1] + 20 + (i % 2) * 5;
				one.moveTo(x + 0.5, cavern.column(x, z).floor + 2, z + 0.5, 0, 0);
				level.addFreshEntity(one);
				if (i == 0) {
					first = one;
				} else {
					one.setNoAi(false);
					((com.lostworld.entity.Dinosaur) first).setTarget(one);
				}
			}
			player.setGameMode(GameType.SPECTATOR);
			chase = Double.parseDouble(shot[5]);
			film = Integer.parseInt(shot[6]) * 20;
			chased = first;
			return;
		} else if (shot[1].equals("spring")) {
			double[] s = cavern.springs().get(Integer.parseInt(shot[2]));
			double r = Double.parseDouble(shot[3]);
			int floor = cavern.column((int) s[0], (int) s[1]).floor;
			target = new double[] {s[0], floor + 1, s[1]};
			eye = new double[] {s[0] - Math.cos(s[2]) * r, floor + Double.parseDouble(shot[4]), s[1] - Math.sin(s[2]) * r};
			System.out.println("SHOT springs " + cavern.springs().size());
		} else if (shot[1].equals("pillar")) {
			double[] p = cavern.pillars().stream().filter(q -> (q[3] > 0) == shot[2].equals("hot")).sorted(java.util.Comparator.comparingDouble(q -> Math.abs(cavern.heatAt(q[0], q[1])))).skip(Integer.parseInt(shot[3])).findFirst().orElseThrow();
			double r = p[2] + Double.parseDouble(shot[4]);
			target = new double[] {p[0], -10, p[1]};
			eye = null;
			for (int k = 0; k < 16 && eye == null; k++) {
				double x = p[0] + Math.cos(k * 0.4) * r;
				double z = p[1] + Math.sin(k * 0.4) * r;
				if (cavern.column((int) x, (int) z).open() && level.getBlockState(BlockPos.containing(x, -8, z)).isAir()) {
					eye = new double[] {x, -8, z};
				}
			}
		} else if (shot[1].equals("outside")) {
			// The way in as somebody walking up to the glacier sees it.
			double ox = cavern.shaft.x() - cavern.centerX;
			double oz = cavern.shaft.z() - cavern.centerZ;
			double far = Double.parseDouble(shot[2]) / Math.hypot(ox, oz);
			int ex = (int) (cavern.shaft.x() + ox * far);
			int ez = (int) (cavern.shaft.z() + oz * far);
			level.getChunk(ex >> 4, ez >> 4);
			level.getChunk((int) cavern.shaft.x() >> 4, (int) cavern.shaft.z() >> 4);
			eye = new double[] {ex, level.getHeight(Heightmap.Types.WORLD_SURFACE, ex, ez) + Double.parseDouble(shot[3]), ez};
			for (int step = 0; step < 100; step += 9) {
				int sx = (int) (cavern.shaft.x() + ox * far * step / 100);
				int sz = (int) (cavern.shaft.z() + oz * far * step / 100);
				level.getChunk(sx >> 4, sz >> 4);
				int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, sx, sz);
				Cavern.Column c = cavern.column(sx, sz);
				StringBuilder under = new StringBuilder();
				for (int y = top; y > top - 8; y--) {
					under.append(' ').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(level.getBlockState(new BlockPos(sx, y, sz)).getBlock()).getPath());
				}
				System.out.printf("SHOT GROUND %d %d %d d %.2f roof %d ceil %d biome %s:%s%n", sx, top, sz, c.d, c.roof, c.ceil, level.getBiome(new BlockPos(sx, top, sz)).unwrapKey().orElseThrow().location(), under);
			}
			target = new double[] {cavern.shaft.x(), level.getHeight(Heightmap.Types.WORLD_SURFACE, (int) cavern.shaft.x() + 12, (int) cavern.shaft.z()) + 2, cavern.shaft.z()};
		} else if (shot[1].equals("site")) {
			int number = Integer.parseInt(shot[3]);
			List<Cavern.Site> sites = cavern.sites().stream().filter(s -> s.kind().name().equals(shot[2])).toList();
			if (number >= sites.size()) {
				System.out.println("NO SITE " + shot[2] + " " + number);
				skip = true;
				return;
			}
			Cavern.Site site = sites.get(number);
			double r = Double.parseDouble(shot[4]);
			double a = site.turn() + 0.9;
			Cavern.Column c = cavern.column((int) site.x(), (int) site.z());
			target = new double[] {site.x(), c.roof + 4, site.z()};
			level.getChunk(new BlockPos((int) (site.x() + Math.cos(a) * r), 0, (int) (site.z() + Math.sin(a) * r)));
			eye = new double[] {site.x() + Math.cos(a) * r, c.roof + Double.parseDouble(shot[5]), site.z() + Math.sin(a) * r};
			eye[1] = Math.max(eye[1], level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) eye[0], (int) eye[2]) + 4);
		} else if (shot[1].equals("fall")) {
			// name fall distance height sideways [number]: a lava fall, seen from the lake
			double[] at = cavern.fall(cavern.lavaFalls() + (shot.length > 5 ? Integer.parseInt(shot[5]) : 0), Double.parseDouble(shot[2]));
			double side = Double.parseDouble(shot[4]);
			double long_ = Math.hypot(at[2] - at[0], at[3] - at[1]);
			target = new double[] {at[0], -14, at[1]};
			eye = new double[] {at[2] - (at[3] - at[1]) / long_ * side, Double.parseDouble(shot[3]), at[3] + (at[2] - at[0]) / long_ * side};
			System.out.println("SHOT FALL at " + (int) at[0] + " " + (int) at[4] + " " + (int) at[1] + " eye " + (int) eye[0] + " " + (int) eye[2]);
		} else if (shot[1].equals("rift")) {
			// name rift out along height out along height: camera and target beside the rift before the entrance
			double[][] ends = new double[2][];
			for (int i = 0; i < 2; i++) {
				Cavern.Point p = cavern.besideRift(Double.parseDouble(shot[2 + i * 3]), Double.parseDouble(shot[3 + i * 3]));
				ends[i] = new double[] {p.x(), cavern.column((int) p.x(), (int) p.z()).floor + Double.parseDouble(shot[4 + i * 3]), p.z()};
			}
			eye = ends[0];
			target = ends[1];
		} else if (shot[1].equals("bridge")) {
			// name bridge distance height degrees: the rock bridge over the chasm
			Cavern.Point p = cavern.rockBridge();
			double a = cavern.angle + Math.toRadians(Double.parseDouble(shot[4]));
			double r = Double.parseDouble(shot[2]);
			target = new double[] {p.x(), Cavern.BRIDGE_GROUND, p.z()};
			eye = new double[] {p.x() + Math.cos(a) * r, Cavern.BRIDGE_GROUND + Double.parseDouble(shot[3]), p.z() + Math.sin(a) * r};
		} else if (shot[1].equals("place")) {
			// name place landmark distance height degrees [height of the target]: a landmark from one side
			com.lostworld.world.Landmark mark = com.lostworld.world.Landmark.valueOf(shot[2].toUpperCase(java.util.Locale.ROOT));
			Cavern.Point p = mark.in(cavern);
			double a = Math.atan2(cavern.centerZ - p.z(), cavern.centerX - p.x()) + Math.toRadians(Double.parseDouble(shot[5]));
			double r = Double.parseDouble(shot[3]);
			target = new double[] {p.x(), cavern.column((int) p.x(), (int) p.z()).floor + (shot.length > 6 ? Double.parseDouble(shot[6]) : 3), p.z()};
			int x = (int) (p.x() + Math.cos(a) * r);
			int z = (int) (p.z() + Math.sin(a) * r);
			eye = new double[] {x, cavern.column(x, z).floor + Double.parseDouble(shot[4]), z};
		} else if (shot[1].equals("abs")) {
			// name abs x y z x y z: camera and target in world coordinates
			eye = new double[] {Double.parseDouble(shot[2]), Double.parseDouble(shot[3]), Double.parseDouble(shot[4])};
			target = new double[] {Double.parseDouble(shot[5]), Double.parseDouble(shot[6]), Double.parseDouble(shot[7])};
		} else if (shot[1].equals("water")) {
			// name water number distance height: a waterfall on the wall, seen from inside
			double[] at = cavern.fall(Integer.parseInt(shot[2]), Double.parseDouble(shot[3]));
			eye = new double[] {at[2], at[4] + Double.parseDouble(shot[4]), at[3]};
			target = new double[] {at[0], at[4] - 6, at[1]};
			if (shot.length > 5) {
				floating(level, (int) at[0], (int) at[1]);
			}
			System.out.println("SHOT WATER " + shot[2] + " active " + (at[5] > 0) + " at " + (int) at[0] + " " + (int) at[4] + " " + (int) at[1]);
		} else {
			eye = point(level, cavern, shot, 1);
			target = point(level, cavern, shot, 4);
		}
		if (posed != null) {
			// Never let the camera sink into a slope.
			eye[1] = Math.max(eye[1], cavern.column((int) Math.floor(eye[0]), (int) Math.floor(eye[2])).floor + 4.5);
		}
		player.setGameMode(GameType.SPECTATOR);
		look(player, eye, target);
	}

	private static void look(ServerPlayer player, double[] eye, double[] target) {
		double dx = target[0] - eye[0];
		double dy = target[1] - eye[1];
		double dz = target[2] - eye[2];
		float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
		float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
		player.teleportTo(player.serverLevel(), eye[0], eye[1] - player.getEyeHeight(), eye[2], yaw, pitch);
	}

	/** Runs once per server tick while watching: path length, and at the end a table. */
	private void watch(ServerLevel level) {
		if (watching <= 0) {
			return;
		}
		watching--;
		for (Entity e : level.getAllEntities()) {
			if (e instanceof com.lostworld.entity.Dinosaur dino && !dino.frozen() && level.isPositionEntityTicking(e.blockPosition())) {
				double[] w = watched.computeIfAbsent(e, k -> new double[] {k.getX(), k.getY(), k.getZ(), 0, k.getX(), k.getZ(), 0, k.getY(), k.getY(), 0});
				double step = Math.sqrt(e.distanceToSqr(w[0], w[1], w[2]));
				w[3] += step;
				w[6]++;
				if (e.tickCount % 10 == 0 && !(e instanceof com.lostworld.entity.Pteranodon)) {
					sampled++;
					net.minecraft.world.phys.AABB body = e.getBoundingBox().deflate(0.3);
					if (BlockPos.betweenClosedStream(body).anyMatch(at -> level.getBlockState(at).is(LostWorld.FOLIAGE) && !level.getBlockState(at).canBeReplaced())) {
						leafy++;
					}
				}
				w[9] += dino.getNavigation().isInProgress() ? 1 : 0;
				w[0] = e.getX();
				w[1] = e.getY();
				w[2] = e.getZ();
				w[7] = Math.min(w[7], w[1]);
				w[8] = Math.max(w[8], w[1]);
			}
		}
		if (watching == 0) {
			java.util.Map<String, double[]> table = new java.util.TreeMap<>();
			watched.forEach((e, w) -> {
				if (w[3] < 1) {
					System.out.printf("SHOT STILL %s noai %s at %s%n", e, ((net.minecraft.world.entity.Mob) e).isNoAi(), e.blockPosition());
				}
				double[] t = table.computeIfAbsent(net.minecraft.world.entity.EntityType.getKey(e.getType()).getPath(), k -> new double[6]);
				t[0]++;
				t[5] += w[9] / Math.max(1, w[6]);
				t[1] += w[3] / Math.max(1, w[6]);
				t[2] += Math.hypot(w[0] - w[4], w[2] - w[5]);
				t[3] += w[3] < 1 ? 1 : 0;
				t[4] += level.noCollision(e, e.getBoundingBox().deflate(0.2)) ? 0 : 1;
				if (e instanceof com.lostworld.entity.Boss) {
					System.out.printf("SHOT BOSS %s from %.0f %.0f to %.0f %.0f %.0f walked %.0f biome %s%n", e.getType().toShortString(), w[4], w[5], w[0], w[1], w[2], w[3], level.getBiome(e.blockPosition()).unwrapKey().get().location());
				} else if (e instanceof com.lostworld.entity.Pteranodon) {
					System.out.printf("SHOT PTERA path %.0f in %.0f ticks, height %.0f..%.0f%n", w[3], w[6], w[7], w[8]);
				}
			});
			System.out.printf("SHOT LEAVES body touches foliage in %d of %d samples%n", leafy, sampled);
			leafy = sampled = 0;
			table.forEach((name, t) -> System.out.printf("SHOT WATCH %s: %.0f animals, %.2f blocks/tick, moved %.0f away, never moved %.0f, inside blocks %.0f, walking %.2f of the time%n", name, t[0], t[1] / t[0], t[2] / t[0], t[3], t[4], t[5] / t[0]));
			skip = true;
		}
	}

	/** Logs every piece of rock around a place that touches nothing: {x, y, z, blocks}. */
	private static void floating(ServerLevel level, int cx, int cz) {
		int n = 160;
		int low = -60;
		int high = 60;
		int tall = high - low;
		byte[] rock = new byte[n * n * tall];
		BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
		for (int x = 0; x < n; x++) {
			for (int z = 0; z < n; z++) {
				net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunk(cx - n / 2 + x >> 4, cz - n / 2 + z >> 4);
				for (int y = 0; y < tall; y++) {
					net.minecraft.world.level.block.state.BlockState state = chunk.getBlockState(at.set(cx - n / 2 + x, y + low, cz - n / 2 + z));
					if (state.isSolidRender(level, at) || state.is(net.minecraft.tags.BlockTags.LOGS)) {
						rock[(x * n + z) * tall + y] = 1;
					}
				}
			}
		}
		java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<>();
		int found = 0;
		for (int i = 0; i < rock.length; i++) {
			if (rock[i] != 1) {
				continue;
			}
			int size = 0;
			boolean edge = false;
			long sx = 0;
			long sy = 0;
			long sz = 0;
			rock[i] = 2;
			open.add(i);
			while (!open.isEmpty()) {
				int k = open.poll();
				int y = k % tall;
				int z = k / tall % n;
				int x = k / tall / n;
				size++;
				sx += x;
				sy += y;
				sz += z;
				edge |= x == 0 || z == 0 || y == 0 || x == n - 1 || z == n - 1 || y == tall - 1;
				for (int dx = -1; dx <= 1; dx++) {
					for (int dy = -1; dy <= 1; dy++) {
						for (int dz = -1; dz <= 1; dz++) {
							int a = x + dx;
							int b = y + dy;
							int c = z + dz;
							if (a < 0 || b < 0 || c < 0 || a >= n || b >= tall || c >= n) {
								continue;
							}
							int m = (a * n + c) * tall + b;
							if (rock[m] == 1) {
								rock[m] = 2;
								open.add(m);
							}
						}
					}
				}
			}
			if (!edge && size > 12) {
				found++;
				int fx = cx - n / 2 + (int) (sx / size);
				int fy = low + (int) (sy / size);
				int fz = cz - n / 2 + (int) (sz / size);
				System.out.println("SHOT FLOATING " + fx + " " + fy + " " + fz + " blocks " + size + " " + level.getBlockState(new BlockPos(fx, fy, fz)).getBlock());
			}
		}
		System.out.println("SHOT FLOATS around " + cx + " " + cz + ": " + found);
	}

	private static double[] point(ServerLevel level, Cavern cavern, String[] shot, int at) {
		Cavern.Point p = cavern.toWorld(Double.parseDouble(shot[at]), Double.parseDouble(shot[at + 1]));
		String h = shot[at + 2];
		int x = (int) Math.floor(p.x());
		int z = (int) Math.floor(p.z());
		double y;
		if (h.startsWith("=")) {
			y = Double.parseDouble(h.substring(1));
		} else if (h.startsWith("^")) {
			level.getChunk(new BlockPos(x, 0, z));
			y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) + Double.parseDouble(h.substring(1));
		} else {
			y = cavern.column(x, z).floor + Double.parseDouble(h);
		}
		return new double[] {p.x(), y, p.z()};
	}
}
