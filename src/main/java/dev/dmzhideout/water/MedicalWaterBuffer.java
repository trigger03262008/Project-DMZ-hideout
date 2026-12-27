package dev.dmzhideout.water;

/** Independent stores for standalone water and Survival purified water.
 * Inactive quality is preserved, never converted by installing/removing a mod. */
public final class MedicalWaterBuffer {
    public static final int CAPACITY=4000;
    public enum Quality { VANILLA, PURIFIED }
    private final int[] stored=new int[Quality.values().length];
    private final int[] reserved=new int[Quality.values().length];
    public int stored(Quality q){return stored[q.ordinal()];}
    public void restore(Quality q,int n){
        stored[q.ordinal()]=Math.max(0,Math.min(CAPACITY,n));reserved[q.ordinal()]=0;
    }
    public int receive(Quality q,int max,boolean simulate){
        int i=q.ordinal(),n=Math.min(Math.max(0,max),CAPACITY-stored[i]-reserved[i]);
        if(!simulate)stored[i]+=n;
        return n;
    }
    public Reservation reserve(Quality q,int cost){
        int i=q.ordinal();
        if(cost<=0||cost>stored[i])return null;
        stored[i]-=cost;reserved[i]+=cost;
        return new Reservation(i,cost);
    }
    public final class Reservation {
        private final int index,cost;
        private boolean closed;
        private Reservation(int index,int cost){this.index=index;this.cost=cost;}
        public void commit(){if(!closed){closed=true;reserved[index]-=cost;}}
        public boolean refund(){
            if(closed)return false;
            closed=true;reserved[index]-=cost;stored[index]+=cost;return true;
        }
    }
}
