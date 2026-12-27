package dev.dmzhideout.maintenance;

import dev.dmzhideout.power.FacilityEnergyBuffer;
import dev.dmzhideout.water.MedicalWaterBuffer;

public final class FacilityServiceBufferSmokeTest {
    public static void main(String[] args){
        var b=new FacilityServiceBuffer();
        assert b.supplies()==0&&b.condition()==0&&b.reserve(1,1)==null;
        for(int i=0;i<5;i++)assert b.addPack();
        for(int i=0;i<4;i++)assert b.service();
        assert !b.addPack()&&!b.service()&&b.supplies()==100&&b.condition()==1000;
        assert b.reserve(-1,1)==null&&b.reserve(0,0)==null&&b.reserve(101,1)==null&&b.reserve(1,1001)==null;
        var held=b.reserve(20,250);
        assert held!=null&&b.supplies()==80&&b.condition()==750;
        assert !b.addPack()&&!b.service(); // rollback room cannot be overwritten
        assert held.refund()&&!held.refund()&&b.supplies()==100&&b.condition()==1000;
        var s=b.reserve(3,0);assert s!=null;s.commit();
        var c=b.reserve(0,5);assert c!=null;c.commit();
        assert !s.refund()&&!c.refund()&&b.supplies()==97&&b.condition()==995;
        // All resources reserved, failed later stage refunds both prior reservations.
        var power=new FacilityEnergyBuffer();power.restore(800);
        var water=new MedicalWaterBuffer();
        var p=power.reserve(800);
        var supplies=b.reserve(3,5);
        assert water.reserve(MedicalWaterBuffer.Quality.PURIFIED,500)==null;
        assert p.refund()&&supplies.refund()&&power.energy()==800&&b.supplies()==97&&b.condition()==995;
        // Save/reload and replacement are different: missing tags = empty condition.
        var reloaded=new FacilityServiceBuffer();reloaded.restore(b.supplies(),b.condition());
        assert reloaded.supplies()==97&&reloaded.condition()==995;
        reloaded.restore(-1,Integer.MAX_VALUE);assert reloaded.supplies()==0&&reloaded.condition()==1000;
        var replaced=new FacilityServiceBuffer();assert replaced.supplies()==0&&replaced.condition()==0;
        System.out.println("Facility supply, wear, exact replenishment, rollback and persistence: OK");
    }
}
