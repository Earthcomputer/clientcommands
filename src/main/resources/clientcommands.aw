accessWidener v2 official

# c2c
accessible field net/minecraft/client/multiplayer/AccountProfileKeyPairManager keyPair Ljava/util/concurrent/CompletableFuture;

# cchess
accessible field net/minecraft/client/gui/components/AbstractButton TEXT_MARGIN I

# Command Handling
accessible field net/minecraft/client/gui/Hud overlayMessageTime I
accessible field net/minecraft/client/gui/components/CommandSuggestions ARGUMENT_STYLES Ljava/util/List;
accessible field net/minecraft/commands/CommandBox dispatcher Lcom/mojang/brigadier/CommandDispatcher;

# Data Query Handler
accessible field net/minecraft/client/DebugQueryHandler transactionId I

# cfinditem
accessible field net/minecraft/world/inventory/AbstractContainerMenu menuType Lnet/minecraft/world/inventory/MenuType;
accessible method net/minecraft/world/level/block/ShulkerBoxBlock canOpen (Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/entity/ShulkerBoxBlockEntity;)Z

# cfish
accessible field net/minecraft/world/entity/item/ItemEntity DATA_ITEM Lnet/minecraft/network/syncher/EntityDataAccessor;
accessible method net/minecraft/world/entity/projectile/FishingHook canHitEntity (Lnet/minecraft/world/entity/Entity;)Z

# cfps
accessible field com/mojang/blaze3d/platform/MonitorManager monitors Lit/unimi/dsi/fastutil/ints/Int2ObjectMap;
accessible field com/mojang/blaze3d/platform/Window monitorManager Lcom/mojang/blaze3d/platform/MonitorManager;

# cgive
accessible method net/minecraft/world/entity/player/Inventory addResource (ILnet/minecraft/world/item/ItemStack;)I
accessible method net/minecraft/world/entity/player/Inventory hasRemainingSpaceForItem (Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z

# ckit
accessible field net/minecraft/world/entity/LivingEntity equipment Lnet/minecraft/world/entity/EntityEquipment;

# clisten
accessible field net/minecraft/network/Connection channel Lio/netty/channel/Channel;
accessible field net/minecraft/network/PacketDecoder protocolInfo Lnet/minecraft/network/ProtocolInfo;
accessible field net/minecraft/network/PacketEncoder protocolInfo Lnet/minecraft/network/ProtocolInfo;
accessible field net/minecraft/network/codec/IdDispatchCodec toId Lit/unimi/dsi/fastutil/objects/Object2IntMap;

# cmap
accessible method net/minecraft/client/Screenshot getFile (Ljava/io/File;)Ljava/io/File;

# cposteffect
accessible method net/minecraft/client/renderer/GameRenderer setSpectatedEntityPostEffect (Lnet/minecraft/resources/Identifier;)V
accessible field net/minecraft/client/renderer/ShaderManager postChains Lnet/minecraft/client/renderer/ShaderManager$PostChainCache;
accessible field net/minecraft/client/renderer/ShaderManager$PostChainCache configs Lnet/minecraft/client/renderer/ShaderManager$Configs;

# crelog
accessible field net/minecraft/client/gui/screens/DisconnectedScreen parent Lnet/minecraft/client/gui/screens/Screen;

# ctranslate
accessible class net/minecraft/client/gui/components/ChatComponent$ClickableTextOnlyGraphicsAccess
accessible field net/minecraft/client/gui/components/ChatComponent$ClickableTextOnlyGraphicsAccess output Lnet/minecraft/client/gui/ActiveTextCollector;
accessible field net/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder testX I
accessible field net/minecraft/client/gui/ActiveTextCollector$ClickableStyleFinder testY I
accessible field net/minecraft/client/gui/screens/ChatScreen input Lnet/minecraft/client/gui/components/EditBox;

# cserverseed
accessible field net/minecraft/world/entity/player/Player enchantmentSeed I
accessible field net/minecraft/world/level/biome/BiomeManager biomeZoomSeed J

# Game Options
accessible field net/minecraft/client/OptionInstance value Ljava/lang/Object;

# Length Extender
accessible field net/minecraft/client/gui/components/EditBox maxLength I

# Render Queue
accessible method net/minecraft/client/renderer/rendertype/RenderType create (Ljava/lang/String;Lnet/minecraft/client/renderer/rendertype/RenderSetup;)Lnet/minecraft/client/renderer/rendertype/RenderType;

# RNG Events
accessible method net/minecraft/world/entity/Entity isInvulnerableToBase (Lnet/minecraft/world/damagesource/DamageSource;)Z
accessible field net/minecraft/world/entity/LivingEntity lastHurt F
accessible field net/minecraft/world/entity/decoration/ArmorStand invisible Z
accessible field net/minecraft/world/level/levelgen/LegacyRandomSource seed Ljava/util/concurrent/atomic/AtomicLong;

# Server-side find item
accessible field net/minecraft/server/level/ChunkMap visibleChunkMap Lit/unimi/dsi/fastutil/longs/Long2ObjectLinkedOpenHashMap;
accessible field net/minecraft/world/entity/animal/equine/AbstractHorse inventory Lnet/minecraft/world/SimpleContainer;
