package dev.dmzhideout.water;

/** A finite, water-only storage policy in millibuckets, independent of Forge. */
public final class WaterBuffer {
    public static final int CAPACITY=16_000, BUCKET=1_000;
    private int stored;
    public int stored(){return stored;}
    public void restore(int saved){stored=Math.max(0,Math.min(CAPACITY,saved));}
    public int fill(int amount,boolean simulate){
        int n=Math.min(Math.max(0,amount),CAPACITY-stored);
        if(!simulate)stored+=n;
        return n;
    }
    public int drain(int amount,boolean simulate){
        int n=Math.min(Math.max(0,amount),stored);
        if(!simulate)stored-=n;
        return n;
    }
    /** Manual bucket operations are exact, not partial. */
    public boolean bucket(boolean deposit){
        int possible=deposit?fill(BUCKET,true):drain(BUCKET,true);
        if(possible!=BUCKET)return false;
        if(deposit)fill(BUCKET,false);else drain(BUCKET,false);
        return true;
    }
}
