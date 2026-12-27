package dev.dmzhideout.power;

/** Input-only facility storage. Operation debits are independent of the FE input budget. */
public final class FacilityEnergyBuffer {
    public static final int CAPACITY=16_000, INPUT=80;
    private int stored, received, reserved;
    private long tick=Long.MIN_VALUE;
    public int energy(){return stored;}
    public void restore(int energy){stored=Math.max(0,Math.min(CAPACITY,energy));reserved=0;}
    public int receive(int max,boolean simulate,long now){
        if(tick!=now){tick=now;received=0;}
        int n=Math.min(Math.max(0,max),Math.min(CAPACITY-stored-reserved,INPUT-received));
        if(!simulate){stored+=n;received+=n;}
        return n;
    }
    public Reservation reserve(int cost){
        if(cost<=0||cost>stored)return null;
        stored-=cost;
        reserved+=cost; // retain room for a rollback, even during reentrant input
        return new Reservation(cost);
    }
    public final class Reservation {
        private final int cost;
        private boolean closed;
        private Reservation(int cost){this.cost=cost;}
        public void commit(){if(!closed){closed=true;reserved-=cost;}}
        public boolean refund(){
            if(closed)return false;
            closed=true;reserved-=cost;stored+=cost;return true;
        }
    }
}
