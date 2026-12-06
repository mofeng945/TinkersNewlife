package com.mofengbaizhi.tinkersnewlife.content.entity;

/** Compile alongside ArtificeSlimeAuraCycle.java and run this class. */
public final class ArtificeSlimeAuraCycleCheck {
    public static void main(String[] args) {
        var cycle = new ArtificeSlimeAuraCycle();
        cycle.begin(20);
        check(cycle.claimCrop(10) && cycle.claimFurnace(10), "independent aura types");
        cycle.begin(20);
        check(!cycle.claimCrop(10) && !cycle.claimFurnace(10), "overlapping slimes");
        check(cycle.claimCrop(11) && cycle.claimFurnace(11), "distinct targets");

        var otherLevel = new ArtificeSlimeAuraCycle();
        otherLevel.begin(20);
        check(otherLevel.claimCrop(10) && otherLevel.claimFurnace(10), "distinct levels");

        cycle.begin(40);
        check(cycle.claimCrop(10) && cycle.claimFurnace(10), "new pulse");
        System.out.println("5 aura cycle checks passed");
    }

    private static void check(boolean result, String scenario) {
        if (!result) throw new AssertionError(scenario);
    }
}
