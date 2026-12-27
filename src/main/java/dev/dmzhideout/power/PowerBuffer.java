package dev.dmzhideout.power;

/** Server-owned integer FE buffer with independent per-tick input/output budgets.
 * Pure rules: no chunk, client, or Forge dependency. */
public final class PowerBuffer {
    public static final int GENERATOR_CAPACITY=16_000, BATTERY_CAPACITY=160_000;
    public static final int GENERATION=40, TRANSFER=80, MAX_FUEL_TICKS=200_000;
    private final int capacity;
    private final boolean generator;
    private int energy, fuelTicks, received, extracted;
    private long lastTick=Long.MIN_VALUE;
    public PowerBuffer(boolean generator) {
        this.generator=generator;
        capacity=generator?GENERATOR_CAPACITY:BATTERY_CAPACITY;
    }
    public int capacity(){return capacity;}
    public int energy(){return energy;}
    public int fuelTicks(){return fuelTicks;}
    public void restore(int stored,int fuel) {
        energy=Math.max(0,Math.min(capacity,stored));
        fuelTicks=generator?Math.max(0,Math.min(MAX_FUEL_TICKS,fuel)):0;
    }
    private void tick(long tick){
        if(tick!=lastTick){lastTick=tick;received=0;extracted=0;}
    }
    public boolean addFuel(int ticks){
        if(!generator||ticks<=0||ticks>MAX_FUEL_TICKS-fuelTicks)return false;
        fuelTicks+=ticks;return true;
    }
    /** Pause fuel when the buffer cannot fit a complete generation step. */
    public boolean generate(){
        if(!generator||fuelTicks<=0||capacity-energy<GENERATION)return false;
        fuelTicks--;energy+=GENERATION;return true;
    }
    public int receive(int requested,boolean simulate,long gameTick){
        tick(gameTick);
        int amount=generator?0:Math.min(Math.max(0,requested),Math.min(capacity-energy,TRANSFER-received));
        if(!simulate){energy+=amount;received+=amount;}
        return amount;
    }
    public int extract(int requested,boolean simulate,long gameTick){
        tick(gameTick);
        int amount=Math.min(Math.max(0,requested),Math.min(energy,TRANSFER-extracted));
        if(!simulate){energy-=amount;extracted+=amount;}
        return amount;
    }
    /** Return only the unaccepted portion of a debited output. A re-entrant
     * consumer cannot use this to exceed the buffer capacity or tick budget. */
    public void refundOutput(int unaccepted,long gameTick){
        tick(gameTick);
        int amount=Math.min(Math.max(0,unaccepted),Math.min(extracted,capacity-energy));
        energy+=amount;extracted-=amount;
    }
}
