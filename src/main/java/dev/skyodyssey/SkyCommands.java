package dev.skyodyssey;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public final class SkyCommands {
	private SkyCommands() {}

	private static Component msg(String text, ChatFormatting c) {
		return Component.literal("[Skyblock] ").withStyle(ChatFormatting.AQUA).append(Component.literal(text).withStyle(c));
	}

	public static void register(CommandDispatcher<CommandSourceStack> d) {
		d.register(Commands.literal("chest")
				.executes(ctx -> {
					ModData data = SkyOdyssey.data();
					long mins = data.chestDurationTicks / 1200;
					String state = data.chestReady ? "ready to open" : !data.chestStarted ? "waiting for /start" : String.format("opens in %02d:%02d", Math.max(1, data.chestRemaining / 20) / 60, Math.max(1, data.chestRemaining / 20) % 60);
					ctx.getSource().sendSuccess(() -> msg("Mystery Chest respawn time: " + mins + " minute(s), currently " + state + ". Use /chest <minutes> to change it.", ChatFormatting.YELLOW), false);
					return 1;
				})
				.then(Commands.argument("minutes", IntegerArgumentType.integer(1))
						.executes(ctx -> {
							int minutes = IntegerArgumentType.getInteger(ctx, "minutes");
							ModData data = SkyOdyssey.data();
							data.chestDurationTicks = minutes * 1200L;
							if (!data.chestReady && data.chestRemaining > data.chestDurationTicks) data.chestRemaining = data.chestDurationTicks;
							data.markDirty();
							data.save();
							ctx.getSource().sendSuccess(() -> msg("Mystery Chest respawn time set to " + minutes + " minute(s).", ChatFormatting.GREEN), true);
							return minutes;
						})));

		d.register(Commands.literal("start").executes(ctx -> {
			ModData data = SkyOdyssey.data();
			if (data.timerRunning) {
				ctx.getSource().sendSuccess(() -> msg("The timer is already running.", ChatFormatting.GRAY), false);
			} else {
				data.timerRunning = true;
				boolean first = !data.chestStarted;
				data.chestStarted = true;
				data.markDirty();
				data.save();
				ctx.getSource().sendSuccess(() -> msg(first ? "Timer started. The Mystery Chest countdown has begun!" : "Timer started.", ChatFormatting.GREEN), true);
			}
			return 1;
		}));

		d.register(Commands.literal("pause").executes(ctx -> {
			ModData data = SkyOdyssey.data();
			if (!data.timerRunning) {
				ctx.getSource().sendSuccess(() -> msg("The timer is already paused.", ChatFormatting.GRAY), false);
			} else {
				data.timerRunning = false;
				data.markDirty();
				data.save();
				ctx.getSource().sendSuccess(() -> msg("Timer paused.", ChatFormatting.YELLOW), true);
			}
			return 1;
		}));

		d.register(Commands.literal("skyhud")
				.then(Commands.literal("on").executes(ctx -> {
					SkyOdyssey.data().hudEnabled = true;
					SkyOdyssey.data().markDirty();
					ctx.getSource().sendSuccess(() -> msg("Timer HUD enabled.", ChatFormatting.GREEN), false);
					return 1;
				}))
				.then(Commands.literal("off").executes(ctx -> {
					SkyOdyssey.data().hudEnabled = false;
					SkyOdyssey.data().markDirty();
					ctx.getSource().sendSuccess(() -> msg("Timer HUD disabled.", ChatFormatting.YELLOW), false);
					return 1;
				})));
	}
}
