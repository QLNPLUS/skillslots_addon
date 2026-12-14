package com.skillslotsaddon;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import snownee.skillslots.client.gui.PlaceScreen;
import snownee.skillslots.client.gui.UseScreen;

/**
 * Client-only listeners that feed GUI open/close events to the KubeJS bridge,
 * and keep the server's calm window in sync with the real screen.
 *
 * <p>{@link ScreenEvent.Closing} turned out to be unreliable for the wheel: closing
 * it programmatically (or via {@code forceClose}) can replace the screen without
 * firing the event, which left the shield running until its countdown expired.
 * The screen is instead polled once per client tick, so "closed" is always seen
 * on the very next tick.</p>
 */
public final class AddonClientEvents {

	private static boolean lastGuiOpen;

	private AddonClientEvents() {
	}

	public static void register() {
		MinecraftForge.EVENT_BUS.addListener(AddonClientEvents::onScreenOpening);
		MinecraftForge.EVENT_BUS.addListener(AddonClientEvents::onScreenClosing);
		MinecraftForge.EVENT_BUS.addListener(AddonClientEvents::onClientTick);
	}

	private static void onScreenOpening(ScreenEvent.Opening event) {
		AddonConfig.apply();
		Screen screen = event.getNewScreen();
		if (screen instanceof UseScreen) {
			AddonHooks.fireUseGuiOpened();
		} else if (screen instanceof PlaceScreen) {
			AddonHooks.firePlaceGuiOpened();
		}
	}

	private static void onScreenClosing(ScreenEvent.Closing event) {
		Screen screen = event.getScreen();
		if (screen instanceof UseScreen) {
			AddonHooks.fireUseGuiClosed();
		} else if (screen instanceof PlaceScreen) {
			AddonHooks.firePlaceGuiClosed();
		}
	}

	private static void onClientTick(TickEvent.ClientTickEvent event) {
		if (event.phase != TickEvent.Phase.END) {
			return;
		}
		boolean open = Minecraft.getInstance().screen instanceof UseScreen;
		if (open != lastGuiOpen) {
			lastGuiOpen = open;
			// The server counts the window itself, so a lost packet can never
			// leave a player permanently untargetable.
			AddonNetwork.sendGuiState(open);
		}
	}
}
