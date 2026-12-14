package com.skillslotsaddon;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;

import snownee.skillslots.SkillSlotsHandler;

import com.skillslotsaddon.skill.SkillPointRefresher;

/**
 * Operator commands used to verify the wheel behaviour on a dedicated server
 * (where no client can open the screen).
 */
public final class AddonCommands {

	private AddonCommands() {
	}

	public static void register(RegisterCommandsEvent event) {
		CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
		LiteralArgumentBuilder<CommandSourceStack> refresh = Commands.literal("refresh")
				.executes(context -> refresh(context, context.getSource().getPlayerOrException()))
				.then(Commands.argument("target", EntityArgument.player())
						.executes(context -> refresh(context, EntityArgument.getPlayer(context, "target"))));
		LiteralArgumentBuilder<CommandSourceStack> peace = Commands.literal("peace")
				.executes(context -> peace(context, context.getSource().getPlayerOrException()))
				.then(Commands.argument("target", EntityArgument.player())
						.executes(context -> peace(context, EntityArgument.getPlayer(context, "target"))));
		dispatcher.register(Commands.literal("skillslotsaddon")
				.requires(source -> source.hasPermission(2))
				.then(refresh)
				.then(peace));
	}

	private static int refresh(CommandContext<CommandSourceStack> context, ServerPlayer player) {
		CommandSourceStack source = context.getSource();
		if (SkillPointRefresher.skillPoints(player) <= 0) {
			source.sendFailure(Component.translatable("skillslots_addon.command.no_points", player.getDisplayName()));
			return 0;
		}
		SkillPointRefresher.refresh(player);
		int slots = SkillSlotsHandler.of(player).getContainerSize();
		source.sendSuccess(
				() -> Component.translatable(
						"skillslots_addon.command.refresh",
						player.getDisplayName(),
						slots,
						SkillPointRefresher.skillPoints(player)),
				true);
		return 1;
	}

	private static int peace(CommandContext<CommandSourceStack> context, ServerPlayer player) {
		PeaceGuard.start(player);
		AddonNetwork.sendPeaceWindow(player, AddonConfig.peaceTicks());
		context.getSource().sendSuccess(
				() -> Component.translatable(
						"skillslots_addon.command.peace",
						player.getDisplayName(),
						AddonConfig.peaceTicks() / 20),
				true);
		return 1;
	}
}
