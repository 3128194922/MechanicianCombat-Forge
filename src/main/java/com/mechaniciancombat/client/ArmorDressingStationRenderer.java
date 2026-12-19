package com.mechaniciancombat.client;

import com.mechaniciancombat.block.ArmorDressingStationBlock;
import com.mechaniciancombat.block.ArmorDressingStationBlockEntity;
import net.minecraft.core.Direction;
import software.bernie.geckolib.renderer.GeoBlockRenderer;

public final class ArmorDressingStationRenderer
		extends GeoBlockRenderer<ArmorDressingStationBlockEntity> {
	public ArmorDressingStationRenderer() {
		super(new ArmorDressingStationGeoModel());
		addRenderLayer(new ArmorDressingHeadSkinLayer(this));
	}

	@Override
	protected Direction getFacing(ArmorDressingStationBlockEntity animatable) {
		var state = animatable.getBlockState();
		return state.hasProperty(ArmorDressingStationBlock.FACING)
				? state.getValue(ArmorDressingStationBlock.FACING)
				: Direction.NORTH;
	}
}
