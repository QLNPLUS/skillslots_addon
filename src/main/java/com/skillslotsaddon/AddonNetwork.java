package com.skillslotsaddon;

import java.util.function.Supplier;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import com.skillslotsaddon.client.ClientPeaceState;
import com.skillslotsaddon.client.ClientRefreshHandler;

/**
 * Addon-owned network channel.
 *
 * <p>Kept completely separate from KubeJS so the feature does not depend on a
 * script being installed, and so the client can react to a slot refresh without
 * closing the wheel.</p>
 */
public final class AddonNetwork {

	private static final String PROTOCOL = "1";

	public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
			new ResourceLocation(SkillSlotsAddon.MOD_ID, "main"),
			() -> PROTOCOL,
			PROTOCOL::equals,
			PROTOCOL::equals);

	private static int discriminator;

	private AddonNetwork() {
	}

	public static void register() {
		CHANNEL.messageBuilder(GuiStateMessage.class, discriminator++, NetworkDirection.PLAY_TO_SERVER)
				.encoder(GuiStateMessage::encode)
				.decoder(GuiStateMessage::decode)
				.consumerMainThread(GuiStateMessage::handle)
				.add();
		CHANNEL.messageBuilder(SlotsRefreshedMessage.class, discriminator++, NetworkDirection.PLAY_TO_CLIENT)
				.encoder(SlotsRefreshedMessage::encode)
				.decoder(SlotsRefreshedMessage::decode)
				.consumerMainThread(SlotsRefreshedMessage::handle)
				.add();
		CHANNEL.messageBuilder(PeaceWindowMessage.class, discriminator++, NetworkDirection.PLAY_TO_CLIENT)
				.encoder(PeaceWindowMessage::encode)
				.decoder(PeaceWindowMessage::decode)
				.consumerMainThread(PeaceWindowMessage::handle)
				.add();
	}

	/** Client -> server: the wheel was opened or closed. */
	public static void sendGuiState(boolean open) {
		CHANNEL.sendToServer(new GuiStateMessage(open));
	}

	/** Server -> client: the slots were re-rolled; redraw without closing. */
	public static void sendSlotsRefreshed(ServerPlayer player) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new SlotsRefreshedMessage());
	}

	/**
	 * Server -> client: how long the shield countdown is in total (0 = ended).
	 * Sent from the server so the bar stays correct even when the client's own
	 * config differs from the server's.
	 */
	public static void sendPeaceWindow(ServerPlayer player, int totalTicks) {
		CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new PeaceWindowMessage(totalTicks));
	}

	public record GuiStateMessage(boolean open) {

		public static GuiStateMessage decode(FriendlyByteBuf buf) {
			return new GuiStateMessage(buf.readBoolean());
		}

		public void encode(FriendlyByteBuf buf) {
			buf.writeBoolean(this.open);
		}

		public static void handle(GuiStateMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
			NetworkEvent.Context context = contextSupplier.get();
			ServerPlayer player = context.getSender();
			if (player != null) {
				if (message.open()) {
					PeaceGuard.start(player);
					sendPeaceWindow(player, AddonConfig.peaceTicks());
				} else {
					PeaceGuard.release(player);
					sendPeaceWindow(player, 0);
				}
			}
			context.setPacketHandled(true);
		}
	}

	public record PeaceWindowMessage(int totalTicks) {

		public static PeaceWindowMessage decode(FriendlyByteBuf buf) {
			return new PeaceWindowMessage(buf.readVarInt());
		}

		public void encode(FriendlyByteBuf buf) {
			buf.writeVarInt(this.totalTicks);
		}

		public static void handle(PeaceWindowMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
			NetworkEvent.Context context = contextSupplier.get();
			context.setPacketHandled(true);
			if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
				int totalTicks = message.totalTicks();
				DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> () -> ClientPeaceState.update(totalTicks));
			}
		}
	}

	public record SlotsRefreshedMessage() {

		public static SlotsRefreshedMessage decode(FriendlyByteBuf buf) {
			return new SlotsRefreshedMessage();
		}

		public void encode(FriendlyByteBuf buf) {
		}

		public static void handle(SlotsRefreshedMessage message, Supplier<NetworkEvent.Context> contextSupplier) {
			NetworkEvent.Context context = contextSupplier.get();
			context.setPacketHandled(true);
			if (context.getDirection() == NetworkDirection.PLAY_TO_CLIENT) {
				DistExecutor.safeRunWhenOn(Dist.CLIENT, () -> ClientRefreshHandler::onSlotsRefreshed);
			}
		}
	}
}
