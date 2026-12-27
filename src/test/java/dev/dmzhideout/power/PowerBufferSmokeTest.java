package dev.dmzhideout.power;

public final class PowerBufferSmokeTest {
    private static void check(boolean value,String message){
        if(!value)throw new AssertionError(message);
    }
    public static void main(String[] args){
        var g=new PowerBuffer(true);
        var b=new PowerBuffer(false);
        check(!g.generate()&&!g.addFuel(0)&&!g.addFuel(-1)&&!g.addFuel(Integer.MAX_VALUE),"invalid fuel");
        check(g.addFuel(1600),"coal");
        check(g.generate()&&g.energy()==40&&g.fuelTicks()==1599,"fuel consumption");
        check(g.receive(80,false,1)==0&&!b.addFuel(100)&&!b.generate(),"port roles");
        check(g.extract(100,true,1)==40&&g.energy()==40,"simulation");
        check(g.extract(40,false,1)==40&&b.receive(40,false,1)==40,"energy transfer");
        check(g.energy()+b.energy()==40,"conservation");
        check(b.receive(100,false,1)==40&&b.receive(1,false,1)==0,"shared input rate");
        check(b.extract(20,false,1)==20&&b.extract(100,false,1)==60&&b.extract(1,false,1)==0,"shared output rate");
        check(b.receive(100,false,2)==80,"next-tick rate");
        check(b.extract(80,false,2)==80,"reserve output");
        b.refundOutput(30,2);
        check(b.energy()==30&&b.extract(100,true,2)==30,"partial rejection refund");
        check(b.extract(30,false,2)==30&&b.energy()==0,"refund conserved");
        g.restore(PowerBuffer.GENERATOR_CAPACITY-10,100);
        check(!g.generate()&&g.fuelTicks()==100,"full buffer pause");
        check(g.extract(80,false,3)==80&&g.generate()&&g.fuelTicks()==99,"resume");
        g.restore(-1,Integer.MAX_VALUE);b.restore(Integer.MAX_VALUE,50);
        check(g.energy()==0&&g.fuelTicks()==PowerBuffer.MAX_FUEL_TICKS&&!g.addFuel(1),"clamped generator load");
        check(b.energy()==b.capacity()&&b.fuelTicks()==0&&b.receive(1,false,4)==0,"clamped battery load");
        // Model thousands of loaded ticks and verify no power is created by transfer.
        g.restore(0,1600);b.restore(0,0);
        int generated=0,delivered=0;
        for(int t=5;t<2005;t++){
            if(g.generate())generated+=PowerBuffer.GENERATION;
            int amount=Math.min(g.extract(80,true,t),b.receive(80,true,t));
            check(g.extract(amount,false,t)==b.receive(amount,false,t),"transfer mismatch");
            delivered+=b.extract(17,false,t);
            check(g.energy()+b.energy()+delivered==generated,"conservation at tick "+t);
        }
        check(g.fuelTicks()==0&&generated==64_000,"finite fuel");
        System.out.println("Power buffer: generation, storage, simulation, rate limits, refunds and conservation OK");
    }
}
