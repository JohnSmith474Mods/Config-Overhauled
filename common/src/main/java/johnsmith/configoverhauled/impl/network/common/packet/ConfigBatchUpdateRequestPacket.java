package johnsmith.configoverhauled.impl.network.common.packet;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.Objects;

/**
 * Client-to-server batch configuration update request sent when committing a transactional
 * {@link johnsmith.configoverhauled.api.core.ConfigEditSession}.
 * <p>
 * Carries all modified server-scoped ({@code GLOBAL} / {@code LEVEL}) properties for a single
 * {@code (modId, configId)} container encoded as NBT tags keyed by {@code Property#getUniqueId()}.
 */
public record ConfigBatchUpdateRequestPacket(String modId, String configId, CompoundTag updates) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<ConfigBatchUpdateRequestPacket> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("config_overhauled", "batch_update_request"));

    public static final StreamCodec<FriendlyByteBuf, ConfigBatchUpdateRequestPacket> STREAM_CODEC = StreamCodec.ofMember(
            ConfigBatchUpdateRequestPacket::write,
            ConfigBatchUpdateRequestPacket::new
    );

    public ConfigBatchUpdateRequestPacket {
        Objects.requireNonNull(modId, "modId cannot be null");
        Objects.requireNonNull(configId, "configId cannot be null");
        updates = updates != null ? updates : new CompoundTag();
    }

    private ConfigBatchUpdateRequestPacket(FriendlyByteBuf buf) {
        this(buf.readUtf(), buf.readUtf(), readCompoundOrEmpty(buf));
    }

    private static CompoundTag readCompoundOrEmpty(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        return tag != null ? tag : new CompoundTag();
    }

    private void write(FriendlyByteBuf buf) {
        buf.writeUtf(this.modId);
        buf.writeUtf(this.configId);
        buf.writeNbt(this.updates);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
