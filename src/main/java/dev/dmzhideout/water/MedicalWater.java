package dev.dmzhideout.water;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.registries.ForgeRegistries;

/** Registry-only optional Survival integration, no class linkage. */
public final class MedicalWater {
    private MedicalWater(){}
    private static final ResourceLocation PURIFIED=new ResourceLocation("dmzsurvival","purified_water");
    public static MedicalWaterBuffer.Quality quality(){
        return ModList.get().isLoaded("dmzsurvival")?MedicalWaterBuffer.Quality.PURIFIED:MedicalWaterBuffer.Quality.VANILLA;
    }
    public static Fluid acceptedFluid(){
        if(quality()==MedicalWaterBuffer.Quality.VANILLA)return Fluids.WATER;
        Fluid fluid=ForgeRegistries.FLUIDS.getValue(PURIFIED);
        // Loaded incompatible Survival versions fail closed, never silently accept untreated water.
        return fluid==null||fluid==Fluids.EMPTY?Fluids.EMPTY:fluid;
    }
    public static boolean accepts(FluidStack stack){
        Fluid expected=acceptedFluid();
        return expected!=Fluids.EMPTY&&!stack.isEmpty()&&!stack.hasTag()&&stack.getFluid()==expected;
    }
}
