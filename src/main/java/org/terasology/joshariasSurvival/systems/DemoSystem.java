// Copyright 2015 The Terasology Foundation
// SPDX-License-Identifier: Apache-2.0

package org.terasology.joshariasSurvival.systems;

import org.joml.RoundingMode;
import org.joml.Vector3f;
import org.joml.Vector3i;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.terasology.engine.entitySystem.entity.EntityManager;
import org.terasology.engine.entitySystem.entity.EntityRef;
import org.terasology.engine.entitySystem.systems.BaseComponentSystem;
import org.terasology.engine.entitySystem.systems.RegisterSystem;
import org.terasology.engine.input.cameraTarget.CameraTargetSystem;
import org.terasology.engine.logic.console.commandSystem.annotations.Command;
import org.terasology.engine.logic.console.commandSystem.annotations.CommandParam;
import org.terasology.engine.logic.console.commandSystem.annotations.Sender;
import org.terasology.gestalt.entitysystem.event.ReceiveEvent;
import org.terasology.module.inventory.components.InventoryComponent;
import org.terasology.module.inventory.events.InventorySlotChangedEvent;
import org.terasology.module.inventory.systems.InventoryManager;
import org.terasology.engine.logic.location.LocationComponent;
import org.terasology.engine.network.ClientComponent;
import org.terasology.engine.registry.In;
import org.terasology.engine.world.BlockEntityRegistry;
import org.terasology.engine.world.WorldProvider;
import org.terasology.engine.world.block.BlockManager;
import org.terasology.engine.world.block.BlockUri;
import org.terasology.engine.world.block.items.BlockItemComponent;
import org.terasology.engine.world.block.items.BlockItemFactory;
import org.terasology.engine.world.block.items.OnBlockItemPlaced;
import org.terasology.engine.logic.common.DisplayNameComponent;
import org.terasology.engine.logic.inventory.ItemComponent;
import org.terasology.machines.ExtendedInventoryManager;
import org.terasology.workstation.component.WorkstationComponent;

import java.util.ArrayList;

@RegisterSystem
public class DemoSystem extends BaseComponentSystem {
    private static final Logger logger = LoggerFactory.getLogger(DemoSystem.class);

    @In
    BlockManager blockManager;
    @In
    InventoryManager inventoryManager;
    @In
    EntityManager entityManager;
    @In
    WorldProvider worldProvider;
    @In
    BlockEntityRegistry blockEntityRegistry;
    @In
    CameraTargetSystem cameraTargetSystem;

    /**
     * Diagnostic: at DEBUG level, trace every inventory slot change, everywhere - useful when chasing save/load
     * item-loss bugs, silent otherwise. Enable by raising this class's log level (e.g. in logback.xml, or
     * {@code -Dlogback.configurationFile=...}) to DEBUG.
     */
    @ReceiveEvent
    public void onInventorySlotChanged(InventorySlotChangedEvent event, EntityRef entity) {
        if (!logger.isDebugEnabled()) {
            return;
        }
        boolean isWorkstation = entity.hasComponent(WorkstationComponent.class);
        logger.debug("jsInventoryTrace: {} entity id={} slot={} old={} new={}",
                isWorkstation ? "WORKSTATION" : "inventory",
                entity.getId(),
                event.getSlot(),
                describeItem(event.getOldItem()),
                describeItem(event.getNewItem()));
    }

    private String describeItem(EntityRef item) {
        if (!item.exists()) {
            return "none";
        }
        DisplayNameComponent displayNameComponent = item.getComponent(DisplayNameComponent.class);
        ItemComponent itemComponent = item.getComponent(ItemComponent.class);
        String name = displayNameComponent != null ? displayNameComponent.name : "?";
        int stackCount = itemComponent != null ? itemComponent.stackCount : -1;
        return String.format("%s x%d id=%d persistent=%b", name, stackCount, item.getId(), item.isPersistent());
    }

    @Command(shortDescription = "Diagnostic: dump inventory slot contents and their save-persistence flag",
            runOnServer = true)
    public String jsInventoryDump(@Sender EntityRef client) {
        EntityRef character = client.getComponent(ClientComponent.class).character;
        StringBuilder result = new StringBuilder();
        int numSlots = inventoryManager.getNumSlots(character);
        for (int slot = 0; slot < numSlots; slot++) {
            EntityRef item = inventoryManager.getItemInSlot(character, slot);
            if (!item.exists()) {
                continue;
            }
            result.append(String.format("slot %d: %s%n", slot, describeItem(item)));
        }
        return result.length() == 0 ? "Inventory empty" : result.toString();
    }

    @Command(shortDescription = "Diagnostic: dump inventory slot contents of the block/entity you're looking at",
            runOnServer = true)
    public String jsWorkstationDump() {
        EntityRef target = cameraTargetSystem.getTarget();
        if (!target.exists()) {
            return "Not looking at anything with a target.";
        }
        if (!target.hasComponent(InventoryComponent.class)) {
            return "Target (id=" + target.getId() + ") has no inventory.";
        }
        StringBuilder result = new StringBuilder();
        result.append(String.format("Target id=%d isWorkstation=%b%n", target.getId(),
                target.hasComponent(WorkstationComponent.class)));
        int numSlots = inventoryManager.getNumSlots(target);
        for (int slot = 0; slot < numSlots; slot++) {
            EntityRef item = inventoryManager.getItemInSlot(target, slot);
            if (!item.exists()) {
                continue;
            }
            result.append(String.format("slot %d: %s%n", slot, describeItem(item)));
        }
        return result.toString();
    }

    @Command(shortDescription = "Gives items to demonstrate Josharias Survival", runOnServer = true)
    public String jsStarterPack(@CommandParam(value = "module", required = false) String pack, @Sender EntityRef client) {
        BlockItemFactory blockFactory = new BlockItemFactory(entityManager);
        EntityRef player = client.getComponent(ClientComponent.class).character;
        ArrayList<String> items = new ArrayList<>();
        if (pack == null || pack.equalsIgnoreCase("ManualLabor")) {
            inventoryManager.giveItem(player, EntityRef.NULL, createSupplyChest(
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:CrudeHammer", 1),
                blockFactory.newInstance(blockManager.getBlockFamily("Stone"), 32),
                blockFactory.newInstance(blockManager.getBlockFamily("IronOre"), 32),
                blockFactory.newInstance(blockManager.getBlockFamily("CoalOre"), 32),
                blockFactory.newInstance(blockManager.getBlockFamily("OakTrunk"), 32),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Mallet", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:MetalFile", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Saw", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Pliers", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Screwdriver", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Wrench", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:SledgeHammer", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Axe", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Pickaxe", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Shovel", 1),
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:MagnifyingGlass", 1)
            ));
            inventoryManager.giveItem(player, EntityRef.NULL, createSupplyChest(
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:Plank", 32)
            ));
            inventoryManager.giveItem(player, EntityRef.NULL, createSupplyChest(
                ExtendedInventoryManager.createItem(entityManager, "ManualLabor:WoodenBucket", 1)
            ));
            items.add("AssemblyTable");
            items.add("ToolAssemblyTable");
            items.add("Firebox");
            items.add("Hearth");
            items.add("Sifter");
            items.add("Campfire");
        }


        if (pack == null || pack.equalsIgnoreCase("IRLCorp")) {
            inventoryManager.giveItem(player, EntityRef.NULL, createSupplyChest(
                ExtendedInventoryManager.createItem(entityManager, "WindmillSail", 1),
                blockFactory.newInstance(blockManager.getBlockFamily("WoodenAxle"), 32)
            ));
            inventoryManager.giveItem(player, EntityRef.NULL, createSupplyChest(
                ExtendedInventoryManager.createItem(entityManager, "SubstanceMatters:MaterialItem#ManualLabor:Chunks|SubstanceMatters:Coal", 99),
                blockFactory.newInstance(blockManager.getBlockFamily("Axle"), 32)
            ));
            inventoryManager.giveItem(player, EntityRef.NULL, createSupplyChest(
                blockFactory.newInstance(blockManager.getBlockFamily("ConveyorBelt"), 32)
            ));
            inventoryManager.giveItem(player, EntityRef.NULL, createSupplyChest(
                blockFactory.newInstance(blockManager.getBlockFamily("FluidPipe"), 32)
            ));
            items.add("Windmill");
            items.add("WoodenAxle");
            items.add("WoodenGearBox");
            items.add("Axle");
            items.add("GearBox");
            items.add("Engine");
            items.add("Crusher");
            items.add("Sawmill");
            items.add("Grinder");
            items.add("FrictionHeater");
            items.add("ConveyorBelt");
            items.add("ItemExtractor");
            items.add("FluidPump");
            items.add("FluidPipe");
            items.add("FluidTank");
        }

        for (String itemName : items) {
            inventoryManager.giveItem(player, EntityRef.NULL, blockFactory.newInstance(blockManager.getBlockFamily(itemName), 1));
        }

        return "You received the Josharias Survival " + pack + " starter pack";
    }

    private EntityRef createSupplyChest(EntityRef... items) {
        BlockItemFactory blockFactory = new BlockItemFactory(entityManager);

        EntityRef chest = blockFactory.newInstance(blockManager.getBlockFamily("CoreAdvancedAssets:Chest"), 1);
        chest.addComponent(new InventoryComponent(items.length));

        for (EntityRef item : items) {
            inventoryManager.giveItem(chest, chest, item);
        }

        return chest;
    }

    @Command(shortDescription = "Places items in a line", runOnServer = true)
    public String jsPlaceInventory(@Sender EntityRef client) {
        EntityRef character = client.getComponent(ClientComponent.class).character;
        LocationComponent locationComponent = character.getComponent(LocationComponent.class);
        Vector3i characterPos = new Vector3i(locationComponent.getWorldPosition(new Vector3f()).add(.5f, .5f, .5f),
            RoundingMode.FLOOR);

        int itemsPlaced = 0;
        int supplyChestsPlaced = 0;
        for (EntityRef item : ExtendedInventoryManager.iterateItems(inventoryManager, character)) {
            BlockItemComponent blockItemComponent = item.getComponent(BlockItemComponent.class);
            if (blockItemComponent != null) {
                Vector3i pos = new Vector3i(characterPos.x + itemsPlaced * 2 + 2, characterPos.y, characterPos.z);
                if (blockItemComponent.blockFamily.getURI().equals(new BlockUri("CoreAdvancedAssets:Chest"))) {
                    pos = new Vector3i(pos.x - 2, pos.y, pos.z + 2);
                    supplyChestsPlaced++;
                } else {
                    itemsPlaced++;
                }

                worldProvider.setBlock(pos, blockItemComponent.blockFamily.getArchetypeBlock());
                item.send(new OnBlockItemPlaced(pos, blockEntityRegistry.getBlockEntityAt(pos), EntityRef.NULL));
                item.destroy();
            }
        }

        return itemsPlaced + " blocks placed";
    }
}
