package dev.dmzhideout.water;

public final class WaterBufferSmokeTest {
    public static void main(String[] args){
        var water=new WaterBuffer();
        assert !water.bucket(false)&&water.stored()==0;
        assert water.fill(500,true)==500&&water.stored()==0;
        assert water.fill(500,false)==500;
        assert !water.bucket(false)&&water.stored()==500;
        assert water.bucket(true)&&water.stored()==1500;
        assert water.bucket(false)&&water.stored()==500;
        assert water.drain(1000,true)==500&&water.stored()==500;
        assert water.drain(1000,false)==500&&water.stored()==0;
        assert water.fill(-1,false)==0&&water.drain(-1,false)==0;
        assert water.fill(Integer.MAX_VALUE,false)==WaterBuffer.CAPACITY;
        assert !water.bucket(true)&&water.stored()==WaterBuffer.CAPACITY;
        assert water.drain(999,false)==999&&!water.bucket(true);
        assert water.drain(1,false)==1&&water.bucket(true);
        int before=water.stored();
        var reloaded=new WaterBuffer();reloaded.restore(before);
        assert reloaded.stored()==before;
        reloaded.restore(-1);assert reloaded.stored()==0;
        reloaded.restore(Integer.MAX_VALUE);assert reloaded.stored()==WaterBuffer.CAPACITY;
        java.util.Random random=new java.util.Random(103);
        int conserved=0;water.restore(0);
        for(int i=0;i<10000;i++){
            int n=random.nextInt(20000)-1000;
            if(random.nextBoolean())conserved+=water.fill(n,false);
            else conserved-=water.drain(n,false);
            assert conserved==water.stored()&&conserved>=0&&conserved<=WaterBuffer.CAPACITY;
        }
        System.out.println("Water tank simulation, exact bucket exchange, persistence and conservation: OK");
    }
}
