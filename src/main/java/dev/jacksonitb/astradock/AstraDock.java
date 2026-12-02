package dev.jacksonitb.astradock;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.jacksonitb.astradock.network.OpenLogPayload;
import dev.jacksonitb.astradock.network.OpenPadScreenPayload;
import dev.jacksonitb.astradock.network.OpenSchedulePayload;
import dev.jacksonitb.astradock.network.SetPadNamePayload;
import dev.jacksonitb.astradock.network.SetSchedulePayload;
import dev.jacksonitb.astradock.pad.PadEvents;
import dev.jacksonitb.astradock.schedule.Arrival;
import dev.jacksonitb.astradock.inventory.RocketCargoHandler;
import dev.jacksonitb.astradock.inventory.RocketFuelHandler;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(AstraDock.MOD_ID)
public class AstraDock {
    public static final String MOD_ID = "astra_dock";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MOD_ID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MOD_ID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredBlock<RocketDockBlock> ROCKET_DOCK = BLOCKS.register("rocket_dock",
            () -> new RocketDockBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GRAY)
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.METAL)
                    .requiresCorrectToolForDrops()
                    .isRedstoneConductor((state, level, pos) -> false)));

    public static final DeferredItem<BlockItem> ROCKET_DOCK_ITEM = ITEMS.registerSimpleBlockItem(ROCKET_DOCK);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RocketDockBlockEntity>> ROCKET_DOCK_BE = BLOCK_ENTITIES.register("rocket_dock",
            () -> BlockEntityType.Builder.of(RocketDockBlockEntity::new, ROCKET_DOCK.get()).build(null));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register("astra_dock", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.astra_dock"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ROCKET_DOCK_ITEM.get().getDefaultInstance())
            .displayItems((parameters, output) -> output.accept(ROCKET_DOCK_ITEM.get()))
            .build());

    public AstraDock(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        CREATIVE_TABS.register(modBus);
        modBus.addListener(AstraDock::registerCapabilities);
        modBus.addListener(AstraDock::registerPayloads);
        NeoForge.EVENT_BUS.addListener(PadEvents::onUse);
        NeoForge.EVENT_BUS.addListener(PadEvents::onBreak);
        NeoForge.EVENT_BUS.addListener(Arrival::onServerTick);
        NeoForge.EVENT_BUS.addListener(Arrival::onStop);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, blockEntity, side) -> {
            if (level == null || pos == null || level.isClientSide()) {
                return null;
            }
            return new RocketCargoHandler(level, pos);
        }, ROCKET_DOCK.get());
        event.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, blockEntity, side) -> {
            if (level == null || pos == null) {
                return null;
            }
            return new RocketFuelHandler(level, pos, side);
        }, ROCKET_DOCK.get());
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("3");
        registrar.playToClient(OpenPadScreenPayload.TYPE, OpenPadScreenPayload.STREAM_CODEC, OpenPadScreenPayload::handle);
        registrar.playToServer(SetPadNamePayload.TYPE, SetPadNamePayload.STREAM_CODEC, SetPadNamePayload::handle);
        registrar.playToClient(OpenSchedulePayload.TYPE, OpenSchedulePayload.STREAM_CODEC, OpenSchedulePayload::handle);
        registrar.playToServer(SetSchedulePayload.TYPE, SetSchedulePayload.STREAM_CODEC, SetSchedulePayload::handle);
        registrar.playToClient(OpenLogPayload.TYPE, OpenLogPayload.STREAM_CODEC, OpenLogPayload::handle);
    }
}
