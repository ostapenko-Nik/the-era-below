package com.lostworld;

import com.lostworld.world.Cavern;
import com.lostworld.world.Cavern.Point;
import com.lostworld.world.CavernHost;
import com.lostworld.world.Landmark;
import com.lostworld.world.SeaGenerator;
import com.lostworld.world.SeaMark;
import com.lostworld.world.SeaShape;
import com.lostworld.world.Season;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.HoverEvent;

/** Adds "/locate biome the_era_below" and "/locate biome the_era_below &lt;place&gt;". Both answer at once: the places are computed, not searched for. */
final class LocateCommand {
	private static final SimpleCommandExceptionType NOWHERE = new SimpleCommandExceptionType(Component.translatable("commands.lostworld.nowhere"));

	private LocateCommand() {
	}

	static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		// The old name keeps working.
		register(dispatcher, "the_era_below");
		register(dispatcher, "lost_world");
		LiteralArgumentBuilder<CommandSourceStack> sea = Commands.literal("hushed_sea");
		for (SeaMark mark : SeaMark.values()) {
			sea.then(Commands.literal(mark.id.substring(4)).executes(context -> sea(context.getSource(), mark)));
		}
		dispatcher.register(Commands.literal("locate").requires(source -> source.hasPermission(2)).then(Commands.literal("biome").then(sea)));
		LiteralArgumentBuilder<CommandSourceStack> event = Commands.literal("event");
		for (Season.Event one : Season.Event.values()) {
			event.then(Commands.literal(one.id()).executes(context -> {
				if (!Season.force(context.getSource().getServer().overworld(), context.getSource().getPosition().x, context.getSource().getPosition().z, one)) {
					throw NOWHERE.create();
				}
				return 1;
			}));
		}
		dispatcher.register(Commands.literal("the_era_below").requires(source -> source.hasPermission(2)).then(event).then(Commands.literal("station").executes(context -> {
			BlockPos base = com.lostworld.world.Station.force(context.getSource().getServer().overworld(), context.getSource().getPosition().x, context.getSource().getPosition().z);
			if (base == null) {
				throw NOWHERE.create();
			}
			context.getSource().sendSuccess(() -> Component.translatable("gui.lostworld.station.far", base.getX(), base.getZ()), true);
			return 1;
		})).then(Commands.literal("fate").then(fate("melt", true)).then(fate("keep", false))));
	}

	private static LiteralArgumentBuilder<CommandSourceStack> fate(String name, boolean melt) {
		return Commands.literal(name).executes(context -> {
			CommandSourceStack source = context.getSource();
			BlockPos vale = com.lostworld.world.Fate.force(source.getServer().overworld(), source.getPosition().x, source.getPosition().z, melt);
			if (vale == null) {
				throw NOWHERE.create();
			}
			if (melt) {
				source.sendSuccess(() -> Component.translatable("commands.lostworld.vale", vale.getX(), vale.getZ()), true);
			}
			return 1;
		});
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher, String name) {
		LiteralArgumentBuilder<CommandSourceStack> world = Commands.literal(name).executes(context -> locate(context.getSource(), Landmark.ENTRANCE));
		for (Landmark landmark : Landmark.values()) {
			world.then(Commands.literal(landmark.id).executes(context -> locate(context.getSource(), landmark)));
		}
		dispatcher.register(Commands.literal("locate").requires(source -> source.hasPermission(2)).then(Commands.literal("biome").then(world)));
	}

	private static int locate(CommandSourceStack source, Landmark landmark) throws CommandSyntaxException {
		if (!(source.getLevel().getChunkSource().getGenerator().getBiomeSource() instanceof CavernHost host) || host.lostworld$getLocator() == null) {
			throw NOWHERE.create();
		}
		BlockPos from = BlockPos.containing(source.getPosition());
		Point best = null;
		int height = 0;
		for (Cavern cavern : host.lostworld$getLocator().around(from.getX(), from.getZ())) {
			Point point = landmark.in(cavern);
			if (point != null && (best == null || Math.hypot(point.x() - from.getX(), point.z() - from.getZ()) < Math.hypot(best.x() - from.getX(), best.z() - from.getZ()))) {
				best = point;
				Cavern.Column c = cavern.column((int) Math.floor(point.x()), (int) Math.floor(point.z()));
				boolean top = landmark == Landmark.ENTRANCE || landmark == Landmark.SHIP || landmark == Landmark.STATION || landmark == Landmark.SHRINE;
				height = top ? Math.max(c.roof, cavern.top) + 24 : Math.max(c.floor, c.fluid == Cavern.Fluid.NONE ? c.floor : c.fluidLevel) + 12;
			}
		}
		if (best == null) {
			throw NOWHERE.create();
		}
		return answer(source, landmark.id, from, best, height);
	}

	private static int sea(CommandSourceStack source, SeaMark mark) throws CommandSyntaxException {
		if (!(source.getLevel().getChunkSource().getGenerator() instanceof SeaGenerator sea)) {
			throw NOWHERE.create();
		}
		BlockPos from = BlockPos.containing(source.getPosition());
		java.util.List<SeaShape.Place> places = mark.around(sea.shape(), from.getX(), from.getZ(), 1500);
		if (places.isEmpty()) {
			throw NOWHERE.create();
		}
		SeaShape.Place best = places.getFirst();
		return answer(source, mark.id, from, new Point(best.x(), best.z()), Math.max(SeaShape.LEVEL, sea.shape().column(best.x(), best.z()).floor) + 6);
	}

	private static int answer(CommandSourceStack source, String id, BlockPos from, Point best, int height) {
		int x = (int) Math.floor(best.x());
		int z = (int) Math.floor(best.z());
		int distance = (int) Math.hypot(x - from.getX(), z - from.getZ());
		String teleport = "/tp @s " + x + " " + height + " " + z;
		Component where = ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", x, "~", z)).withStyle(style -> style.withColor(ChatFormatting.GREEN)
			.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, teleport)).withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable("chat.coordinates.tooltip"))));
		source.sendSuccess(() -> Component.translatable("commands.locate.biome.success", Component.translatable("landmark.lostworld." + id), where, distance), false);
		return distance;
	}
}
