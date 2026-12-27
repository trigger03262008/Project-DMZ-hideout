package dev.dmzhideout.maintenance;

/** Finite replenishable budgets. A placed/replaced facility starts unfunded;
 * an enabled maintenance rule cannot be bypassed by breaking and replacing it. */
public final class FacilityServiceBuffer {
    public static final int SUPPLY_CAPACITY=100, CONDITION_CAPACITY=1000, SUPPLY_PACK=20, MAINTENANCE_KIT=250;
    private int supplies,condition,reservedSupplies,reservedCondition;
    public int supplies(){return supplies;}
    public int condition(){return condition;}
    public void restore(int s,int c){
        supplies=Math.max(0,Math.min(SUPPLY_CAPACITY,s));
        condition=Math.max(0,Math.min(CONDITION_CAPACITY,c));
        reservedSupplies=reservedCondition=0;
    }
    public boolean addPack(){
        if(SUPPLY_CAPACITY-supplies-reservedSupplies<SUPPLY_PACK)return false;
        supplies+=SUPPLY_PACK;return true;
    }
    public boolean service(){
        if(CONDITION_CAPACITY-condition-reservedCondition<MAINTENANCE_KIT)return false;
        condition+=MAINTENANCE_KIT;return true;
    }
    public Reservation reserve(int s,int c){
        if(s<0||c<0||(s==0&&c==0)||s>supplies||c>condition)return null;
        supplies-=s;condition-=c;reservedSupplies+=s;reservedCondition+=c;
        return new Reservation(s,c);
    }
    public final class Reservation {
        private final int s,c;
        private boolean closed;
        private Reservation(int s,int c){this.s=s;this.c=c;}
        public void commit(){if(!closed){closed=true;reservedSupplies-=s;reservedCondition-=c;}}
        public boolean refund(){
            if(closed)return false;
            closed=true;reservedSupplies-=s;reservedCondition-=c;supplies+=s;condition+=c;return true;
        }
    }
}
