package dev.fluidgore.ui;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import dev.fluidgore.config.GoreConfig;
import dev.fluidgore.config.GoreLevel;
import dev.fluidgore.demo.Demo;
import dev.fluidgore.demo.DemoPlayer;
import dev.fluidgore.demo.Demos;
import dev.fluidgore.demo.Script;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

/**
 * {@code /gore demo}: lists the demos; {@code /gore demo <name>} plays one in front of you; {@code stop} ends it and
 * {@code clear} removes what demos summoned. A client command: the server never sees {@code /gore}, only the vanilla
 * commands a demo sends, which need cheats (singleplayer) or operator rights (server).
 */
public final class GoreCommand {
	/** A destructive demo must be asked for twice within this many milliseconds. */
	private static final long CONFIRM_MS = 15_000L;

	private static String armed;
	private static long armedAt;

	private GoreCommand() {
	}

	public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
		dispatcher.register(ClientCommands.literal("gore")
				.then(ClientCommands.literal("pressurize")
						.executes(ctx -> pressurize(ctx.getSource(), 8.0F, 60.0F))
						.then(ClientCommands.argument("radius", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(1.0F, 48.0F))
								.executes(ctx -> pressurize(ctx.getSource(), com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "radius"), 60.0F))
								.then(ClientCommands.argument("psi", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(2.0F, 3000.0F))
										.executes(ctx -> pressurize(ctx.getSource(), com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "radius"),
												com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "psi"))))))
				.then(ClientCommands.literal("shock")
						.executes(ctx -> shock(ctx.getSource(), 24.0F, 30.0F, 1))
						.then(ClientCommands.argument("radius", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(1.0F, 64.0F))
								.executes(ctx -> shock(ctx.getSource(), com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "radius"), 30.0F, 1))
								.then(ClientCommands.argument("megavolts", com.mojang.brigadier.arguments.FloatArgumentType.floatArg(1.0F, 1000.0F))
										.executes(ctx -> shock(ctx.getSource(), com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "radius"),
												com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "megavolts"), 1))
										.then(ClientCommands.argument("strikes", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 50))
												.executes(ctx -> shock(ctx.getSource(), com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "radius"),
														com.mojang.brigadier.arguments.FloatArgumentType.getFloat(ctx, "megavolts"),
														com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "strikes")))))))
				.then(ClientCommands.literal("demo")
						.executes(ctx -> list(ctx.getSource()))
						.then(ClientCommands.literal("stop").executes(ctx -> {
							DemoPlayer.stop(ctx.getSource().getClient());
							ctx.getSource().sendFeedback(Component.literal("Demo stopped."));
							return 1;
						}))
						.then(ClientCommands.literal("clear").executes(ctx -> {
							if (!checkAllowed(ctx.getSource())) {
								return 0;
							}

							DemoPlayer.stop(ctx.getSource().getClient());
							ctx.getSource().getPlayer().connection.sendCommand("kill @e[tag=" + Script.TAG + "]");
							return 1;
						}))
						.then(ClientCommands.argument("name", StringArgumentType.word())
								.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Demos.all().stream().map(Demo::name), builder))
								.executes(ctx -> play(ctx.getSource(), StringArgumentType.getString(ctx, "name"))))));
	}

	private static int list(FabricClientCommandSource source) {
		source.sendFeedback(Component.literal("Fluid Gore demos (click one, or /gore demo <name>):").withStyle(ChatFormatting.GOLD));
		for (Demo demo : Demos.all()) {
			MutableComponent line = Component.literal(" " + demo.name()).withStyle(Style.EMPTY.withColor(ChatFormatting.RED)
					.withClickEvent(new ClickEvent.RunCommand("/gore demo " + demo.name()))
					.withHoverEvent(new HoverEvent.ShowText(Component.literal("Play " + demo.name()))));
			line.append(Component.literal(" (" + demo.version() + ") " + demo.description() + (demo.destructive() ? " [digs and blows up]" : ""))
					.withStyle(ChatFormatting.GRAY));
			source.sendFeedback(line);
		}

		source.sendFeedback(Component.literal("Needs cheats or op. /gore demo stop, /gore demo clear.").withStyle(ChatFormatting.DARK_GRAY));
		return 1;
	}

	private static int play(FabricClientCommandSource source, String name) {
		Demo demo = Demos.get(name);
		if (demo == null) {
			source.sendError(Component.literal("No demo called " + name + ". /gore demo lists them."));
			return 0;
		}

		if (!checkAllowed(source)) {
			return 0;
		}

		long now = System.currentTimeMillis();
		if (demo.destructive() && !(name.equals(armed) && now - armedAt < CONFIRM_MS)) {
			armed = name;
			armedAt = now;
			source.sendFeedback(Component.literal("This one digs into the ground in front of you and blows it up. ")
					.withStyle(ChatFormatting.YELLOW)
					.append(Component.literal("[Click to go]").withStyle(Style.EMPTY.withColor(ChatFormatting.RED).withBold(true)
							.withClickEvent(new ClickEvent.RunCommand("/gore demo " + name)))));
			return 1;
		}

		armed = null;
		Minecraft mc = source.getClient();
		GoreLevel level = GoreConfig.get().goreLevel;
		if (!level.enabled()) {
			source.sendError(Component.literal("Gore Level is Off. Turn it on in the Fluid Gore settings first."));
			return 0;
		}

		if (!level.full()) {
			source.sendFeedback(Component.literal("Gore Level is ").append(Component.translatable(level.goreKey())).append("; Full draws everything.")
					.withStyle(ChatFormatting.GRAY));
		}

		DemoPlayer.start(mc, demo);
		return 1;
	}

	/**
	 * {@code /gore pressurize [radius] [psi]}: every sheep within {@code radius} blocks swells with gas and bursts from
	 * the inside when it reaches {@code psi} (see {@code Pressure}), each a moment apart. The kill goes to the server as a
	 * command, so it needs cheats or operator rights.
	 */
	private static int pressurize(FabricClientCommandSource source, float radius, float psi) {
		if (!checkAllowed(source)) {
			return 0;
		}

		if (!GoreConfig.get().goreLevel.enabled()) {
			source.sendError(Component.literal("Gore Level is Off. Turn it on in the Fluid Gore settings first."));
			return 0;
		}

		var player = source.getPlayer();
		var box = player.getBoundingBox().inflate(radius);
		int n = 0;
		for (var sheep : player.level().getEntitiesOfClass(net.minecraft.world.entity.animal.sheep.Sheep.class, box,
				s -> s.isAlive() && s.distanceToSqr(player) <= radius * radius && !dev.fluidgore.suffer.Pressure.filling(s.getId()))) {
			dev.fluidgore.suffer.Pressure.fill(sheep, psi, n * 4);
			n++;
		}

		source.sendFeedback(Component.literal(n == 0 ? "No sheep within " + radius + " blocks."
				: n + (n == 1 ? " sheep is" : " sheep are") + " filling with gas, to burst at " + psi + " psi.").withStyle(ChatFormatting.GOLD));
		return n;
	}

	/**
	 * {@code /gore shock [radius] [megavolts] [strikes]}: lightning into the flock round you (see {@code Shock}), one
	 * bolt or a storm of them. Who dies goes by the step voltage each animal stood in; the kills go to the server as
	 * commands, so it needs cheats or operator rights.
	 */
	private static int shock(FabricClientCommandSource source, float radius, float megavolts, int strikes) {
		if (!checkAllowed(source)) {
			return 0;
		}

		if (!GoreConfig.get().goreLevel.enabled()) {
			source.sendError(Component.literal("Gore Level is Off. Turn it on in the Fluid Gore settings first."));
			return 0;
		}

		int n = dev.fluidgore.suffer.Shock.storm((net.minecraft.client.multiplayer.ClientLevel) source.getPlayer().level(), source.getPlayer().position(), radius, megavolts, strikes);
		source.sendFeedback(Component.literal(n + (n == 1 ? " bolt" : " bolts") + " of " + megavolts + " MV (" + Math.round(megavolts) + " kA) coming down within "
				+ radius + " blocks.").withStyle(ChatFormatting.GOLD));
		return n;
	}

	private static boolean checkAllowed(FabricClientCommandSource source) {
		if (DemoPlayer.allowed(source.getClient())) {
			return true;
		}

		source.sendError(Component.literal("Demos summon animals with commands: turn cheats on (singleplayer: Open to LAN, Allow Cheats) or be an operator."));
		return false;
	}
}
