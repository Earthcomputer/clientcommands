package net.earthcomputer.clientcommands.util;

import com.google.common.collect.Iterables;
import com.mojang.logging.LogUtils;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandler;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.util.Util;
import net.minecraft.world.item.Item;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Set;

public abstract sealed class MultiVersionCompat {
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final int V1_7_2 = 4;
    public static final int V1_8 = 47;
    public static final int V1_9 = 107;
    public static final int V1_11 = 315;
    public static final int V1_11_1 = 316;
    public static final int V1_12 = 335;
    public static final int V1_13 = 393;
    public static final int V1_13_2 = 404;
    public static final int V1_14 = 477;
    public static final int V1_14_1 = 480;
    public static final int V1_14_2 = 485;
    public static final int V1_15 = 573;
    public static final int V1_15_2 = 578;
    public static final int V1_16 = 735;
    public static final int V1_17 = 755;
    public static final int V1_17_1 = 756;
    public static final int V1_18 = 757;
    public static final int V1_18_2 = 758;
    public static final int V1_19 = 759;
    public static final int V1_19_3 = 761;
    public static final int V1_19_4 = 762;
    public static final int V1_20 = 763;
    public static final int V1_20_5 = 766;
    public static final int V1_20_6 = 766;
    public static final int V1_21 = 767;
    public static final int V1_21_2 = 768;
    public static final int V1_21_9 = 773;
    public static final int V1_21_11 = 774;
    public static final int V26_3 = 777;
    public static final int V26_4 = 778;

    public abstract int getProtocolVersion();

    public abstract String getProtocolName();

    public boolean doesItemExist(Item item) {
        return true;
    }

    public static final MultiVersionCompat INSTANCE = Util.make(() -> {
        // the old server gametests connect to old versions through ViaFabricPlus, rather than simulating them
        if (System.getProperty("fabric.client.gametest") != null && !FabricLoader.getInstance().isModLoaded("viafabricplus")) {
            return new GameTestDebug();
        }

        try {
            FabricLoader loader = FabricLoader.getInstance();
            if (loader.isModLoaded("viafabric")) {
                return new ViaFabric();
            } else if (loader.isModLoaded("viafabricplus")) {
                return new ViaFabricPlus();
            } else {
                return new None();
            }
        } catch (ReflectiveOperationException e) {
            LOGGER.error("Could not load proper MultiVersionCompat", e);
            return new None();
        }
    });

    public static final class GameTestDebug extends MultiVersionCompat {
        private int protocolVersion = SharedConstants.getProtocolVersion();
        private String protocolName = SharedConstants.getCurrentVersion().name();

        private GameTestDebug() {
        }

        public void setProtocolVersion(int protocolVersion, String protocolName) {
            this.protocolVersion = protocolVersion;
            this.protocolName = protocolName;
        }

        public void clearProtocolVersionOverride() {
            this.protocolVersion = SharedConstants.getProtocolVersion();
            this.protocolName = SharedConstants.getCurrentVersion().name();
        }

        public boolean hasProtocolVersionOverride() {
            return protocolVersion != SharedConstants.getProtocolVersion();
        }

        @Override
        public int getProtocolVersion() {
            return protocolVersion;
        }

        @Override
        public String getProtocolName() {
            return protocolName;
        }
    }

    private static final class None extends MultiVersionCompat {
        @Override
        public int getProtocolVersion() {
            return SharedConstants.getProtocolVersion();
        }

        @Override
        public String getProtocolName() {
            return SharedConstants.getCurrentVersion().name();
        }
    }

    private static abstract sealed class AbstractViaVersion extends MultiVersionCompat {
        protected final Class<?> protocolVersion;
        private final Method getVersion;
        private final Method getIncludedVersions;

        private AbstractViaVersion() throws ReflectiveOperationException {
            protocolVersion = Class.forName("com.viaversion.viaversion.api.protocol.version.ProtocolVersion");
            getVersion = protocolVersion.getMethod("getVersion");
            getIncludedVersions = protocolVersion.getMethod("getIncludedVersions");
        }

        protected abstract Object getCurrentVersion() throws ReflectiveOperationException;

        @Override
        public int getProtocolVersion() {
            try {
                return (Integer) getVersion.invoke(getCurrentVersion());
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        @SuppressWarnings("unchecked")
        @Override
        public String getProtocolName() {
            Set<String> includedVersions;
            try {
                includedVersions = (Set<String>) getIncludedVersions.invoke(getCurrentVersion());
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
            // the returned set is sorted, so the last version is the latest one
            return Iterables.getLast(includedVersions);
        }
    }

    private static final class ViaFabric extends AbstractViaVersion {
        private final Class<?> fabricDecodeHandler;
        private final Field channel;
        private final Method getInfo;
        private final Method getProtocolInfo;
        private final Method getServerProtocolVersion;
        private final Method isRegistered;
        private final Method getProtocol;

        private ViaFabric() throws ReflectiveOperationException {
            fabricDecodeHandler = Class.forName("com.viaversion.fabric.common.handler.FabricDecodeHandler");
            getInfo = fabricDecodeHandler.getMethod("getInfo");
            getProtocolInfo = getInfo.getReturnType().getMethod("getProtocolInfo");
            getServerProtocolVersion = getProtocolInfo.getReturnType().getMethod("getServerProtocolVersion");
            isRegistered = protocolVersion.getMethod("isRegistered", int.class);
            getProtocol = protocolVersion.getMethod("getProtocol", int.class);

            Field channelField = null;
            for (Field field : Connection.class.getDeclaredFields()) {
                if (field.getType() == Channel.class) {
                    channelField = field;
                    channelField.setAccessible(true);
                    break;
                }
            }
            if (channelField == null) {
                throw new NoSuchFieldException("Could not find channel field in ClientConnection");
            }
            channel = channelField;
        }

        @Override
        public int getProtocolVersion() {
            try {
                return doGetProtocolVersion();
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        @Override
        protected Object getCurrentVersion() throws ReflectiveOperationException {
            int protocolVersion = doGetProtocolVersion();

            if (!(Boolean) isRegistered.invoke(null, protocolVersion)) {
                protocolVersion = SharedConstants.getProtocolVersion();
            }
            return getProtocol.invoke(null, protocolVersion);
        }

        private int doGetProtocolVersion() throws ReflectiveOperationException {
            int protocolVersion = SharedConstants.getProtocolVersion();

            // https://github.com/ViaVersion/ViaFabric/blob/fda8d39147d46c80698d204538ede790f02589f6/viafabric-mc18/src/main/java/com/viaversion/fabric/mc18/mixin/debug/client/MixinDebugHud.java
            ClientPacketListener packetListener = Minecraft.getInstance().getConnection();
            if (packetListener != null) {
                Channel channel = (Channel) this.channel.get(packetListener.getConnection());
                ChannelHandler viaDecoder = channel.pipeline().get("via-decoder");
                if (fabricDecodeHandler.isInstance(viaDecoder)) {
                    Object user = getInfo.invoke(viaDecoder);
                    Object protocol = getProtocolInfo.invoke(user);
                    if (protocol != null) {
                        protocolVersion = (Integer) getServerProtocolVersion.invoke(protocol);
                    }
                }
            }

            return protocolVersion;
        }
    }

    private static final class ViaFabricPlus extends AbstractViaVersion {
        private final Method viaFabricPlusApi;
        private final Method getTargetVersion;
        private final Method getLimitations;
        private final Method olderThan;
        private final Method itemExistsInConnection;
        private final Object release1_7_2Version;

        private ViaFabricPlus() throws ReflectiveOperationException {
            Class<?> viaFabricPlus = Class.forName("com.viaversion.viafabricplus.ViaFabricPlus");
            Class<?> viaFabricPlusApiClass = Class.forName("com.viaversion.viafabricplus.api.ViaFabricPlusAPI");
            Class<?> limitations = Class.forName("com.viaversion.viafabricplus.api.protocoltranslator.Limitations");
            Class<?> protocolVersion = Class.forName("com.viaversion.viaversion.api.protocol.version.ProtocolVersion");
            viaFabricPlusApi = viaFabricPlus.getMethod("api");
            getTargetVersion = viaFabricPlusApiClass.getMethod("targetVersion");
            getLimitations = viaFabricPlusApiClass.getMethod("limitations");
            olderThan = protocolVersion.getMethod("olderThan", protocolVersion);
            itemExistsInConnection = limitations.getMethod("itemExistsInConnection", Item.class);
            release1_7_2Version = protocolVersion.getField("v1_7_2").get(null);
        }

        @Override
        public int getProtocolVersion() {
            try {
                final boolean isOlderThan1_7_2 = (boolean) olderThan.invoke(getTargetVersion.invoke(getApi()), release1_7_2Version);
                if (isOlderThan1_7_2) {
                    return V1_7_2;
                } else {
                    return super.getProtocolVersion();
                }
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        @Override
        protected Object getCurrentVersion() throws ReflectiveOperationException {
            return getTargetVersion.invoke(getApi());
        }

        @Override
        public boolean doesItemExist(Item item) {
            try {
                return (Boolean) itemExistsInConnection.invoke(getLimitations.invoke(getApi()), item);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }

        private Object getApi() {
            try {
                return viaFabricPlusApi.invoke(null);
            } catch (ReflectiveOperationException e) {
                throw new RuntimeException(e);
            }
        }
    }
}
