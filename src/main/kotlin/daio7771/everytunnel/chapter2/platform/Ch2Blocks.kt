package daio7771.everytunnel.chapter2.platform

import daio7771.everytunnel.common.EveryTunnel
import daio7771.everytunnel.chapter2.level1.platform.AnalyzerBlock
import daio7771.everytunnel.chapter2.level1.platform.BadgeReaderBlock
import daio7771.everytunnel.chapter2.level1.platform.CentrifugeBlock
import daio7771.everytunnel.chapter2.level1.platform.CentrifugeBlockEntity
import daio7771.everytunnel.chapter2.level1.platform.MixingTankBlock
import daio7771.everytunnel.chapter2.level1.platform.ReagentBottleBlock
import daio7771.everytunnel.chapter2.level1.platform.KeypadBlock
import daio7771.everytunnel.chapter2.level1.platform.PortraitBlock
import daio7771.everytunnel.chapter2.level1.platform.DirtSpotBlock
import daio7771.everytunnel.chapter2.level1.platform.LeaningBroomBlock
import daio7771.everytunnel.chapter2.level1.platform.ManholeBlock
import daio7771.everytunnel.chapter2.level1.platform.NonameTerminalBlock
import daio7771.everytunnel.chapter2.level1.platform.SampleTubeBlock
import daio7771.everytunnel.chapter2.level1.platform.TimeClockBlock
import daio7771.everytunnel.chapter2.level2.platform.CatacombLampBlock
import daio7771.everytunnel.chapter2.level2.platform.CatacombStairsBlock
import daio7771.everytunnel.chapter2.level2.platform.RustStainBlock
import daio7771.everytunnel.chapter2.level2.platform.ScatterBlock
import daio7771.everytunnel.chapter2.level2.platform.CeilingCableBlock
import daio7771.everytunnel.chapter2.level2.platform.PumpBeaconBlock
import daio7771.everytunnel.chapter2.level2.platform.TrapBreakerBlock
import daio7771.everytunnel.chapter2.level2.platform.LiftIndicatorBlock
import daio7771.everytunnel.chapter2.level3.platform.ArchivePropBlock
import daio7771.everytunnel.chapter2.level4.platform.HouseCabinetBlock
import daio7771.everytunnel.chapter2.level4.platform.HousePortraitBlock
import daio7771.everytunnel.chapter2.level4.platform.HouseValveBlock
import daio7771.everytunnel.chapter2.level3.platform.ChalkFrameBlock
import daio7771.everytunnel.chapter2.level3.platform.LibraryBookBlock
import daio7771.everytunnel.chapter2.level3.platform.TheaterSeatBlock
import daio7771.everytunnel.common.platform.BlockShapes.box
import daio7771.everytunnel.common.platform.FluorescentLightBlock
import daio7771.everytunnel.common.platform.LinkedDoorBlock
import daio7771.everytunnel.common.platform.ModBlocks
import daio7771.everytunnel.common.platform.ModSoundGroups
import daio7771.everytunnel.common.platform.PropBlock
import daio7771.everytunnel.common.platform.RowFurnitureBlock
import daio7771.everytunnel.common.platform.SecurityCameraBlock
import daio7771.everytunnel.common.platform.SecurityCameraBlockEntity
import daio7771.everytunnel.common.platform.StackFurnitureBlock
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents
import net.fabricmc.fabric.api.`object`.builder.v1.block.entity.FabricBlockEntityTypeBuilder
import net.minecraft.block.Block
import net.minecraft.state.property.IntProperty
import net.minecraft.block.BlockSetType
import net.minecraft.block.DoorBlock
import net.minecraft.block.MapColor
import net.minecraft.block.SlabBlock
import net.minecraft.block.WallBlock
import net.minecraft.block.TransparentBlock
import net.minecraft.block.entity.BlockEntityType
import net.minecraft.item.BlockItem
import net.minecraft.item.Item
import net.minecraft.registry.Registries
import net.minecraft.registry.Registry
import net.minecraft.sound.BlockSoundGroup
import net.minecraft.util.Identifier

/**
 * Chapter 2's blocks, registered by [daio7771.everytunnel.chapter2.Chapter2] after Chapter 1's ([ModBlocks], whose settings and
 * shapes they share), and added to the end of the same "Every Tunnel" creative tab. Their ids are the mod's (`every_tunnel:`), as
 * before the chapters were split, so worlds keep them. Models and textures come from `tools/blocks/common/generate.py`, which reads
 * this file too.
 */
object Ch2Blocks {

    private val all = mutableListOf<Pair<String, Block>>()

    /** The time clock of Chapter 2's Level 1: a card reader that clocks the new hire in ([TimeClockBlock]); the same models. */
    val TIME_CLOCK: Block = register(
        "time_clock",
        TimeClockBlock(ModBlocks.props(MapColor.BLACK, ModSoundGroups.PLASTIC).luminance { 2 }.noCollision()),
    )

    /** The predecessor's locker in the lockers' room: Level 3's locker, its door ajar and the name on its plate scratched out. */
    val PREDECESSOR_LOCKER: Block = register("predecessor_locker", StackFurnitureBlock(ModBlocks.props(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL), listOf(box(1, 0, 1, 15, 16, 16))))

    /** The factory's decorative cameras: Level 5's camera, sweeping instead of following the player (its own block entity type). */
    val FACTORY_CAMERA: Block = register("factory_camera", SecurityCameraBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.PLASTIC).noCollision()) { FACTORY_CAMERA_ENTITY })

    /**
     * Chapter 2's prologue, on the scientist's bench (`tools/prologue/chapter2/room.py`): a radiation counter whose amber screen
     * keeps climbing, a voice recorder with its red light blinking, a rack of glowing test tubes. Only to look at.
     */
    val RADIATION_COUNTER: Block = register("radiation_counter", PropBlock(ModBlocks.props(MapColor.BLACK, ModSoundGroups.PLASTIC).noCollision().luminance { 6 }, listOf(box(2, 0, 5, 14, 9, 11))))
    val VOICE_RECORDER: Block = register("voice_recorder", PropBlock(ModBlocks.props(MapColor.BLACK, ModSoundGroups.PLASTIC).noCollision().luminance { 2 }, listOf(box(6, 0, 4, 10, 2, 11))))
    val TUBE_RACK: Block = register("tube_rack", PropBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.PLASTIC).noCollision().luminance { 4 }, listOf(box(2, 0, 5, 14, 10, 9))))

    /**
     * Chapter 2 Level 3's CRT screens (F1: only to look at; the map places one in the reception, the Theater and the dead ends of the maze,
     * each with an anchor in front of it): a wooden-cased television, its glass a faint cold static, standing on the floor and turned to a side.
     */
    val CRT_SCREEN: Block = register("crt_screen", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD).luminance { 4 }, listOf(box(2, 0, 4, 14, 11, 16))))

    /**
     * Chapter 2 Level 3's offices (F2): what stands on a desk to be picked up with a right click (`Ch2L3Objects`): one block, its `object` property
     * picks which of the seven things it shows. It takes the place of its desk's middle slab (the slab is its collision); the map places them and the level keeps them as its counters say.
     */
    val ARCHIVE_PROP: Block = register("archive_prop", ArchivePropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD)))

    /**
     * Chapter 2 Level 3's Pillars room (F3): the frame on each pillar's aisle face with a chalk drawing of the object that goes on it (the `object`
     * property picks the drawing). Only to look at; the map places them (`tools/map/chapter2/ch2l3/decor.py`).
     */
    val CHALK_FRAME: Block = register("chalk_frame", ChalkFrameBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD).noCollision()))

    /**
     * Chapter 2 Level 3's library of the fourth dimension (F12B-2): one of its five books, a blue-grey hardback lying flat and drawn full bright, a copy of
     * Chapter 1 Level 3's office book ([LibraryBookBlock]; the puzzle is `Ch2L3Library`).
     */
    val LIBRARY_BOOK: Block = register(
        "library_book",
        LibraryBookBlock(ModBlocks.props(MapColor.BLUE, ModSoundGroups.CARDBOARD).noCollision().emissiveLighting { _, _, _ -> true }, listOf(box(4, 0, 3, 12, 2.5, 13))),
    )

    /**
     * Chapter 2 Level 3's white area (F7.5): a full block of pure white that gives light, whose model takes no face shading and which the renderer draws at
     * full brightness whatever the light, so a room of it is all one white (the white area's walls, floor and ceiling; `tools/map/chapter2/ch2l3/layout.json`).
     */
    val WHITE_VOID: Block = register("white_void", Block(ModBlocks.solid(MapColor.WHITE, ModSoundGroups.PLASTIC).luminance { 15 }.emissiveLighting { _, _, _ -> true }))

    /**
     * Chapter 2 Level 3's F9 textures (`tools/blocks/common/generate.py`, `tools/map/chapter2/ch2l3/`): the lift's door leaf and the lining of its cab, the white
     * area's door leaf, and the chase corridor's wall and floor (bleached paper, bright like the white void). Plain full blocks the map places.
     */
    val LIFT_DOOR: Block = register("lift_door", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val LIFT_CAB: Block = register("lift_cab", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val WHITE_DOOR: Block = register("white_door", Block(ModBlocks.solid(MapColor.WHITE, ModSoundGroups.SHEET_METAL)))
    val CHASE_WALL: Block = register("chase_wall", Block(ModBlocks.solid(MapColor.WHITE, ModSoundGroups.PLASTIC).luminance { 15 }.emissiveLighting { _, _, _ -> true }))
    val CHASE_FLOOR: Block = register("chase_floor", Block(ModBlocks.solid(MapColor.WHITE, ModSoundGroups.PLASTIC).luminance { 15 }.emissiveLighting { _, _, _ -> true }))

    /**
     * Chapter 2 Level 3's F10A textures (`tools/blocks/common/generate.py`, the `wood` style of `tools/map/chapter2/ch2l3/layout.json`): the neglected 1970s office's
     * shell, plain full blocks the map places: strip parquet (two wears) for the floor, dark panelling for the dado, the chair rail, striped wallpaper (clean and
     * stained) for the upper wall and the acoustic ceiling tile.
     */
    val OFFICE_PARQUET: Block = register("office_parquet", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val OFFICE_PARQUET_WORN: Block = register("office_parquet_worn", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val OFFICE_PANEL: Block = register("office_panel", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val OFFICE_TRIM: Block = register("office_trim", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val OFFICE_WALLPAPER: Block = register("office_wallpaper", Block(ModBlocks.solid(MapColor.YELLOW, ModSoundGroups.CARDBOARD)))
    val OFFICE_WALLPAPER_STAINED: Block = register("office_wallpaper_stained", Block(ModBlocks.solid(MapColor.YELLOW, ModSoundGroups.CARDBOARD)))
    val OFFICE_CEILING: Block = register("office_ceiling", Block(ModBlocks.solid(MapColor.WHITE, ModSoundGroups.CARDBOARD)))

    /**
     * Chapter 2 Level 3's F10B textures (`tools/blocks/common/generate.py`): the theatre's own blocks (stage boards, carpet, curtain velvet, the projection screen, the booth's
     * wood, and the seats, stairs in the velvet [TheaterSeatBlock]) and the maze's `archive` style (linoleum, filing cabinets, the cabinet top, shelving, ceiling tile)
     * with the archive boxes of its hiding places. Plain full blocks the map places.
     */
    val THEATER_STAGE: Block = register("theater_stage", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val THEATER_CARPET: Block = register("theater_carpet", Block(ModBlocks.solid(MapColor.RED, ModSoundGroups.CARDBOARD)))
    val THEATER_CURTAIN: Block = register("theater_curtain", Block(ModBlocks.solid(MapColor.RED, ModSoundGroups.CARDBOARD)))
    val THEATER_SCREEN: Block = register("theater_screen", Block(ModBlocks.solid(MapColor.YELLOW, ModSoundGroups.CARDBOARD)))
    val THEATER_BOOTH: Block = register("theater_booth", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val THEATER_SEAT: Block = register("theater_seat", TheaterSeatBlock(THEATER_CARPET.defaultState, ModBlocks.solid(MapColor.RED, ModSoundGroups.CARDBOARD)))
    val ARCHIVE_LINOLEUM: Block = register("archive_linoleum", Block(ModBlocks.solid(MapColor.LIGHT_GRAY, ModSoundGroups.PLASTIC)))
    val ARCHIVE_LINOLEUM_WORN: Block = register("archive_linoleum_worn", Block(ModBlocks.solid(MapColor.LIGHT_GRAY, ModSoundGroups.PLASTIC)))
    val ARCHIVE_CABINET: Block = register("archive_cabinet", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val ARCHIVE_CABINET_SCUFFED: Block = register("archive_cabinet_scuffed", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val ARCHIVE_TRIM: Block = register("archive_trim", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val ARCHIVE_SHELF: Block = register("archive_shelf", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.CARDBOARD)))
    val ARCHIVE_SHELF_BOXES: Block = register("archive_shelf_boxes", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.CARDBOARD)))
    val ARCHIVE_CEILING: Block = register("archive_ceiling", Block(ModBlocks.solid(MapColor.LIGHT_GRAY, ModSoundGroups.CARDBOARD)))
    val ARCHIVE_BOXES: Block = register("archive_boxes", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.CARDBOARD)))

    /**
     * F10C, the offices' furniture and the Big Door's metalwork: the bookcase and the desk's body are full blocks, the desk's top and the ceiling pipe are slabs of the mod's own
     * (the level places the top as a bottom slab and the pipe as a top slab), the Big Door's leaves are dark planks and its frame worn brass.
     */
    val OFFICE_SHELF: Block = register("office_shelf", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val OFFICE_DESK_WOOD: Block = register("office_desk_wood", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val OFFICE_DESK_TOP: Block = register("office_desk_top", SlabBlock(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val CEILING_PIPE: Block = register("ceiling_pipe", SlabBlock(ModBlocks.solid(MapColor.ORANGE, ModSoundGroups.SHEET_METAL)))
    val BIG_DOOR_LEAF: Block = register("big_door_leaf", Block(ModBlocks.solid(MapColor.BROWN, ModSoundGroups.WOOD)))
    val BIG_DOOR_FRAME: Block = register("big_door_frame", Block(ModBlocks.solid(MapColor.YELLOW, ModSoundGroups.SHEET_METAL)))

    /** Phase 11, Level 2's service lift: its dirty freight-lift shell (the doors and fittings are Chapter 1's elevator blocks). */
    val SERVICE_LIFT_WALL: Block = register("service_lift_wall", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val SERVICE_LIFT_FLOOR: Block = register("service_lift_floor", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val SERVICE_LIFT_CEILING: Block = register("service_lift_ceiling", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))

    /** Chapter 2 Level 1's tasks (`Ch2L1TaskHooks`): a tube on the bench, the terminal that registers them, the analyzer, the broom, the dirt. */
    val SAMPLE_TUBE: Block = register("sample_tube", SampleTubeBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.PLASTIC).noCollision(), listOf(box(6.5, 0, 6.5, 9.5, 9.5, 9.5))))
    val NONAME_TERMINAL: Block = register("noname_terminal", NonameTerminalBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.PLASTIC).noCollision().luminance { 3 }, listOf(box(3, 0, 1, 13, 12, 11))))
    val ANALYZER: Block = register("analyzer", AnalyzerBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.PLASTIC).noCollision(), listOf(box(2, 0, 3, 14, 10, 13))))
    val LEANING_BROOM: Block = register("leaning_broom", LeaningBroomBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD).noCollision(), listOf(box(6, 0, 7, 10, 16, 16))))
    /** The LAB's two tasks (`Ch2L1LabTaskHooks`): the reagent bottles on their cabinet, the mixing tank, the centrifuge with its display. */
    val REAGENT_BOTTLE_BLUE: Block = register("reagent_bottle_blue", ReagentBottleBlock(ModBlocks.props(MapColor.BLUE, BlockSoundGroup.GLASS).noCollision(), listOf(box(6, 0, 6, 10, 10, 10))))
    val REAGENT_BOTTLE_YELLOW: Block = register("reagent_bottle_yellow", ReagentBottleBlock(ModBlocks.props(MapColor.YELLOW, BlockSoundGroup.GLASS).noCollision(), listOf(box(6, 0, 6, 10, 10, 10))))
    val REAGENT_BOTTLE_RED: Block = register("reagent_bottle_red", ReagentBottleBlock(ModBlocks.props(MapColor.RED, BlockSoundGroup.GLASS).noCollision(), listOf(box(6, 0, 6, 10, 10, 10))))
    val MIXING_TANK: Block = register("mixing_tank", MixingTankBlock(ModBlocks.props(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL), listOf(box(2, 0, 2, 14, 16, 14))))
    val CENTRIFUGE: Block = register("centrifuge", CentrifugeBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.PLASTIC).noCollision().luminance { 3 }, listOf(box(2, 0, 2, 14, 9, 14))))
    val DIRT_SPOT: Block = register("dirt_spot", DirtSpotBlock(ModBlocks.props(MapColor.BROWN, BlockSoundGroup.GRAVEL).noCollision(), listOf(box(0, 0, 0, 16, 1, 16))))

    /**
     * Chapter 2 Level 1's Act 3 (`Ch2L1Act3Hooks`): the badge reader by the auxiliary lab's door (the card reader's models), the keypad by
     * the office's, the film set's studio light and cine camera in the auxiliary lab (only to look at), and Rowan's portrait in his office.
     */
    val BADGE_READER: Block = register("badge_reader", BadgeReaderBlock(ModBlocks.props(MapColor.BLACK, ModSoundGroups.PLASTIC).luminance { 2 }.noCollision()))
    val KEYPAD: Block = register("keypad", KeypadBlock(ModBlocks.props(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL).luminance { 2 }.noCollision()))
    val FILM_LIGHT: Block = register("film_light", PropBlock(ModBlocks.props(MapColor.BLACK, ModSoundGroups.METAL_PIPE).luminance { 12 }, listOf(box(5, 0, 5, 11, 16, 11))))
    val FILM_CAMERA: Block = register("film_camera", PropBlock(ModBlocks.props(MapColor.BLACK, ModSoundGroups.METAL_PIPE), listOf(box(5, 0, 5, 11, 16, 11))))
    val ROWAN_PORTRAIT: Block = register("rowan_portrait", PortraitBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD).noCollision(), listOf(box(0, 0, 15, 16, 16, 16))))

    /** The emergency manhole in the basement's floor, the way out when the player is locked in after the overtime (`Ch2L1EndingHooks`). */
    val MANHOLE: Block = register("manhole", ManholeBlock(ModBlocks.props(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL).nonOpaque()))

    /** The LAB's ceiling lights after Rowan's office (`Ch2L1OfficeHooks`): the lamp switched off, and a faint red emergency one here and there. */
    val FACTORY_LIGHT_OFF: Block = register("factory_light_off", Block(ModBlocks.props(MapColor.GRAY, ModSoundGroups.PLASTIC)))
    val FACTORY_LIGHT_EMERGENCY: Block = register("factory_light_emergency", Block(ModBlocks.props(MapColor.RED, ModSoundGroups.PLASTIC).luminance { 4 }))

    /** The lab door's look (it borrows its models), for the factory: a pair of leaves opens and shuts at once by hand. */
    val FACTORY_DOOR: Block = register("factory_door", LinkedDoorBlock(ModBlocks.door(), ModBlocks.SERVICE_DOOR))

    /** The grey door of the factory's places for authorized personnel only: iron to hands, opened by its badge reader, keypad or card. */
    val SECURE_DOOR: Block = register("secure_door", DoorBlock(ModBlocks.door(), BlockSetType.IRON))

    /** Glass with no frame drawn on each block, a faint tint and a sheen that runs on from one block to the next: the factory's windows. */
    val FACTORY_GLASS: Block = register("factory_glass", TransparentBlock(ModBlocks.glass()))

    /** Chapter 2 Level 1's furnishing: the WCs' toilet, sink, mirror, stall partitions and doors; the dining room's warm light. */
    val TOILET: Block = register("toilet", PropBlock(ModBlocks.props(MapColor.WHITE, BlockSoundGroup.STONE), listOf(box(3, 0, 2, 13, 15, 16))))
    val WC_SINK: Block = register("wc_sink", PropBlock(ModBlocks.props(MapColor.WHITE, BlockSoundGroup.STONE), listOf(box(0, 0, 2, 16, 15, 16))))
    val WC_MIRROR: Block = register("wc_mirror", RowFurnitureBlock(ModBlocks.props(MapColor.LIGHT_GRAY, BlockSoundGroup.GLASS).noCollision(), listOf(box(0, 4, 15, 16, 16, 16))))
    val STALL_WALL: Block = register("stall_wall", StackFurnitureBlock(ModBlocks.props(MapColor.LIGHT_GRAY, ModSoundGroups.PLASTIC), listOf(box(7, 0, 0, 9, 16, 16))))
    val STALL_DOOR: Block = register("stall_door", DoorBlock(ModBlocks.door(), ModBlocks.SERVICE_DOOR))
    val WARM_CEILING_LIGHT: Block = register("warm_ceiling_light", Block(ModBlocks.props(MapColor.WHITE, ModSoundGroups.PLASTIC).luminance { 15 }))

    /**
     * Chapter 2 Level 4's blocks (`tools/blocks/common/generate.py`, `tools/map/chapter2/ch2l4/layout.json`): the loading dock's shell (floor, floor with its
     * safety line, dado, corrugated cladding, ceiling deck), five shipping containers and the warehouse racking, and the 1997 offices' shell (carpet, wall,
     * wainscot, ceiling tile). Plain full blocks the map places.
     */
    val DOCK_FLOOR: Block = register("dock_floor", Block(ModBlocks.solid(MapColor.STONE_GRAY, BlockSoundGroup.STONE)))
    val DOCK_FLOOR_LINE: Block = register("dock_floor_line", Block(ModBlocks.solid(MapColor.STONE_GRAY, BlockSoundGroup.STONE)))
    val DOCK_WALL: Block = register("dock_wall", Block(ModBlocks.solid(MapColor.LIGHT_BLUE_GRAY, BlockSoundGroup.STONE)))
    val DOCK_WALL_UPPER: Block = register("dock_wall_upper", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val DOCK_CEILING: Block = register("dock_ceiling", Block(ModBlocks.solid(MapColor.GRAY, ModSoundGroups.SHEET_METAL)))
    val CONTAINER_RED: Block = register("container_red", Block(ModBlocks.solid(MapColor.RED, ModSoundGroups.SHEET_METAL)))
    val CONTAINER_BLUE: Block = register("container_blue", Block(ModBlocks.solid(MapColor.BLUE, ModSoundGroups.SHEET_METAL)))
    val CONTAINER_GREEN: Block = register("container_green", Block(ModBlocks.solid(MapColor.GREEN, ModSoundGroups.SHEET_METAL)))
    val CONTAINER_RUST: Block = register("container_rust", Block(ModBlocks.solid(MapColor.ORANGE, ModSoundGroups.SHEET_METAL)))
    val CONTAINER_YELLOW: Block = register("container_yellow", Block(ModBlocks.solid(MapColor.YELLOW, ModSoundGroups.SHEET_METAL)))
    val DOCK_SHELF: Block = register("dock_shelf", Block(ModBlocks.solid(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL)))
    val OFFICE97_CARPET: Block = register("office97_carpet", Block(ModBlocks.solid(MapColor.LIGHT_BLUE_GRAY, ModSoundGroups.CARDBOARD)))
    val OFFICE97_WALL: Block = register("office97_wall", Block(ModBlocks.solid(MapColor.YELLOW, ModSoundGroups.CARDBOARD)))
    val OFFICE97_TRIM: Block = register("office97_trim", Block(ModBlocks.solid(MapColor.GREEN, ModSoundGroups.PLASTIC)))
    val OFFICE97_CEILING: Block = register("office97_ceiling", Block(ModBlocks.solid(MapColor.WHITE, ModSoundGroups.CARDBOARD)))

    /**
     * Chapter 2 Level 4's house (Phase 5, `level4.platform.Ch2L4House`; `tools/blocks/chapter2/house.py`): its shell (wallpaper, wainscot,
     * floors, ceiling), the doors (full blocks the map's gates open), the living room's board that gives way, the trap's things (portraits,
     * cupboards, gas valve, radios) and the furniture, whose boxes are what the player climbs on.
     */
    val CREAKY_BOARD: Block = register("creaky_board", Block(ModBlocks.solid(MapColor.OAK_TAN, BlockSoundGroup.WOOD)))
    val HOUSE_DOOR: Block = register("house_door", Block(ModBlocks.solid(MapColor.SPRUCE_BROWN, BlockSoundGroup.WOOD)))
    val HOUSE_WALLPAPER: Block = register("house_wallpaper", Block(ModBlocks.solid(MapColor.PALE_YELLOW, ModSoundGroups.CARDBOARD)))
    val HOUSE_WAINSCOT: Block = register("house_wainscot", Block(ModBlocks.solid(MapColor.OFF_WHITE, BlockSoundGroup.WOOD)))
    val HOUSE_PARQUET: Block = register("house_parquet", Block(ModBlocks.solid(MapColor.SPRUCE_BROWN, BlockSoundGroup.WOOD)))
    val HOUSE_CARPET: Block = register("house_carpet", Block(ModBlocks.solid(MapColor.TERRACOTTA_RED, BlockSoundGroup.WOOL)))
    val HOUSE_TILE: Block = register("house_tile", Block(ModBlocks.solid(MapColor.WHITE_GRAY, BlockSoundGroup.STONE)))
    val HOUSE_CEILING: Block = register("house_ceiling", Block(ModBlocks.solid(MapColor.WHITE, ModSoundGroups.CARDBOARD)))
    val PORTRAIT_EYES: IntProperty = HousePortraitBlock.EYES
    val HOUSE_PORTRAIT: Block = register("house_portrait", HousePortraitBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD).noCollision(), listOf(box(0, 0, 15, 16, 16, 16))))
    val HOUSE_CABINET: Block = register("house_cabinet", HouseCabinetBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.WOOD), listOf(box(0, 0, 9, 16, 16, 16))))
    val HOUSE_VALVE: Block = register("house_valve", HouseValveBlock(ModBlocks.props(MapColor.RED, ModSoundGroups.METAL_PIPE).noCollision(), listOf(box(2, 0, 9, 14, 16, 16))))
    val HOUSE_RADIO: Block = register("house_radio", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD).noCollision(), listOf(box(1, 0, 4, 15, 11, 12))))
    val PHOTO_FRAME: Block = register("photo_frame", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD).noCollision(), listOf(box(4, 0, 6, 12, 10, 10))))
    val HOUSE_TABLE: Block = register("house_table", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD), listOf(box(0, 0, 0, 16, 24, 16))))
    val HOUSE_DRESSER: Block = register("house_dresser", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD), listOf(box(0, 0, 0, 16, 16, 16))))
    val HOUSE_OTTOMAN: Block = register("house_ottoman", PropBlock(ModBlocks.props(MapColor.RED, BlockSoundGroup.WOOL), listOf(box(1, 0, 1, 15, 8, 15))))
    val HOUSE_SOFA: Block = register("house_sofa", PropBlock(ModBlocks.props(MapColor.DARK_GREEN, BlockSoundGroup.WOOL), listOf(box(0, 0, 0, 16, 8, 16), box(0, 8, 12, 16, 15, 16))))
    val HOUSE_COFFEE_TABLE: Block = register("house_coffee_table", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD), listOf(box(0, 0, 0, 16, 8, 16))))
    val HOUSE_BOOKCASE: Block = register("house_bookcase", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD), listOf(box(0, 0, 4, 16, 16, 16))))
    val HOUSE_WARDROBE: Block = register("house_wardrobe", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD), listOf(box(0, 0, 2, 16, 16, 16))))
    val HOUSE_FRIDGE: Block = register("house_fridge", PropBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.SHEET_METAL), listOf(box(1, 0, 2, 15, 16, 16))))
    val HOUSE_STOVE: Block = register("house_stove", PropBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.SHEET_METAL), listOf(box(0, 0, 1, 16, 16, 16))))
    val HOUSE_KITCHEN_UNIT: Block = register("house_kitchen_unit", PropBlock(ModBlocks.props(MapColor.WHITE, ModSoundGroups.WOOD), listOf(box(0, 0, 1, 16, 16, 16))))
    val HOUSE_CHAIR: Block = register("house_chair", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD), listOf(box(3, 0, 3, 13, 22, 13))))
    val HOUSE_WINDOW: Block = register("house_window", PropBlock(ModBlocks.props(MapColor.WHITE, BlockSoundGroup.GLASS).luminance { 7 }.noCollision(), listOf(box(0, 0, 14, 16, 16, 16))))
    val HOUSE_PENDANT: Block = register("house_pendant", PropBlock(ModBlocks.props(MapColor.YELLOW, BlockSoundGroup.GLASS).luminance { 15 }.noCollision(), listOf(box(3, 6, 3, 13, 16, 13))))
    val HOUSE_FLOOR_LAMP: Block = register("house_floor_lamp", PropBlock(ModBlocks.props(MapColor.YELLOW, ModSoundGroups.WOOD).luminance { 15 }, listOf(box(5, 0, 5, 11, 16, 11))))
    val HOUSE_CLOCK: Block = register("house_clock", PropBlock(ModBlocks.props(MapColor.BROWN, ModSoundGroups.WOOD), listOf(box(3, 0, 6, 13, 16, 16))))
    val HOUSE_RUG: Block = register("house_rug", PropBlock(ModBlocks.props(MapColor.RED, BlockSoundGroup.WOOL).noCollision(), listOf(box(0, 0, 0, 16, 1, 16))))

    /**
     * Chapter 2 Level 2's catacombs (`tools/map/chapter2/ch2l2/layout.json`, style `masonry`): dark damp brick, its cracked, damp and tide-lined
     * variants, worn flagstones, the brick vault, the later bricking-up, and the brick's stairs, slab and wall. Plain stone to the hand.
     */
    private fun stone(color: MapColor = MapColor.BROWN): net.minecraft.block.AbstractBlock.Settings =
        ModBlocks.solid(color, BlockSoundGroup.DEEPSLATE_BRICKS).strength(1.5f, 6f)

    val CATACOMB_BRICK: Block = register("catacomb_brick", Block(stone()))
    val CATACOMB_BRICK_CRACKED: Block = register("catacomb_brick_cracked", Block(stone()))
    val CATACOMB_BRICK_DAMP: Block = register("catacomb_brick_damp", Block(stone()))
    val CATACOMB_BRICK_TIDE: Block = register("catacomb_brick_tide", Block(stone()))
    val CATACOMB_FLAGSTONE: Block = register("catacomb_flagstone", Block(stone(MapColor.STONE_GRAY)))
    val CATACOMB_FLAGSTONE_CRACKED: Block = register("catacomb_flagstone_cracked", Block(stone(MapColor.STONE_GRAY)))
    val CATACOMB_VAULT: Block = register("catacomb_vault", Block(stone(MapColor.TERRACOTTA_BROWN)))
    val CATACOMB_BRICKED: Block = register("catacomb_bricked", Block(stone(MapColor.TERRACOTTA_RED)))
    val CATACOMB_BRICK_STAIRS: Block = register("catacomb_brick_stairs", CatacombStairsBlock(CATACOMB_BRICK.defaultState, stone()))
    val CATACOMB_BRICK_SLAB: Block = register("catacomb_brick_slab", SlabBlock(stone()))
    val CATACOMB_BRICK_WALL: Block = register("catacomb_brick_wall", WallBlock(stone()))

    /** The maintenance cable strung along the catacombs' vault, the work bulbs hanging from it ([CeilingCableBlock]). */
    val CEILING_CABLE: Block = register("ceiling_cable", CeilingCableBlock(ModBlocks.props(MapColor.BLACK, ModSoundGroups.PLASTIC).noCollision()))

    /** The amber warning beacon on the pump's housing in the pump room: lit while the pump runs ([daio7771.everytunnel.chapter2.level2.platform.Ch2L2Pump]). */
    val PUMP_BEACON: Block = register("pump_beacon", PumpBeaconBlock(ModBlocks.props(MapColor.ORANGE, ModSoundGroups.PLASTIC).luminance(PumpBeaconBlock::luminance)))

    /** The breaker of one of the Guard's four traps: a lever and a lamp on the maintenance wall ([daio7771.everytunnel.chapter2.level2.platform.TrapBreakerBlock]). */
    val TRAP_BREAKER: Block = register("trap_breaker", TrapBreakerBlock(ModBlocks.props(MapColor.IRON_GRAY, ModSoundGroups.SHEET_METAL).noCollision().luminance(TrapBreakerBlock::luminance)))

    /** The service lift's floor indicator by its gate: what floor the cab is at, and in the fall into Level 3 floors that do not exist ([LiftIndicatorBlock]). */
    val LIFT_INDICATOR: Block = register(
        "lift_indicator",
        LiftIndicatorBlock(
            ModBlocks.props(MapColor.BLACK, ModSoundGroups.PLASTIC).noCollision().luminance(LiftIndicatorBlock::luminance)
                .emissiveLighting { state, _, _ -> state.get(LiftIndicatorBlock.SHOWN) > 0 },
        ),
    )

    /**
     * Phase 8's lighting and decoration: the catacombs' tinted lamp (light 14, Level 5's caged lamp is 10), the heap of fallen brick,
     * the loose bricks on the floor and the rust stain on a wall ([CatacombLampBlock], [ScatterBlock], [RustStainBlock]).
     */
    val CATACOMB_LAMP: Block = register(
        "catacomb_lamp",
        CatacombLampBlock(
            ModBlocks.props(MapColor.YELLOW, BlockSoundGroup.GLASS).noCollision().luminance { CatacombLampBlock.luminance(it) }
                .emissiveLighting { state, _, _ -> FluorescentLightBlock.glows(state) },
        ),
    )
    val RUBBLE_PILE: Block = register("rubble_pile", ScatterBlock(ModBlocks.props(MapColor.BROWN, BlockSoundGroup.DEEPSLATE_BRICKS), ScatterBlock.RUBBLE_SHAPE))
    val LOOSE_BRICKS: Block = register("loose_bricks", ScatterBlock(ModBlocks.props(MapColor.BROWN, BlockSoundGroup.DEEPSLATE_BRICKS).noCollision(), ScatterBlock.BRICKS_SHAPE))
    val RUST_STAIN: Block = register("rust_stain", RustStainBlock(ModBlocks.props(MapColor.ORANGE, BlockSoundGroup.STONE).noCollision()))

    /** Level 4: what the director leaves behind him on the dock. */
    val DRAG_TRAIL: Block = register("drag_trail", daio7771.everytunnel.common.platform.StainBlock(ModBlocks.props(MapColor.RED, BlockSoundGroup.STONE).noCollision()))

    /** Level 4's studio, the arena: the padded columns (what stuns the boss when he runs into one), its floor and walls, and its dressing. */
    val PADDED_PANEL: Block = register("padded_panel", Block(ModBlocks.solid(MapColor.WHITE, BlockSoundGroup.WOOL)))
    val ARENA_TILE: Block = register("arena_tile", Block(ModBlocks.solid(MapColor.WHITE_GRAY, BlockSoundGroup.STONE)))
    val ARENA_WALL: Block = register("arena_wall", Block(ModBlocks.solid(MapColor.WHITE, BlockSoundGroup.STONE)))
    val BLOOD_SPLATTER: Block = register(
        "blood_splatter",
        PropBlock(ModBlocks.props(MapColor.RED, BlockSoundGroup.STONE).noCollision(), listOf(daio7771.everytunnel.common.platform.BlockShapes.box(2, 2, 15, 14, 14, 16))),
    )
    val WALL_SPEAKER: Block = register(
        "wall_speaker",
        PropBlock(ModBlocks.props(MapColor.GRAY, BlockSoundGroup.METAL).noCollision(), listOf(daio7771.everytunnel.common.platform.BlockShapes.box(3, 2, 12, 13, 13, 16))),
    )
    /** Level 4's military bunker under the dock and the pit under Rowan's house. */
    val BUNKER_CONCRETE: Block = register("bunker_concrete", Block(ModBlocks.solid(MapColor.STONE_GRAY, BlockSoundGroup.STONE)))
    val BUNKER_DADO: Block = register("bunker_dado", Block(ModBlocks.solid(MapColor.TERRACOTTA_GREEN, BlockSoundGroup.STONE)))
    val BUNKER_TRIM: Block = register("bunker_trim", Block(ModBlocks.solid(MapColor.TERRACOTTA_GREEN, BlockSoundGroup.STONE)))
    val BUNKER_FLOOR: Block = register("bunker_floor", Block(ModBlocks.solid(MapColor.GRAY, BlockSoundGroup.METAL)))
    val PIT_STONE: Block = register("pit_stone", Block(ModBlocks.solid(MapColor.DEEPSLATE_GRAY, BlockSoundGroup.DEEPSLATE_BRICKS)))
    val PIT_DIRT: Block = register("pit_dirt", Block(ModBlocks.solid(MapColor.DIRT_BROWN, BlockSoundGroup.GRAVEL)))
    val WALL_PIPES: Block = register(
        "wall_pipes",
        PropBlock(ModBlocks.props(MapColor.GREEN, BlockSoundGroup.METAL).noCollision(), listOf(daio7771.everytunnel.common.platform.BlockShapes.box(0, 3, 12, 16, 13, 16))),
    )
    val FLOOR_CABLE: Block = register(
        "floor_cable",
        net.minecraft.block.PillarBlock(ModBlocks.props(MapColor.BLACK, BlockSoundGroup.WOOL).noCollision().nonOpaque()),
    )

    /** The factory cameras' block entity: the same as Level 5's camera's, a type of its own so the client sweeps them. */
    lateinit var FACTORY_CAMERA_ENTITY: BlockEntityType<SecurityCameraBlockEntity>
    lateinit var CENTRIFUGE_ENTITY: BlockEntityType<CentrifugeBlockEntity>

    private fun register(id: String, block: Block): Block = block.also { all += id to it }

    fun register() {
        val items = all.map { (id, block) ->
            val identifier = Identifier(EveryTunnel.MOD_ID, id)
            Registry.register(Registries.BLOCK, identifier, block)
            Registry.register(Registries.ITEM, identifier, BlockItem(block, Item.Settings()))
        }
        FACTORY_CAMERA_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "factory_camera"),
            FabricBlockEntityTypeBuilder.create({ pos, state -> SecurityCameraBlockEntity(FACTORY_CAMERA_ENTITY, pos, state) }, FACTORY_CAMERA).build(),
        )
        CENTRIFUGE_ENTITY = Registry.register(
            Registries.BLOCK_ENTITY_TYPE, Identifier(EveryTunnel.MOD_ID, "centrifuge"),
            FabricBlockEntityTypeBuilder.create(::CentrifugeBlockEntity, CENTRIFUGE).build(),
        )
        ItemGroupEvents.modifyEntriesEvent(ModBlocks.TAB).register { entries -> items.forEach { entries.add(it) } }
    }
}
