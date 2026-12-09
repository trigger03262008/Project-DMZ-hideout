package dev.dmzhideout.med;
public final class MedDeliveryRulesSmokeTest {
    public static void main(String[] args){
        assert MedDeliveryRules.remaining(8,8,0)==0;
        assert MedDeliveryRules.remaining(8,3,5)==5;
        assert MedDeliveryRules.remaining(8,0,8)==8;
        assert MedDeliveryRules.remaining(8,3,0)==-1;
        assert MedDeliveryRules.remaining(8,0,0)==-1;
        assert MedDeliveryRules.remaining(8,9,0)==-1;
        assert MedDeliveryRules.remaining(8,-1,9)==-1;
        assert MedDeliveryRules.remaining(0,0,0)==-1;
        System.out.println("Medical output conservation rules: PASS");
    }
}
