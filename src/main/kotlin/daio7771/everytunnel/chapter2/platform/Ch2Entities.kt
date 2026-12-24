package daio7771.everytunnel.chapter2.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.level1.platform.FactoryNpcEntity
import daio7771.everytunnel.chapter2.level2.platform.ObservantGuardEntity
import daio7771.everytunnel.chapter2.level2.platform.ThrownPipeEntity
import daio7771.everytunnel.chapter2.level2.platform.VibrationCreatureEntity
import daio7771.everytunnel.chapter2.level3.platform.ArchiveHunterEntity
import daio7771.everytunnel.chapter2.level3.platform.UnknownGuardEntity
import daio7771.everytunnel.chapter2.level3.platform.ThrownLootEntity
import daio7771.everytunnel.chapter2.level4.platform.DockDirectorEntity
import daio7771.everytunnel.chapter2.prologue.platform.ScientistEntity
import net.fabricmc.fabric.api.`object`.builder.v1.entity.FabricDefaultAttributeRegistry
import net.fabricmc.fabric.api.`object`.builder.v1.entity.FabricEntityTypeBuilder
import net.minecraft.entity.EntityDimensions
import net.minecraft.entity.EntityType
import net.minecraft.entity.SpawnGroup
import net.minecraft.registry.Registries
import net.minecraft.registry.Registry
import net.minecraft.util.Identifier

/** Chapter 2's entities, registered by [daio7771.everytunnel.chapter2.Chapter2]; ids are the mod's (`every_tunnel:`). */
object Ch2Entities {

    /** A person of Chapter 2's Level 1: Rowan, the coworker, the workers ([FactoryNpcEntity]); the skin tells them apart. Never saved. */
    val FACTORY_NPC: EntityType<FactoryNpcEntity> = FabricEntityTypeBuilder.create(SpawnGroup.MISC, ::FactoryNpcEntity)
        .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
        .disableSaving()
        .disableSummon()
        .trackRangeBlocks(64)
        .trackedUpdateRate(1)
        .build()

    /** The scientist at his bench in Chapter 2's prologue (`PrologueSceneHooks`). Never saved. */
    val SCIENTIST: EntityType<ScientistEntity> =
        FabricEntityTypeBuilder.create<ScientistEntity>(SpawnGroup.MISC) { type, world -> ScientistEntity(type, world) }
            .dimensions(EntityDimensions.fixed(0.6f, 1.8f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(64)
            .build()

    /** The vibration creature of Level 2's pump room (phase 4). Never saved: the level puts it back when it starts. */
    val VIBRATION_CREATURE: EntityType<VibrationCreatureEntity> =
        FabricEntityTypeBuilder.create<VibrationCreatureEntity>(SpawnGroup.MISC) { type, world -> VibrationCreatureEntity(type, world) }
            .dimensions(EntityDimensions.fixed(1.6f, 3.5f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(96)
            .build()

    /** The Observant Guard of Level 2's vestibule and maintenance room (phase 5). Never saved: `Ch2L2Guard` makes it when the wall bursts. */
    val OBSERVANT_GUARD: EntityType<ObservantGuardEntity> =
        FabricEntityTypeBuilder.create<ObservantGuardEntity>(SpawnGroup.MISC) { type, world -> ObservantGuardEntity(type, world) }
            .dimensions(EntityDimensions.fixed(0.9f, 2.5f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(80)
            .build()

    /** The Director of Level 4's Loading Dock (Phase 4). Never saved: `Ch2L4Director` puts him in when the shipment is ready. */
    val DOCK_DIRECTOR: EntityType<DockDirectorEntity> =
        FabricEntityTypeBuilder.create<DockDirectorEntity>(SpawnGroup.MISC) { type, world -> DockDirectorEntity(type, world) }
            .dimensions(EntityDimensions.fixed(0.7f, 2.0f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(80)
            .build()

    /** A patrol car of the game's ending (`Ch2L4Exit`). Never saved. */
    val POLICE_CAR: EntityType<daio7771.everytunnel.chapter2.level4.platform.PoliceCarEntity> =
        FabricEntityTypeBuilder.create<daio7771.everytunnel.chapter2.level4.platform.PoliceCarEntity>(SpawnGroup.MISC) { type, world ->
            daio7771.everytunnel.chapter2.level4.platform.PoliceCarEntity(type, world)
        }
            .dimensions(EntityDimensions.fixed(3.0f, 1.8f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(96)
            .trackedUpdateRate(1)
            .build()

    /** One of the watchers of Level 4's corridor (Phase 6). Never saved: `Ch2L4Survivors` puts them there while the player is near. */
    val SURVIVOR: EntityType<daio7771.everytunnel.chapter2.level4.platform.SurvivorEntity> =
        FabricEntityTypeBuilder.create<daio7771.everytunnel.chapter2.level4.platform.SurvivorEntity>(SpawnGroup.MISC) { type, world ->
            daio7771.everytunnel.chapter2.level4.platform.SurvivorEntity(type, world)
        }
            .dimensions(EntityDimensions.fixed(0.7f, 2.7f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(64)
            .build()

    /** Level 4's last fight. Never saved: `Ch2L4Boss` spawns him. */
    val PALE_MAN_14: EntityType<daio7771.everytunnel.chapter2.level4.platform.PaleMan14Entity> =
        FabricEntityTypeBuilder.create<daio7771.everytunnel.chapter2.level4.platform.PaleMan14Entity>(SpawnGroup.MISC) { type, world ->
            daio7771.everytunnel.chapter2.level4.platform.PaleMan14Entity(type, world)
        }
            .dimensions(EntityDimensions.fixed(1.5f, 3.6f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(80)
            .build()

    /** A piece of pipe in flight (phase 6.1): thrown at Stone Maw, it breaks on whatever it hits. Never saved. */
    val THROWN_PIPE: EntityType<ThrownPipeEntity> =
        FabricEntityTypeBuilder.create<ThrownPipeEntity>(SpawnGroup.MISC) { type, world -> ThrownPipeEntity(type, world) }
            .dimensions(EntityDimensions.fixed(0.4f, 0.4f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(64)
            .trackedUpdateRate(2)
            .build()

    /** The Loot of Level 3's offices in flight (F2): thrown as a noise lure, it makes its noise where it lands. Never saved. */
    val THROWN_LOOT: EntityType<ThrownLootEntity> =
        FabricEntityTypeBuilder.create<ThrownLootEntity>(SpawnGroup.MISC) { type, world -> ThrownLootEntity(type, world) }
            .dimensions(EntityDimensions.fixed(0.3f, 0.3f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(64)
            .trackedUpdateRate(2)
            .build()

    /** A hunter of Level 3's Archives (F5). Never saved: `ArchiveHunters` puts them at their posts whenever the level starts. */
    val ARCHIVE_HUNTER: EntityType<ArchiveHunterEntity> =
        FabricEntityTypeBuilder.create<ArchiveHunterEntity>(SpawnGroup.MISC) { type, world -> ArchiveHunterEntity(type, world) }
            .dimensions(EntityDimensions.fixed(0.6f, 1.95f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(80)
            .build()

    /** The Unknown Guard easter egg of Level 3's maze (F5.5): stands far off watching. Never saved: `UnknownGuards` puts it there when the level starts. */
    val UNKNOWN_GUARD: EntityType<UnknownGuardEntity> =
        FabricEntityTypeBuilder.create<UnknownGuardEntity>(SpawnGroup.MISC) { type, world -> UnknownGuardEntity(type, world) }
            .dimensions(EntityDimensions.fixed(0.6f, 1.95f))
            .disableSaving()
            .disableSummon()
            .trackRangeBlocks(96)
            .build()

    fun register() {
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "thrown_pipe"), THROWN_PIPE)
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "thrown_loot"), THROWN_LOOT)
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "factory_npc"), FACTORY_NPC)
        FabricDefaultAttributeRegistry.register(FACTORY_NPC, FactoryNpcEntity.createAttributes())
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "scientist"), SCIENTIST)
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "vibration_creature"), VIBRATION_CREATURE)
        FabricDefaultAttributeRegistry.register(VIBRATION_CREATURE, VibrationCreatureEntity.createAttributes())
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "observant_guard"), OBSERVANT_GUARD)
        FabricDefaultAttributeRegistry.register(OBSERVANT_GUARD, ObservantGuardEntity.createAttributes())
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "dock_director"), DOCK_DIRECTOR)
        FabricDefaultAttributeRegistry.register(DOCK_DIRECTOR, DockDirectorEntity.createAttributes())
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "survivor"), SURVIVOR)
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "police_car"), POLICE_CAR)
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "pale_man_14"), PALE_MAN_14)
        FabricDefaultAttributeRegistry.register(PALE_MAN_14, daio7771.everytunnel.chapter2.level4.platform.PaleMan14Entity.createAttributes())
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "archive_hunter"), ARCHIVE_HUNTER)
        FabricDefaultAttributeRegistry.register(ARCHIVE_HUNTER, ArchiveHunterEntity.createAttributes())
        Registry.register(Registries.ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "unknown_guard"), UNKNOWN_GUARD)
        FabricDefaultAttributeRegistry.register(UNKNOWN_GUARD, UnknownGuardEntity.createAttributes())
    }
}
