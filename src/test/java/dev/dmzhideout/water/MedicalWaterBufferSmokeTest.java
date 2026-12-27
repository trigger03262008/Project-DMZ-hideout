package dev.dmzhideout.water;

import dev.dmzhideout.power.FacilityEnergyBuffer;
import static dev.dmzhideout.water.MedicalWaterBuffer.Quality.*;

public final class MedicalWaterBufferSmokeTest {
    public static void main(String[] args){
        var water=new MedicalWaterBuffer();
        var power=new FacilityEnergyBuffer();
        assert water.receive(VANILLA,9000,true)==4000&&water.stored(VANILLA)==0;
        assert water.receive(VANILLA,9000,false)==4000&&water.stored(PURIFIED)==0;
        assert water.reserve(PURIFIED,100)==null;
        assert water.receive(PURIFIED,2000,false)==2000&&water.stored(VANILLA)==4000;
        assert water.reserve(PURIFIED,2001)==null&&water.reserve(VANILLA,-1)==null;
        var treatment=water.reserve(VANILLA,500);
        assert treatment!=null&&water.stored(VANILLA)==3500;
        assert water.receive(VANILLA,2000,false)==0;
        assert treatment.refund()&&water.stored(VANILLA)==4000;
        assert !treatment.refund();
        power.restore(800);
        var e=power.reserve(800);
        assert water.reserve(PURIFIED,4000)==null&&e.refund()&&power.energy()==800;
        e=power.reserve(800);
        var w=water.reserve(PURIFIED,500);
        assert w!=null&&e!=null;
        e.commit();w.commit();
        assert !w.refund()&&!e.refund()&&water.stored(PURIFIED)==1500&&power.energy()==0;
        var reloaded=new MedicalWaterBuffer();
        reloaded.restore(VANILLA,water.stored(VANILLA));
        reloaded.restore(PURIFIED,water.stored(PURIFIED));
        assert reloaded.stored(VANILLA)==4000&&reloaded.stored(PURIFIED)==1500;
        reloaded.restore(PURIFIED,Integer.MAX_VALUE);assert reloaded.stored(PURIFIED)==4000;
        reloaded.restore(VANILLA,-5);assert reloaded.stored(VANILLA)==0;
        System.out.println("Medical water quality isolation, reservation, joint rollback and persistence: OK");
    }
}
