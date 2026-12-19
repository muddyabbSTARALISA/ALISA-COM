package com.alisa.companion.network;

import com.alisa.companion.AlisaCompanion;
import com.alisa.companion.entity.AlisaEntity;
import com.alisa.companion.menu.BouquetMinigameMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public final class AlisaNetwork {
    private static final String VERSION = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        AlisaCompanion.id("main"), () -> VERSION, VERSION::equals, VERSION::equals);

    private AlisaNetwork() { }

    public static void register() {
        CHANNEL.messageBuilder(MenuActionPacket.class, 0)
            .encoder(MenuActionPacket::encode)
            .decoder(MenuActionPacket::decode)
            .consumerMainThread(MenuActionPacket::handle)
            .add();
        CHANNEL.messageBuilder(BouquetThreadPullPacket.class, 1)
            .encoder(BouquetThreadPullPacket::encode)
            .decoder(BouquetThreadPullPacket::decode)
            .consumerMainThread(BouquetThreadPullPacket::handle)
            .add();
        CHANNEL.messageBuilder(BouquetFlowerPlacePacket.class, 2)
            .encoder(BouquetFlowerPlacePacket::encode)
            .decoder(BouquetFlowerPlacePacket::decode)
            .consumerMainThread(BouquetFlowerPlacePacket::handle)
            .add();
    }

    public static void sendMenuAction(int entityId, int action) {
        CHANNEL.sendToServer(new MenuActionPacket(entityId, action));
    }

    public static void sendBouquetThreadPull() {
        CHANNEL.sendToServer(new BouquetThreadPullPacket());
    }

    public static void sendBouquetFlowerPlace(int flowerIndex) {
        CHANNEL.sendToServer(new BouquetFlowerPlacePacket(flowerIndex));
    }

    public record MenuActionPacket(int entityId, int action) {
        static void encode(MenuActionPacket packet, FriendlyByteBuf buffer) {
            buffer.writeVarInt(packet.entityId);
            buffer.writeVarInt(packet.action);
        }
        static MenuActionPacket decode(FriendlyByteBuf buffer) {
            return new MenuActionPacket(buffer.readVarInt(), buffer.readVarInt());
        }
        static void handle(MenuActionPacket packet,
                           java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> contextSupplier) {
            net.minecraftforge.network.NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer player = context.getSender();
            if (player == null) {
                context.setPacketHandled(true);
                return;
            }
            Entity entity = player.level().getEntity(packet.entityId);
            if (!(entity instanceof AlisaEntity alisa) || !alisa.isOwnedBy(player)
                || player.distanceToSqr(alisa) > 64.0D) {
                context.setPacketHandled(true);
                return;
            }
            switch (packet.action) {
                case 0 -> alisa.setOrderedToSit(!alisa.isOrderedToSit());
                case 1 -> alisa.sendRelationshipStatus(player);
                case 2 -> alisa.requestQuestFromMenu(player);
                case 3 -> alisa.sendDialogGreeting(player);
                case 4 -> alisa.toggleStayHere(player);
                case 5 -> alisa.openCompanionInventory(player);
                case 6 -> alisa.toggleTeleport(player);
                default -> { }
            }
            context.setPacketHandled(true);
        }
    }


    public record BouquetFlowerPlacePacket(int flowerIndex) {
        static void encode(BouquetFlowerPlacePacket packet, FriendlyByteBuf buffer) {
            buffer.writeVarInt(packet.flowerIndex);
        }
        static BouquetFlowerPlacePacket decode(FriendlyByteBuf buffer) {
            return new BouquetFlowerPlacePacket(buffer.readVarInt());
        }
        static void handle(BouquetFlowerPlacePacket packet,
                           java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> contextSupplier) {
            net.minecraftforge.network.NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer player = context.getSender();
            if (player != null && player.containerMenu instanceof BouquetMinigameMenu menu) {
                menu.placeFlower(packet.flowerIndex, player);
            }
            context.setPacketHandled(true);
        }
    }

    public record BouquetThreadPullPacket() {
        static void encode(BouquetThreadPullPacket packet, FriendlyByteBuf buffer) { }
        static BouquetThreadPullPacket decode(FriendlyByteBuf buffer) {
            return new BouquetThreadPullPacket();
        }
        static void handle(BouquetThreadPullPacket packet,
                           java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> contextSupplier) {
            net.minecraftforge.network.NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer player = context.getSender();
            if (player != null && player.containerMenu instanceof BouquetMinigameMenu menu) {
                menu.finishWithThread(player);
            }
            context.setPacketHandled(true);
        }
    }
}
