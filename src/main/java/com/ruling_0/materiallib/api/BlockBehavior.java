package com.ruling_0.materiallib.api;

/// The behavior hooks a block shape may override; see [BlockShapeBuilder#drops], [BlockShapeBuilder#hardness],
/// [BlockShapeBuilder#resistance], [BlockShapeBuilder#harvestLevel], [BlockShapeBuilder#harvestTool],
/// [BlockShapeBuilder#onPlace], [BlockShapeBuilder#onBreak], [BlockShapeBuilder#beaconBase], and
/// [BlockShapeBuilder#disableCreatureSpawns]. Each hook is optional -- a null hook keeps [ShapeBlock]'s default
/// for that property. A block is not a beacon base by default, and lets creatures spawn as vanilla allows.
record BlockBehavior(BlockDropFunction drops, BlockFloatFunction hardness, BlockFloatFunction resistance,
                     BlockHarvestLevelFunction harvestLevel, String harvestTool, BlockPositionCallback onPlace,
                     BlockPositionCallback onBreak, boolean beaconBase, boolean creatureSpawns) {

    static final BlockBehavior NONE = new BlockBehavior(null, null, null, null, null, null, null, false, true);
}
