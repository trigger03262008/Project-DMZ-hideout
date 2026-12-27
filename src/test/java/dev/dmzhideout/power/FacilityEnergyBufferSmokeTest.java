package dev.dmzhideout.power;

public final class FacilityEnergyBufferSmokeTest {
    public static void main(String[] args){
        var b=new FacilityEnergyBuffer();
        assert b.reserve(1)==null;
        assert b.receive(1000,true,0)==80&&b.energy()==0;
        assert b.receive(45,false,0)==45;
        assert b.receive(80,false,0)==35;
        assert b.receive(80,false,0)==0;
        assert b.receive(-1,false,1)==0;
        assert b.receive(80,false,1)==80;
        assert b.reserve(0)==null&&b.reserve(-1)==null&&b.reserve(161)==null;
        assert b.energy()==160;
        var first=b.reserve(120);
        assert first!=null&&b.energy()==40;
        assert b.reserve(120)==null;
        first.commit();
        assert !first.refund()&&b.energy()==40;
        b.restore(999999);
        assert b.energy()==16000;
        var craft=b.reserve(240);
        assert b.energy()==15760;
        assert b.receive(80,false,2)==0; // reserved capacity cannot be filled
        assert craft.refund()&&b.energy()==16000;
        assert !craft.refund()&&b.energy()==16000;
        var heal=b.reserve(800);
        var repair=b.reserve(400);
        assert b.energy()==14800;
        heal.commit();repair.refund();
        assert b.energy()==15200;
        assert b.receive(5000,false,3)==80;
        b.restore(-1);
        assert b.energy()==0;
        System.out.println("Facility energy transaction smoke: OK");
    }
}
