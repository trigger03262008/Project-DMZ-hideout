package dev.dmzhideout.config;

import net.minecraftforge.common.ForgeConfigSpec;

/** A core's zone is a horizontal cylinder with finite vertical extent. */
public final class HideoutConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_CONSTRUCTION_PLACEMENT;
    public static final ForgeConfigSpec.BooleanValue REQUIRE_REGISTERED_OPERATION;
    public static final ForgeConfigSpec.IntValue HORIZONTAL_RADIUS;
    public static final ForgeConfigSpec.IntValue VERTICAL_RADIUS;
    public static final ForgeConfigSpec.IntValue EXPANSION_HORIZONTAL_STEP;
    public static final ForgeConfigSpec.IntValue EXPANSION_VERTICAL_STEP;
    public static final ForgeConfigSpec.IntValue EXPANSION_IRON_COST;
    public static final ForgeConfigSpec.BooleanValue PREVENT_FOREIGN_INTERACTION;
    public static final ForgeConfigSpec.BooleanValue PROTECT_FROM_DAMAGE;
    public static final ForgeConfigSpec.IntValue STASH_UPGRADE_IRON_COST;
    public static final ForgeConfigSpec.BooleanValue SHOW_BOUNDARY_PARTICLES;
    public static final ForgeConfigSpec.IntValue PARTICLE_INTERVAL_TICKS;
    public static final ForgeConfigSpec.IntValue PARTICLE_RING_POINTS;
    public static final ForgeConfigSpec.IntValue PARTICLE_VIEW_MARGIN;

    public static final ForgeConfigSpec.BooleanValue REQUIRE_FACILITY_POWER;
    public static final ForgeConfigSpec.IntValue MED_CRAFT_FE,MED_HEAL_FE,SALVAGE_FE,REPAIR_FE;

    public static final ForgeConfigSpec.BooleanValue REQUIRE_FACILITY_WATER;
    public static final ForgeConfigSpec.IntValue MED_CRAFT_MB,MED_HEAL_MB;

    public static final ForgeConfigSpec.BooleanValue REQUIRE_FACILITY_SUPPLIES,REQUIRE_FACILITY_MAINTENANCE;
    public static final ForgeConfigSpec.IntValue MED_CRAFT_SUPPLIES,MED_HEAL_SUPPLIES,SALVAGE_SUPPLIES,REPAIR_SUPPLIES;
    public static final ForgeConfigSpec.IntValue MED_CRAFT_WEAR,MED_HEAL_WEAR,SALVAGE_WEAR,REPAIR_WEAR;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("safeZone");
        HORIZONTAL_RADIUS = b.comment("Blocks outward from Hideout Core in X/Z (circle)")
                .defineInRange("horizontalRadius", 12, 3, 64);
        VERTICAL_RADIUS = b.comment("Blocks above and below Hideout Core")
                .defineInRange("verticalRadius", 12, 3, 64);
        EXPANSION_HORIZONTAL_STEP = b.comment("Horizontal radius added per upgrade (new upgrades only)")
                .defineInRange("expansionHorizontalStep", 4, 1, 16);
        EXPANSION_VERTICAL_STEP = b.comment("Vertical radius added per upgrade (new upgrades only)")
                .defineInRange("expansionVerticalStep", 2, 1, 16);
        EXPANSION_IRON_COST = b.comment("Provisional iron ingot cost multiplied by current tier; 0 disables upgrades")
                .defineInRange("expansionIronCost", 32, 0, 256);
        PREVENT_FOREIGN_INTERACTION = b.comment("Deny containers, doors and machines to outsiders")
                .define("protectInteractions", true);
        PROTECT_FROM_DAMAGE = b.comment("Players in the core zone are immune to incoming damage")
                .define("invulnerablePlayers", true);
        b.pop();

        b.push("stash");
        STASH_UPGRADE_IRON_COST = b.comment("Iron ingots per current stash tier. Zero disables capacity upgrades.")
                .defineInRange("upgradeIronCost", 16, 0, 256);
        b.pop();

        b.push("construction");
        REQUIRE_CONSTRUCTION_PLACEMENT = b.comment(
                "Require the construction hammer and a valid blueprint for new facility placement.",
                "Existing facilities are not converted automatically. Commands and external world editors may bypass placement events.")
                .define("requireConstructionForPlacement", false);
        REQUIRE_REGISTERED_OPERATION = b.comment(
                "Require existing facilities to be enrolled before use or linked Stash access.",
                "Direct Stash access remains available for recovery. Sneak-right-click with the hammer to register.")
                .define("requireRegistrationForOperation", false);
        b.pop();

        b.push("power");
        REQUIRE_FACILITY_POWER=b.comment("Require energy for medical and salvage operations; opt-in for existing worlds.")
                .define("requireFacilityPower",false);
        MED_CRAFT_FE=b.defineInRange("medicalCraftFE",240,1,16000);
        MED_HEAL_FE=b.defineInRange("medicalHealFE",800,1,16000);
        SALVAGE_FE=b.defineInRange("salvageFE",120,1,16000);
        REPAIR_FE=b.defineInRange("repairFE",400,1,16000);
        b.pop();

        b.push("water");
        REQUIRE_FACILITY_WATER=b.comment("Require water for medical operations; opt-in for old saves. Survival requires purified water.")
                .define("requireFacilityWater",false);
        MED_CRAFT_MB=b.defineInRange("medicalCraftMb",100,1,4000);
        MED_HEAL_MB=b.defineInRange("medicalHealMb",500,1,4000);
        b.pop();

        b.push("maintenance");
        REQUIRE_FACILITY_SUPPLIES=b.comment("Require consumable packs for medical and workshop operations; opt-in.")
                .define("requireFacilitySupplies",false);
        REQUIRE_FACILITY_MAINTENANCE=b.comment("Require replenishable condition, wear per successful operation; opt-in.")
                .define("requireFacilityMaintenance",false);
        MED_CRAFT_SUPPLIES=b.defineInRange("medicalCraftSupplies",1,1,100);
        MED_HEAL_SUPPLIES=b.defineInRange("medicalHealSupplies",3,1,100);
        SALVAGE_SUPPLIES=b.defineInRange("salvageSupplies",1,1,100);
        REPAIR_SUPPLIES=b.defineInRange("repairSupplies",2,1,100);
        MED_CRAFT_WEAR=b.defineInRange("medicalCraftWear",2,1,1000);
        MED_HEAL_WEAR=b.defineInRange("medicalHealWear",5,1,1000);
        SALVAGE_WEAR=b.defineInRange("salvageWear",3,1,1000);
        REPAIR_WEAR=b.defineInRange("repairWear",5,1,1000);
        b.pop();

        b.push("visualization");
        SHOW_BOUNDARY_PARTICLES = b.comment(
                "Show softly glowing boundary particles around ACTIVE Hideout Core zones.",
                "Purely visual. The protection radius is unaffected.")
                .define("showBoundaryParticles", true);
        PARTICLE_INTERVAL_TICKS = b.comment(
                "Ticks between particle outlines (20 ticks = about one second).",
                "Larger values reduce network and rendering cost.")
                .defineInRange("particleIntervalTicks", 20, 5, 100);
        PARTICLE_RING_POINTS = b.comment(
                "Points around the circular boundary. Higher values produce a smoother ring.",
                "Particles are only sent to nearby players.")
                .defineInRange("particleRingPoints", 40, 12, 128);
        PARTICLE_VIEW_MARGIN = b.comment(
                "Display the zone boundary to a player up to this many blocks outside its radius.",
                "This does not grant protection outside the actual safe zone.")
                .defineInRange("particleViewMargin", 16, 0, 64);
        b.pop();
        SPEC = b.build();
    }

    private HideoutConfig() { }

    public static int horizontal() { return HORIZONTAL_RADIUS.get(); }
    public static int vertical() { return VERTICAL_RADIUS.get(); }
}
